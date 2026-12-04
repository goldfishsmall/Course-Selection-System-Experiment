package edu.course.controller;

import edu.course.dao.CourseDao;
import edu.course.model.Course;
import edu.course.service.CourseService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

/**
 * 课程控制层：处理 GET /api/courses 请求，校验已有会话并返回可选课程列表。
 */
@WebServlet("/api/courses")
public class CourseServlet extends HttpServlet {

    private final CourseService service = new CourseService(new CourseDao());

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            HttpSession session = req.getSession(false);
            Object studentIdAttr = session == null ? null : session.getAttribute("studentId");
            if (!(studentIdAttr instanceof String studentId) || studentId.isBlank()) {
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_UNAUTHORIZED,
                        "UNAUTHORIZED", "请先登录", null);
                return;
            }

            List<Course> courses = service.getAvailableCourses();
            JsonSupport.writeResponse(resp, HttpServletResponse.SC_OK,
                    "SUCCESS", "查询成功", JsonSupport.coursesToJson(courses));
        } catch (Exception ex) {
            getServletContext().log("Error in CourseServlet: " + ex.getClass().getSimpleName());
            if (!resp.isCommitted()) {
                JsonSupport.writeResponse(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "INTERNAL_ERROR", "服务器内部错误", null);
            }
        }
    }
}
