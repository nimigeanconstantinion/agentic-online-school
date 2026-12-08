package ro.mycode.onlineschool.courses;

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
class CourseIT {

    private final String adminBearer = AuthSupport.bearer(new AuthSupport().adminToken());

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    private Teacher ana;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        ana = saveTeacher("Ana Popescu", "ana@school.test");
    }

    private Teacher saveTeacher(String fullName, String email) {
        return teacherRepository.save(Teacher.builder()
                .fullName(fullName)
                .email(email)
                .build());
    }

    private Course saveCourse(String title, String price, int capacity) {
        return saveCourse(title, price, capacity, ana);
    }

    private Course saveCourse(String title, String price, int capacity, Teacher teacher) {
        return courseRepository.save(Course.builder()
                .title(title)
                .description("d")
                .price(new BigDecimal(price))
                .capacity(capacity)
                .teacher(teacher)
                .build());
    }

    private String javaBasicsJson() {
        return """
                {"title": "Java Basics", "description": "Intro to Java", "price": 199.00, "capacity": 20, "teacherId": %d}
                """.formatted(ana.getId());
    }

    @Test
    void createPersistsCourseAndReturns201WithLocation() throws Exception {
        // Act
        String location = mockMvc.perform(post("/api/courses").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(javaBasicsJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Java Basics"))
                .andExpect(jsonPath("$.capacity").value(20))
                .andExpect(jsonPath("$.availableSeats").value(20))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.teacher.id").value(ana.getId()))
                .andExpect(jsonPath("$.teacher.fullName").value("Ana Popescu"))
                .andReturn().getResponse().getHeader("Location");

        // Assert
        List<Course> saved = courseRepository.findAll();
        assertThat(saved).hasSize(1);
        assertThat(location).isEqualTo("/api/courses/" + saved.get(0).getId());
        assertThat(saved.get(0).getTitle()).isEqualTo("Java Basics");
        assertThat(saved.get(0).getDescription()).isEqualTo("Intro to Java");
        assertThat(saved.get(0).getPrice()).isEqualByComparingTo("199.00");
        assertThat(saved.get(0).getCapacity()).isEqualTo(20);
        assertThat(saved.get(0).getCreatedAt()).isNotNull();
    }

    @Test
    void createReturns404ForUnknownTeacherAndAddsNoRow() throws Exception {
        // Arrange
        String json = """
                {"title": "T", "price": 1, "capacity": 1, "teacherId": 999999}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/courses").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 999999 not found"));
        assertThat(courseRepository.count()).isZero();
    }

    @Test
    void createReturns409OnDuplicateTitleAndAddsNoRow() throws Exception {
        // Arrange
        saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(post("/api/courses").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(javaBasicsJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java Basics' already exists"));
        assertThat(courseRepository.count()).isEqualTo(1);
    }

    @Test
    void createReturns400WithFieldErrorAndAddsNoRow() throws Exception {
        // Arrange
        String invalidJson = """
                {"title": "x", "price": 1, "capacity": 0}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/courses").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capacity").exists())
                .andExpect(jsonPath("$.errors.teacherId").exists());
        assertThat(courseRepository.count()).isZero();
    }

    @Test
    void searchReturnsFirstPageOrderedByTitleWithDefaults() throws Exception {
        // Arrange
        saveCourse("Spring Boot", "299.00", 10);
        saveCourse("Algorithms", "149.00", 30);
        saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].title").value("Algorithms"))
                .andExpect(jsonPath("$.content[1].title").value("Java Basics"))
                .andExpect(jsonPath("$.content[2].title").value("Spring Boot"))
                .andExpect(jsonPath("$.content[0].teacher.fullName").value("Ana Popescu"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void searchFiltersByTitleIgnoringCaseAndByTeacher() throws Exception {
        // Arrange
        Teacher bogdan = saveTeacher("Bogdan Ionescu", "bogdan@school.test");
        saveCourse("Java Basics", "199.00", 20);
        saveCourse("Advanced JAVA", "299.00", 20, bogdan);
        saveCourse("Spring Boot", "299.00", 10, bogdan);

        // Act + Assert
        mockMvc.perform(get("/api/courses").param("search", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].title").value("Advanced JAVA"))
                .andExpect(jsonPath("$.content[1].title").value("Java Basics"));
        mockMvc.perform(get("/api/courses").param("search", "java").param("teacherId", bogdan.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Advanced JAVA"));
    }

    @Test
    void searchTreatsLikeWildcardsAsLiteralText() throws Exception {
        // Arrange
        saveCourse("Java 100% practic", "199.00", 20);
        saveCourse("Spring Boot", "299.00", 10);
        saveCourse("snake_case in Python", "149.00", 30);

        // Act + Assert
        mockMvc.perform(get("/api/courses").param("search", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Java 100% practic"));
        mockMvc.perform(get("/api/courses").param("search", "_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("snake_case in Python"));
    }

    @Test
    void searchReturns400WithFieldErrorForNonNumericSize() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("size", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").value("Invalid value 'abc'"));
    }

    @Test
    void findByIdReturns400WithFieldErrorForNonNumericId() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
    }

    @Test
    void searchPagesAndSortsByPriceDescending() throws Exception {
        // Arrange
        saveCourse("A", "100.00", 5);
        saveCourse("B", "300.00", 5);
        saveCourse("C", "200.00", 5);

        // Act + Assert
        mockMvc.perform(get("/api/courses").param("sort", "price").param("direction", "desc")
                        .param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("A"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void searchReturns400ForSizeAboveMaximum() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void findByIdReturnsCourseAnd404ForUnknownId() throws Exception {
        // Arrange
        Course course = saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(get("/api/courses/" + course.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Basics"))
                .andExpect(jsonPath("$.availableSeats").value(20))
                .andExpect(jsonPath("$.teacher.email").value("ana@school.test"));
        mockMvc.perform(get("/api/courses/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 999999 not found"));
    }

    @Test
    void updateChangesStoredCourseAndTeacher() throws Exception {
        // Arrange
        Teacher bogdan = saveTeacher("Bogdan Ionescu", "bogdan@school.test");
        Course course = saveCourse("Java Basics", "199.00", 20);
        String updateJson = """
                {"title": "Java Advanced", "description": "Deep dive", "price": 250.50, "capacity": 15, "teacherId": %d}
                """.formatted(bogdan.getId());

        // Act
        mockMvc.perform(put("/api/courses/" + course.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Advanced"))
                .andExpect(jsonPath("$.teacher.id").value(bogdan.getId()));

        // Assert
        Course stored = courseRepository.findById(course.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Java Advanced");
        assertThat(stored.getDescription()).isEqualTo("Deep dive");
        assertThat(stored.getPrice()).isEqualByComparingTo("250.50");
        assertThat(stored.getCapacity()).isEqualTo(15);
        assertThat(stored.getTeacher().getId()).isEqualTo(bogdan.getId());
    }

    @Test
    void updateKeepsOwnTitleButReturns409ForTitleOfAnotherCourse() throws Exception {
        // Arrange
        Course first = saveCourse("Java Basics", "199.00", 20);
        saveCourse("Spring Boot", "299.00", 10);

        // Act + Assert
        mockMvc.perform(put("/api/courses/" + first.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(javaBasicsJson()))
                .andExpect(status().isOk());
        String takenJson = """
                {"title": "Spring Boot", "price": 199.00, "capacity": 20, "teacherId": %d}
                """.formatted(ana.getId());
        mockMvc.perform(put("/api/courses/" + first.getId()).header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(takenJson))
                .andExpect(status().isConflict());
        assertThat(courseRepository.findById(first.getId()).orElseThrow().getTitle()).isEqualTo("Java Basics");
    }

    @Test
    void updateReturns404ForUnknownId() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/courses/999999").header("Authorization", adminBearer)
                        .contentType(MediaType.APPLICATION_JSON).content(javaBasicsJson()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesCourseAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Course course = saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/" + course.getId()).header("Authorization", adminBearer))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/courses/" + course.getId()).header("Authorization", adminBearer))
                .andExpect(status().isNotFound());
        assertThat(courseRepository.count()).isZero();
    }
}
