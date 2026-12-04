# 高校选课系统（实验一）

基于原生 **HTML / CSS / JavaScript + Jakarta Servlet 6.0 + 自编 JDBC DAO + 外部独立 PostgreSQL 数据库** 独立开发的分层架构选课系统（严格遵守接口契约 v1.1）。

---

## 1. 环境与版本要求

| 组件 | 实际使用版本 |
| :--- | :--- |
| **JDK** | Microsoft OpenJDK `17.0.21.1` LTS（编译目标 Java 17） |
| **构建工具** | Apache Maven `3.9.9`（标准 WAR 打包） |
| **Web 容器** | Apache Tomcat `10.1.62`（Jakarta Servlet `6.0`，不使用 `web.xml`） |
| **外部数据库** | PostgreSQL `18.4`（UTF-8 编码，独立运行于 `localhost:5432`） |
| **数据库驱动** | `org.postgresql:postgresql:42.7.15`（唯一新增应用依赖） |

---

## 2. 数据库初始化与连接配置

详细安装、建库、建表和重复执行说明见 [db/README.md](db/README.md) 与 [db/init.sql](db/init.sql)。

简要步骤：

1. 使用数据库管理员创建专用低权限账号与 UTF-8 数据库 `course_system`：
   ```sql
   CREATE USER course_user WITH PASSWORD '<YOUR_DB_PASSWORD>' NOSUPERUSER NOCREATEDB NOCREATEROLE;
   CREATE DATABASE course_system OWNER course_user ENCODING 'UTF8';
   \c course_system
   GRANT ALL ON SCHEMA public TO course_user;
   ```
2. 连接 `course_system` 导入表结构与统一实验数据：
   ```powershell
   psql -h 127.0.0.1 -p 5432 -U course_user -d course_system -v ON_ERROR_STOP=1 -f db/init.sql
   ```
3. 在启动 Tomcat 的进程环境中配置以下环境变量（修改后需重启 Tomcat）：
   - `COURSE_DB_URL`（示例：`jdbc:postgresql://localhost:5432/course_system`）
   - `COURSE_DB_USER`（示例：`course_user`）
   - `COURSE_DB_PASSWORD`（替换为本地实际密码）

---

## 3. 构建与部署步骤

1. 在项目根目录执行 Maven 构建：
   ```powershell
   mvn clean package
   ```
   构建完成后生成 `target/course-system.war`。
2. 停止 Tomcat（或清理旧的 `webapps/course-system` 目录与旧 WAR），将 `target/course-system.war` 复制到 Tomcat 的 `webapps/` 目录。
3. 确认进程已携带 `JAVA_HOME`（JDK 17）与 `COURSE_DB_*` 环境变量后启动 Tomcat 10.1.62。
4. 在浏览器访问：`http://localhost:8080/course-system/index.html`

---

## 4. 实验测试账号（虚构数据）

| 学号（`studentId`） | 姓名（`studentName`） | 密码（`password`） |
| :--- | :--- | :--- |
| `20260001` | 张三 | `demo123` |
| `20260002` | 李四 | `demo456` |

---

## 5. API 契约简介

所有接口均返回 `Content-Type: application/json; charset=UTF-8`、`Cache-Control: no-store`，顶层结构统一为 `{"code": ..., "message": ..., "data": ...}`：

- **`POST /course-system/api/login`**（`LoginServlet`）
  - 请求：`application/x-www-form-urlencoded; charset=UTF-8`，表单参数 `studentId`、`password`（必填、非空白、不重复、禁止放在 URL 查询字符串）。
  - 响应：
    - `200 / SUCCESS`：建立新 `HttpSession`（`studentId` 属性，超时 `1800` 秒），容器下发 `JSESSIONID` Cookie，返回 `Student`（不含密码）。
    - `400 / INVALID_PARAMETER`：参数缺失、空白、重复、含查询字符串或 Content-Type 非法（同时使旧 Session 失效）。
    - `401 / INVALID_CREDENTIALS`：学号不存在或密码不匹配（同时使旧 Session 失效）。
    - `500 / INTERNAL_ERROR`：数据库不可用等内部异常（同时使旧 Session 失效）。
- **`GET /course-system/api/courses`**（`CourseServlet`）
  - 依赖有效 `JSESSIONID` 会话（使用 `request.getSession(false)` 检查非空 `studentId`）。
  - 响应：
    - `200 / SUCCESS`：返回 `remaining > 0` 的课程数组，按 `courseId` 升序排列（无可选课程时返回 `[]`）。
    - `401 / UNAUTHORIZED`：未登录或会话已失效。
    - `500 / INTERNAL_ERROR`：数据库查询失败等内部异常。

---

## 6. 四层架构职责

- **Model 层**（`edu.course.model`）：`Student`、`StudentAccount`、`Course` 三个不可变 Java 17 `record` 公共契约模型。
- **View 层**（`src/main/webapp/`）：原生 HTML/CSS/JS（`index.html`、`courses.html`、`css/style.css`、`js/login.js`、`js/courses.js`），通过同源 `fetch` 调用 API，安全 DOM 渲染，不在浏览器端保存账号密码或会话标识。
- **Controller 层**（`edu.course.controller`）：`LoginServlet`、`CourseServlet` 与层内辅助类 `JsonSupport`，负责 HTTP 参数校验、Session 生命周期管理、调用 `CourseService` 以及标准 Java 手写 JSON 序列化。
- **Service 层**（`edu.course.service`）：`CourseService`，接收注入的 `CourseDao`，负责精确密码校验与过滤 `remaining > 0` 的可选课程，不依赖任何 Servlet/HTTP/Session 对象。
- **DAO 层**（`edu.course.dao`）：`CourseDao`，基于标准 JDBC `PreparedStatement` 与 `try-with-resources` 读取外部数据库，返回全部课程（含满员课程 `CS003`）与原始账号记录，不吞掉数据库异常。

---

## 7. 运行截图

### 登录页面（`index.html`）

![登录页面](screenshots/login.png)

### 可选课程页面（`courses.html`）

![课程页面](screenshots/courses.png)

---

## 8. 已完成测试与已知问题

- **验收测试清单（T01–T15）与扩展自测**：已全部验证通过：
  - T01–T05：双实验账号正常登录、大小写/空格敏感错误密码 `401`、不存在学号 `401`、缺失/空白/重复参数及非表单类型/查询字符串 `400`。
  - T06–T11：未登录直接请求 `/api/courses` 返回 `401` 且不新建 Session；登录后返回 `CS001`、`CS002`、`CS004` 三门课且字段与 JSON 数字类型正确；刷新 `courses.html` 会话持续有效；清除 Cookie 或再次错误登录后再请求课程均返回 `401`。
  - T12–T13：独立运行验证 DAO（返回全部 4 门课含 `CS003`）与 Service（过滤后 3 门课、`Student` 不含密码）；干净 `mvn clean package` 打包并部署至 Tomcat 10.1.62 运行正常。
  - T14–T15 & 扩展自测：临时将库中 `CS003` `remaining` 改为 `1` 后立即返回 4 门课，改回 `0` 后恢复 3 门；全部设为 `0` 时接口返回 `[]`；临时停止 PostgreSQL 服务时登录与课程接口均返回 `500 / INTERNAL_ERROR`，重启数据库后恢复正常。
- **已知问题**：暂无影响核心功能与接口契约的已知问题。
