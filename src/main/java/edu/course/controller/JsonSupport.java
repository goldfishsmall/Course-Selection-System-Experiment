package edu.course.controller;

import edu.course.model.Course;
import edu.course.model.Student;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * 控制层内部使用的标准 Java JSON 序列化辅助类（不使用第三方 JSON 库）。
 */
final class JsonSupport {

    private JsonSupport() {
    }

    static void writeResponse(HttpServletResponse resp, int status, String code, String message, String dataJson)
            throws IOException {
        resp.setStatus(status);
        resp.setCharacterEncoding("UTF-8");
        resp.setContentType("application/json; charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");

        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        sb.append("\"code\":").append(quote(code)).append(',');
        sb.append("\"message\":").append(quote(message)).append(',');
        sb.append("\"data\":").append(dataJson == null ? "null" : dataJson);
        sb.append('}');

        resp.getWriter().write(sb.toString());
    }

    static String studentToJson(Student student) {
        if (student == null) {
            return "null";
        }
        return "{\"studentId\":" + quote(student.studentId())
                + ",\"studentName\":" + quote(student.studentName()) + "}";
    }

    static String coursesToJson(List<Course> courses) {
        if (courses == null || courses.isEmpty()) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder(courses.size() * 128);
        sb.append('[');
        for (int i = 0; i < courses.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            Course c = courses.get(i);
            sb.append('{');
            sb.append("\"courseId\":").append(quote(c.courseId())).append(',');
            sb.append("\"courseName\":").append(quote(c.courseName())).append(',');
            sb.append("\"teacherName\":").append(quote(c.teacherName())).append(',');
            sb.append("\"credits\":").append(c.credits()).append(',');
            sb.append("\"capacity\":").append(c.capacity()).append(',');
            sb.append("\"remaining\":").append(c.remaining());
            sb.append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 8);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
