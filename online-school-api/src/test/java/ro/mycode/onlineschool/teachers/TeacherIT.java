package ro.mycode.onlineschool.teachers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TeacherIT {

    private static final String ANA_JSON = """
            {"fullName": "Ana Popescu", "email": "ana@school.test"}
            """;

    private final String adminBearer = AuthSupport.bearer(new AuthSupport().adminToken());

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TeacherRepository teacherRepository;

    @Autowired
    private CourseRepository courseRepository;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
    }

    private Teacher saveTeacher(String fullName, String email) {
        return teacherRepository.save(Teacher.builder()
                .fullName(fullName)
                .email(email)
                .build());
    }

    @Test
    void createPersistsTeacherAndReturns201WithLocation() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/teachers").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(ANA_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Ana Popescu"))
                .andReturn().getResponse().getHeader("Location");

        // Assert
        List<Teacher> saved = teacherRepository.findAll();
        assertThat(saved).hasSize(1);
        assertThat(location).isEqualTo("/api/teachers/" + saved.get(0).getId());
        assertThat(saved.get(0).getFullName()).isEqualTo("Ana Popescu");
        assertThat(saved.get(0).getEmail()).isEqualTo("ana@school.test");
    }

    @Test
    void createReturns409OnDuplicateEmailAndAddsNoRow() throws Exception {
        // Arrange
        saveTeacher("Ana Popescu", "ana@school.test");

        // Act + Assert
        mockMvc.perform(post("/api/teachers").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(ANA_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with email 'ana@school.test' already exists"));
        assertThat(teacherRepository.count()).isEqualTo(1);
    }

    @Test
    void findAllReturnsTeachersOrderedByName() throws Exception {
        // Arrange
        saveTeacher("Bogdan Ionescu", "bogdan@school.test");
        saveTeacher("Ana Popescu", "ana@school.test");
        saveTeacher("Cristina Dobre", "cristina@school.test");

        // Act + Assert
        mockMvc.perform(get("/api/teachers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].fullName").value("Ana Popescu"))
                .andExpect(jsonPath("$[1].fullName").value("Bogdan Ionescu"))
                .andExpect(jsonPath("$[2].fullName").value("Cristina Dobre"));
    }

    @Test
    void findByIdReturnsTeacherAnd404ForUnknownId() throws Exception {
        // Arrange
        Teacher teacher = saveTeacher("Ana Popescu", "ana@school.test");

        // Act + Assert
        mockMvc.perform(get("/api/teachers/" + teacher.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ana@school.test"));
        mockMvc.perform(get("/api/teachers/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 999999 not found"));
    }

    @Test
    void updateChangesStoredTeacher() throws Exception {
        // Arrange
        Teacher teacher = saveTeacher("Ana Popescu", "ana@school.test");
        String updateJson = """
                {"fullName": "Ana Maria Popescu", "email": "ana.maria@school.test"}
                """;

        // Act
        mockMvc.perform(put("/api/teachers/" + teacher.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Maria Popescu"));

        // Assert
        Teacher stored = teacherRepository.findById(teacher.getId()).orElseThrow();
        assertThat(stored.getFullName()).isEqualTo("Ana Maria Popescu");
        assertThat(stored.getEmail()).isEqualTo("ana.maria@school.test");
    }

    @Test
    void updateKeepsOwnEmailButReturns409ForEmailOfAnotherTeacher() throws Exception {
        // Arrange
        Teacher first = saveTeacher("Ana Popescu", "ana@school.test");
        saveTeacher("Bogdan Ionescu", "bogdan@school.test");

        // Act + Assert
        mockMvc.perform(put("/api/teachers/" + first.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(ANA_JSON))
                .andExpect(status().isOk());
        String takenJson = """
                {"fullName": "Ana Popescu", "email": "bogdan@school.test"}
                """;
        mockMvc.perform(put("/api/teachers/" + first.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(takenJson))
                .andExpect(status().isConflict());
        assertThat(teacherRepository.findById(first.getId()).orElseThrow().getEmail()).isEqualTo("ana@school.test");
    }

    @Test
    void deleteReturns409WhenTeacherHasCoursesAndKeepsTeacher() throws Exception {
        // Arrange
        Teacher teacher = saveTeacher("Ana Popescu", "ana@school.test");
        courseRepository.save(Course.builder()
                .title("Java Basics")
                .price(new BigDecimal("199.00"))
                .capacity(20)
                .teacher(teacher)
                .build());

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/" + teacher.getId()).header("Authorization", adminBearer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with id " + teacher.getId() + " still has courses"));
        assertThat(teacherRepository.existsById(teacher.getId())).isTrue();
    }

    @Test
    void deleteRemovesTeacherAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Teacher teacher = saveTeacher("Ana Popescu", "ana@school.test");

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/" + teacher.getId()).header("Authorization", adminBearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/teachers/" + teacher.getId()).header("Authorization", adminBearer))
                .andExpect(status().isNotFound());
        assertThat(teacherRepository.count()).isZero();
    }
}
