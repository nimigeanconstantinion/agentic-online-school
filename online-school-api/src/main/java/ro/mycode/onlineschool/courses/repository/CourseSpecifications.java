package ro.mycode.onlineschool.courses.repository;

import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlineschool.courses.model.Course;

public final class CourseSpecifications {

    private CourseSpecifications() {
    }

    public static Specification<Course> hasTeacher(Long teacherId) {
        return (root, query, builder) -> teacherId == null
                ? null
                : builder.equal(root.get("teacher").get("id"), teacherId);
    }

    public static Specification<Course> titleContains(String search) {
        return (root, query, builder) -> search == null || search.isBlank()
                ? null
                : builder.like(builder.lower(root.get("title")), "%" + escapeLike(search.trim().toLowerCase()) + "%", '\\');
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
