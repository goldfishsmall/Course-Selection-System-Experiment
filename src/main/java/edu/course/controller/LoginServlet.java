package edu.course.controller;

import edu.course.dao.CourseDao;
import edu.course.model.Student;
import edu.course.service.CourseService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * 登录控制层：处理 POST /api/login 请求，管理参数校验与 HttpSession 生命周期。
 */
@WebServlet("/api/login")
public class LoginServlet extends HttpServlet {

    private static final int SESSION_MAX_INACTIVE_SECONDS = 1800;

    private final CourseService service = new CourseService(new CourseDao());

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            req.setCharacterEncoding("UTF-8");

            if (hasQueryString(req) || !isFormUrlEncoded(req.getContentType())) {
                invalidateExistingSession(req);
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_PARAMETER", "学号和密码参数无效", null);
                return;
            }

            String[] studentIds = req.getParameterValues("studentId");
            String[] passwords = req.getParameterValues("password");
            if (!isSingleNonBlankParam(studentIds) || !isSingleNonBlankParam(passwords)) {
                invalidateExistingSession(req);
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_PARAMETER", "学号和密码参数无效", null);
                return;
            }

            String studentId = studentIds[0];
            String password = passwords[0];
            Student student = service.login(studentId, password);

            // 无论成功或失败均先清除旧会话，确保成功时重置会话 ID、失败时不保留旧登录态
            invalidateExistingSession(req);

            if (student == null) {
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_UNAUTHORIZED,
                        "INVALID_CREDENTIALS", "学号或密码错误", null);
                return;
            }

            HttpSession session = req.getSession(true);
            session.setMaxInactiveInterval(SESSION_MAX_INACTIVE_SECONDS);
            session.setAttribute("studentId", student.studentId());

            JsonSupport.writeResponse(resp, HttpServletResponse.SC_OK,
                    "SUCCESS", "登录成功", JsonSupport.studentToJson(student));
        } catch (Exception ex) {
            invalidateExistingSessionSafely(req);
            getServletContext().log("Error in LoginServlet: " + ex.getClass().getSimpleName());
            if (!resp.isCommitted()) {
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "INTERNAL_ERROR", "服务器内部错误", null);
            }
        }
    }

    private static boolean hasQueryString(HttpServletRequest req) {
        return req.getQueryString() != null;
    }

    private static boolean isFormUrlEncoded(String contentType) {
        if (contentType == null) {
            return false;
        }
        int semicolonIndex = contentType.indexOf(';');
        String mediaType = (semicolonIndex >= 0 ? contentType.substring(0, semicolonIndex) : contentType).trim();
        return "application/x-www-form-urlencoded".equalsIgnoreCase(mediaType);
    }

    private static boolean isSingleNonBlankParam(String[] values) {
        return values != null && values.length == 1 && values[0] != null && !values[0].isBlank();
    }

    private static void invalidateExistingSession(HttpServletRequest req) {
        HttpSession existing = req.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
    }

    private static void invalidateExistingSessionSafely(HttpServletRequest req) {
        try {
            invalidateExistingSession(req);
        } catch (Exception ignored) {
            // 会话可能已经失效，忽略清理异常以便继续返回 500
        }
    }
}
