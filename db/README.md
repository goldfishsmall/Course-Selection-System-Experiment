# 实验数据库配置与初始化说明

## 1. 数据库产品与版本

- **数据库产品**：PostgreSQL
- **开发验证版本**：PostgreSQL 18.4（原生 Windows ARM64，`MSYS2 clangarm64` 编译发行包 `mingw-w64-clang-aarch64-postgresql 18.4-1`）
- **兼容性说明**：`init.sql` 仅使用标准 PostgreSQL `CREATE TABLE IF NOT EXISTS` 与 `INSERT ... ON CONFLICT DO UPDATE` 语法，在 PostgreSQL 14 / 15 / 16 / 17 / 18 上均可直接执行。
- **Maven JDBC 驱动坐标**：

```xml
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
    <version>42.7.15</version>
</dependency>
```

---

## 2. 安装与启动步骤

### 方式 A：Windows ARM64（MSYS2 `clangarm64` 原生版，本机实际采用）

1. 通过 MSYS2 安装原生 ARM64 PostgreSQL：
   ```bash
   pacman -S mingw-w64-clang-aarch64-postgresql
   ```
2. 初始化 UTF-8 数据目录（示例为 `C:\pgdata`，首次使用执行一次）：
   ```powershell
   initdb -D C:\pgdata -U postgres -E UTF8 --locale=C -A scram-sha-256 -W
   ```
3. 启动与停止服务：
   ```powershell
   # 启动服务（监听 localhost:5432）
   pg_ctl -D C:\pgdata -l C:\pgdata\postgres.log start

   # 停止服务（可用于 T15 断库容错测试）
   pg_ctl -D C:\pgdata stop
   ```

### 方式 B：常规 Windows / Linux / macOS PostgreSQL 安装

- 安装任意受支持的 PostgreSQL（14+）服务并确保其独立运行在可访问的 TCP 端口（默认 `5432`）。

---

## 3. 建库、专用账号与导入实验数据

### 执行顺序与重复执行注意事项

1. **先建专用业务账号与 UTF-8 数据库（仅需管理员执行一次）**：
   使用 `postgres` 管理员连接默认库 `postgres` 后执行：
   ```sql
   CREATE USER course_user WITH PASSWORD '<YOUR_DB_PASSWORD>' NOSUPERUSER NOCREATEDB NOCREATEROLE;
   CREATE DATABASE course_system OWNER course_user ENCODING 'UTF8';
   \c course_system
   GRANT ALL ON SCHEMA public TO course_user;
   ```
   > 安全说明：Web 应用运行时仅使用上述低权限专用账号 `course_user`，不需要数据库管理员权限。请勿将真实密码提交到版本库。

2. **再导入表结构与实验数据（`init.sql`）**：
   使用专用账号连接 `course_system` 后执行 [init.sql](init.sql)：
   ```powershell
   psql -h 127.0.0.1 -p 5432 -U course_user -d course_system -v ON_ERROR_STOP=1 -f db/init.sql
   ```
   - **重复执行注意事项**：[init.sql](init.sql) 使用 `CREATE TABLE IF NOT EXISTS` 与基于主键的 `ON CONFLICT DO UPDATE`，可安全重复执行以重置/恢复 6.2 节统一实验数据（例如在做完 T14 临时修改 `CS003` 名额后重新导入恢复），**不会删除或覆盖表内其他非实验数据**。
   - **编码要求**：在 Windows 终端执行 `psql` 导入含中文的 SQL 脚本前，建议确认客户端编码为 UTF-8（如设置 `PGCLIENTENCODING=UTF8`）。

---

## 4. Tomcat 进程环境变量设置示例

在启动 Tomcat（或运行本地测试 / 启动 IDE）的进程环境中设置以下 3 个环境变量（修改后需重启 Tomcat/IDE 生效）：

### Windows PowerShell 示例（使用占位密码）

```powershell
$env:COURSE_DB_URL = "jdbc:postgresql://localhost:5432/course_system"
$env:COURSE_DB_USER = "course_user"
$env:COURSE_DB_PASSWORD = "<YOUR_DB_PASSWORD>"
```

### 持久化到 Windows 用户环境变量示例

```powershell
[Environment]::SetEnvironmentVariable("COURSE_DB_URL", "jdbc:postgresql://localhost:5432/course_system", "User")
[Environment]::SetEnvironmentVariable("COURSE_DB_USER", "course_user", "User")
[Environment]::SetEnvironmentVariable("COURSE_DB_PASSWORD", "<YOUR_DB_PASSWORD>", "User")
```

### Linux / macOS 示例

```bash
export COURSE_DB_URL="jdbc:postgresql://localhost:5432/course_system"
export COURSE_DB_USER="course_user"
export COURSE_DB_PASSWORD="<YOUR_DB_PASSWORD>"
```

---

## 5. 连接与数据测试方法

通过 `psql` 验证账号连接与中文数据存储是否正常：

```powershell
psql -h 127.0.0.1 -p 5432 -U course_user -d course_system -c "SELECT student_id, student_name FROM students ORDER BY student_id;"
psql -h 127.0.0.1 -p 5432 -U course_user -d course_system -c "SELECT course_id, course_name, teacher_name, credits, capacity, remaining FROM courses ORDER BY course_id;"
```

预期应分别返回 2 条学生记录（`20260001` 张三、`20260002` 李四）和 4 条课程记录（`CS001`、`CS002`、`CS003`、`CS004`，其中 `CS003` 的 `remaining` 为 `0`）。
