package ro.mycode.onlineschool.teachers;

import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.model.Teacher;

public final class TeacherFixtures {

    private TeacherFixtures() {
    }

    public static TeacherRequest anaRequest() {
        return new TeacherRequest("Ana Popescu", "ana@school.test");
    }

    public static TeacherResponse anaResponse() {
        return new TeacherResponse(1L, "Ana Popescu", "ana@school.test");
    }

    public static Teacher ana() {
        return Teacher.builder()
                .id(1L)
                .fullName("Ana Popescu")
                .email("ana@school.test")
                .build();
    }

    public static Teacher bogdan() {
        return Teacher.builder()
                .id(2L)
                .fullName("Bogdan Ionescu")
                .email("bogdan@school.test")
                .build();
    }
}
