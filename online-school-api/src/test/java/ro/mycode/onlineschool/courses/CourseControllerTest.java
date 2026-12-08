package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.courses.controller.CourseController;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.mapper.CourseMapper;
import ro.mycode.onlineschool.courses.service.CourseCommandService;
import ro.mycode.onlineschool.courses.service.CourseQueryService;
import ro.mycode.onlineschool.system.PageResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;

@WebMvcTest(CourseController.class)
@AutoConfigureMockMvc(addFilters = false)
class CourseControllerTest {

    private static final String VALID_JSON = """
            {"title": "Java Basics", "description": "Intro to Java", "price": 199.00, "capacity": 20, "teacherId": 1}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CourseCommandService courseCommandService;

    @MockitoBean
    private CourseQueryService courseQueryService;

    private CourseResponse javaBasicsResponse() {
        return CourseMapper.toResponse(CourseFixtures.javaBasicsCourse());
    }

    @Test
    void searchReturns200WithPageOfCourses() throws Exception {
        // Arrange
        when(courseQueryService.search(any(CourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(javaBasicsResponse()), 0, 12, 1, 1));

        // Act + Assert
        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Java Basics"))
                .andExpect(jsonPath("$.content[0].availableSeats").value(20))
                .andExpect(jsonPath("$.content[0].teacher.fullName").value("Ana Popescu"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.size").value(12));
    }

    @Test
    void searchAppliesDefaultsAndPassesFilters() throws Exception {
        // Arrange
        when(courseQueryService.search(any(CourseSearchRequest.class)))
                .thenReturn(new PageResponse<>(List.of(), 0, 12, 0, 0));

        // Act
        mockMvc.perform(get("/api/courses").param("teacherId", "3").param("search", "java"))
                .andExpect(status().isOk());

        // Assert
        ArgumentCaptor<CourseSearchRequest> captor = ArgumentCaptor.forClass(CourseSearchRequest.class);
        verify(courseQueryService).search(captor.capture());
        assertThat(captor.getValue()).isEqualTo(new CourseSearchRequest(3L, "java", 0, 12, "title", "asc"));
    }

    @Test
    void searchReturns400WhenSizeExceedsMaximum() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.size").exists());
    }

    @Test
    void searchReturns400WhenSortFieldIsNotAllowed() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("sort", "capacity"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sort").exists());
    }

    @Test
    void searchReturns400WhenDirectionIsNotAllowed() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("direction", "up"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.direction").exists());
    }

    @Test
    void searchReturns400WhenPageIsNegative() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.page").exists());
    }

    @Test
    void findByIdReturns200() throws Exception {
        // Arrange
        when(courseQueryService.findById(1L)).thenReturn(javaBasicsResponse());

        // Act + Assert
        mockMvc.perform(get("/api/courses/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Java Basics"));
    }

    @Test
    void findByIdReturns404WithDetailWhenCourseIsMissing() throws Exception {
        // Arrange
        when(courseQueryService.findById(99L)).thenThrow(new CourseNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(get("/api/courses/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 not found"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class))).thenReturn(javaBasicsResponse());

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/courses/1"))
                .andExpect(jsonPath("$.title").value("Java Basics"));
    }

    @Test
    void createReturns404WithDetailWhenTeacherIsMissing() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class)))
                .thenThrow(new TeacherNotFoundException(1L));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 1 not found"));
    }

    @Test
    void createReturns409WithDetailWhenTitleIsTaken() throws Exception {
        // Arrange
        when(courseCommandService.create(any(CourseRequest.class)))
                .thenThrow(new CourseAlreadyExistsException("Java Basics"));

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java Basics' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"title": "", "price": -1, "capacity": 0}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.capacity").exists())
                .andExpect(jsonPath("$.errors.teacherId").exists());
    }

    @Test
    void updateReturns200() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(1L), any(CourseRequest.class))).thenReturn(javaBasicsResponse());

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java Basics"));
    }

    @Test
    void updateReturns404WithDetailWhenCourseIsMissing() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(99L), any(CourseRequest.class)))
                .thenThrow(new CourseNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(put("/api/courses/99").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 not found"));
    }

    @Test
    void updateReturns409WithDetailWhenTitleIsTaken() throws Exception {
        // Arrange
        when(courseCommandService.update(eq(1L), any(CourseRequest.class)))
                .thenThrow(new CourseAlreadyExistsException("Java Basics"));

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Course with title 'Java Basics' already exists"));
    }

    @Test
    void updateReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Arrange
        String invalidJson = """
                {"title": "", "price": -1, "capacity": 0}
                """;

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").contentType(MediaType.APPLICATION_JSON).content(invalidJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.capacity").exists());
    }

    @Test
    void deleteReturns204WithoutBody() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/courses/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(courseCommandService).delete(1L);
    }

    @Test
    void deleteReturns404WithDetailWhenCourseIsMissing() throws Exception {
        // Arrange
        doThrow(new CourseNotFoundException(99L)).when(courseCommandService).delete(99L);

        // Act + Assert
        mockMvc.perform(delete("/api/courses/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course with id 99 not found"));
    }
}
