package edu.course.dao;

import edu.course.model.Course;
import edu.course.model.StudentAccount;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * 数据访问层：通过标准 JDBC 访问外部独立数据库，读取学生账号与课程数据。
 */
public class CourseDao {

    private static final String ENV_DB_URL = "COURSE_DB_URL";
    private static final String ENV_DB_USER = "COURSE_DB_USER";
    private static final String ENV_DB_PASSWORD = "COURSE_DB_PASSWORD";

    private static final String SQL_FIND_STUDENT_BY_ID =
            "SELECT student_id, student_name, password FROM students WHERE student_id = ?";

    private static final String SQL_FIND_ALL_COURSES =
            "SELECT course_id, course_name, teacher_name, credits, capacity, remaining "
                    + "FROM courses ORDER BY course_id ASC";

    public CourseDao() {
        // 按契约要求不在构造时建立连接、清空或重建数据库
    }

    public StudentAccount findStudentById(String studentId) {
        if (studentId == null || studentId.isEmpty()) {
            return null;
        }

        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_STUDENT_BY_ID)) {
            ps.setString(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String dbStudentId = rs.getString("student_id");
                // 在应用层再次做精确逐字符校验，防止不同数据库默认排序规则忽略大小写或尾部空格
                if (!studentId.equals(dbStudentId)) {
                    return null;
                }
                String studentName = rs.getString("student_name");
                String password = rs.getString("password");
                return new StudentAccount(dbStudentId, studentName, password);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to query student account from database", e);
        }
    }

    public List<Course> findAllCourses() {
        List<Course> courses = new ArrayList<>();
        try (Connection conn = openConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_FIND_ALL_COURSES);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                courses.add(new Course(
                        rs.getString("course_id"),
                        rs.getString("course_name"),
                        rs.getString("teacher_name"),
                        rs.getInt("credits"),
                        rs.getInt("capacity"),
                        rs.getInt("remaining")
                ));
            }
            return List.copyOf(courses);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to query courses from database", e);
        }
    }

    private Connection openConnection() throws SQLException {
        String url = readEnv(ENV_DB_URL);
        if (url == null || url.isBlank()) {
            throw new IllegalStateException("Database connection URL environment variable is not configured");
        }
        String trimmedUrl = url.trim();
        if (trimmedUrl.startsWith("jdbc:postgresql:")) {
            ensurePostgresDriverLoaded();
        }

        Properties props = new Properties();
        String user = readEnv(ENV_DB_USER);
        if (user != null && !user.isBlank()) {
            props.setProperty("user", user);
        }
        String password = readEnv(ENV_DB_PASSWORD);
        if (password != null && !password.isEmpty()) {
            props.setProperty("password", password);
        }
        if (trimmedUrl.startsWith("jdbc:postgresql:")) {
            props.setProperty("connectTimeout", "5");
            props.setProperty("socketTimeout", "10");
        }
        return DriverManager.getConnection(trimmedUrl, props);
    }

    private static void ensurePostgresDriverLoaded() {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("PostgreSQL JDBC driver class is unavailable", e);
        }
    }

    private static String readEnv(String name) {
        return System.getenv(name);
    }
}
