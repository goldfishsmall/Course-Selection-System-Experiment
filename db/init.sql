-- 实验数据库初始化脚本（PostgreSQL，UTF-8 编码）
-- 说明：本脚本可安全重复执行，仅创建缺失的表结构并幂等恢复 6.2 节统一实验数据，
-- 不会清空或破坏表内已存在的非实验测试数据。
-- 请先连接至目标实验数据库（如 course_system）后再执行本脚本。

CREATE TABLE IF NOT EXISTS students (
    student_id   VARCHAR(32)  PRIMARY KEY,
    student_name VARCHAR(64)  NOT NULL,
    password     VARCHAR(128) NOT NULL
);

CREATE TABLE IF NOT EXISTS courses (
    course_id    VARCHAR(32)  PRIMARY KEY,
    course_name  VARCHAR(128) NOT NULL,
    teacher_name VARCHAR(64)  NOT NULL,
    credits      INTEGER      NOT NULL CHECK (credits > 0),
    capacity     INTEGER      NOT NULL CHECK (capacity > 0),
    remaining    INTEGER      NOT NULL CHECK (remaining >= 0 AND remaining <= capacity)
);

-- 统一实验学生账号（仅虚构实验数据）
INSERT INTO students (student_id, student_name, password)
VALUES
    ('20260001', '张三', 'demo123'),
    ('20260002', '李四', 'demo456')
ON CONFLICT (student_id) DO UPDATE
SET student_name = EXCLUDED.student_name,
    password     = EXCLUDED.password;

-- 统一实验课程数据（包含 remaining = 0 的 CS003）
INSERT INTO courses (course_id, course_name, teacher_name, credits, capacity, remaining)
VALUES
    ('CS001', 'Web应用开发', '王老师', 3, 40, 15),
    ('CS002', '计算机网络', '李老师', 4, 50, 8),
    ('CS003', '数据库原理', '张老师', 3, 40, 0),
    ('CS004', '操作系统', '刘老师', 4, 60, 20)
ON CONFLICT (course_id) DO UPDATE
SET course_name  = EXCLUDED.course_name,
    teacher_name = EXCLUDED.teacher_name,
    credits      = EXCLUDED.credits,
    capacity     = EXCLUDED.capacity,
    remaining    = EXCLUDED.remaining;
