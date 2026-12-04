package edu.course.service;

import edu.course.dao.CourseDao;
import edu.course.model.Course;
import edu.course.model.Student;
import edu.course.model.StudentAccount;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 业务逻辑层：负责学生身份验证与可选课程筛选，不依赖 HTTP / Servlet / Session。
 */
public class CourseService {

    private final CourseDao dao;

    public CourseService(CourseDao dao) {
        this.dao = Objects.requireNonNull(dao, "dao must not be null");
    }

    public Student login(String studentId, String password) {
        if (studentId == null || studentId.isBlank() || password == null || password.isBlank()) {
            return null;
        }
        StudentAccount account = dao.findStudentById(studentId);
        if (account == null || !studentId.equals(account.studentId()) || !password.equals(account.password())) {
            return null;
        }
        return new Student(account.studentId(), account.studentName());
    }

    public List<Course> getAvailableCourses() {
        return dao.findAllCourses().stream()
                .filter(course -> course != null && course.remaining() > 0)
                .sorted(Comparator.comparing(Course::courseId))
                .toList();
    }
}
