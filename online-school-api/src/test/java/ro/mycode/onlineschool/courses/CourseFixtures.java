package ro.mycode.onlineschool.courses;

import java.math.BigDecimal;
import java.time.Instant;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.model.Course;

public final class CourseFixtures {

    private CourseFixtures() {
    }

    public static CourseRequest javaBasicsRequest() {
        return new CourseRequest("Java Basics", "Intro to Java", new BigDecimal("199.00"), 20);
    }

    public static Course javaBasicsCourse() {
        return Course.builder()
                .id(1L)
                .title("Java Basics")
                .description("Intro to Java")
                .price(new BigDecimal("199.00"))
                .capacity(20)
                .createdAt(Instant.parse("2026-01-01T10:00:00Z"))
                .build();
    }

    public static Course springCourse() {
        return Course.builder()
                .id(2L)
                .title("Spring Boot")
                .description(null)
                .price(new BigDecimal("299.00"))
                .capacity(10)
                .createdAt(Instant.parse("2026-01-02T10:00:00Z"))
                .build();
    }
}
