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

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CourseIT {

    private static final String JAVA_BASICS_JSON = """
            {"title": "Java Basics", "description": "Intro to Java", "price": 199.00, "capacity": 20}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
    }

    private Course saveCourse(String title, String price, int capacity) {
        return courseRepository.save(Course.builder()
                .title(title)
                .description("d")
                .price(new BigDecimal(price))
                .capacity(capacity)
                .build());
    }

    @Test
    void createPersistsCourseAndReturns201WithLocation() throws Exception {
        // Act
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(JAVA_BASICS_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.title").value("Java Basics"))
                .andExpect(jsonPath("$.capacity").value(20))
                .andExpect(jsonPath("$.availableSeats").value(20))
                .andExpect(jsonPath("$.createdAt").exists());

        // Assert
        List<Course> saved = courseRepository.findAll();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getTitle()).isEqualTo("Java Basics");
        assertThat(saved.get(0).getDescription()).isEqualTo("Intro to Java");
        assertThat(saved.get(0).getPrice()).isEqualByComparingTo("199.00");
        assertThat(saved.get(0).getCapacity()).isEqualTo(20);
        assertThat(saved.get(0).getCreatedAt()).isNotNull();
    }

    @Test
    void createReturns409OnDuplicateTitleAndAddsNoRow() throws Exception {
        // Arrange
        saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(JAVA_BASICS_JSON))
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
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capacity").exists());
        assertThat(courseRepository.count()).isZero();
    }

    @Test
    void findAllReturnsCoursesOrderedByTitle() throws Exception {
        // Arrange
        saveCourse("Spring Boot", "299.00", 10);
        saveCourse("Algorithms", "149.00", 30);
        saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Algorithms"))
                .andExpect(jsonPath("$[1].title").value("Java Basics"))
                .andExpect(jsonPath("$[2].title").value("Spring Boot"));
    }

    @Test
    void findByIdReturnsCourseAnd404ForUnknownId() throws Exception {
        // Arrange
        Course course = saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(get("/api/courses/" + course.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Basics"))
                .andExpect(jsonPath("$.availableSeats").value(20));
        mockMvc.perform(get("/api/courses/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 999999 not found"));
    }

    @Test
    void updateChangesStoredCourse() throws Exception {
        // Arrange
        Course course = saveCourse("Java Basics", "199.00", 20);
        String updateJson = """
                {"title": "Java Advanced", "description": "Deep dive", "price": 250.50, "capacity": 15}
                """;

        // Act
        mockMvc.perform(put("/api/courses/" + course.getId()).contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Advanced"));

        // Assert
        Course stored = courseRepository.findById(course.getId()).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Java Advanced");
        assertThat(stored.getDescription()).isEqualTo("Deep dive");
        assertThat(stored.getPrice()).isEqualByComparingTo("250.50");
        assertThat(stored.getCapacity()).isEqualTo(15);
    }

    @Test
    void updateKeepsOwnTitleButReturns409ForTitleOfAnotherCourse() throws Exception {
        // Arrange
        Course first = saveCourse("Java Basics", "199.00", 20);
        saveCourse("Spring Boot", "299.00", 10);

        // Act + Assert
        mockMvc.perform(put("/api/courses/" + first.getId()).contentType(MediaType.APPLICATION_JSON).content(JAVA_BASICS_JSON))
                .andExpect(status().isOk());
        String takenJson = """
                {"title": "Spring Boot", "price": 199.00, "capacity": 20}
                """;
        mockMvc.perform(put("/api/courses/" + first.getId()).contentType(MediaType.APPLICATION_JSON).content(takenJson))
                .andExpect(status().isConflict());
        assertThat(courseRepository.findById(first.getId()).orElseThrow().getTitle()).isEqualTo("Java Basics");
    }

    @Test
    void updateReturns404ForUnknownId() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/courses/999999").contentType(MediaType.APPLICATION_JSON).content(JAVA_BASICS_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteRemovesCourseAndSecondDeleteReturns404() throws Exception {
        // Arrange
        Course course = saveCourse("Java Basics", "199.00", 20);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/" + course.getId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/courses/" + course.getId()))
                .andExpect(status().isNotFound());
        assertThat(courseRepository.count()).isZero();
    }
}
