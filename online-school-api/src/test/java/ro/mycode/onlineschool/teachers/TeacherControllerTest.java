package ro.mycode.onlineschool.teachers;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.teachers.controller.TeacherController;
import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.exceptions.TeacherAlreadyExistsException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherInUseException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.service.TeacherCommandService;
import ro.mycode.onlineschool.teachers.service.TeacherQueryService;

@WebMvcTest(TeacherController.class)
@AutoConfigureMockMvc(addFilters = false)
class TeacherControllerTest {

    private static final String VALID_JSON = """
            {"fullName": "Ana Popescu", "email": "ana@school.test"}
            """;

    private static final String INVALID_JSON = """
            {"fullName": "", "email": "not-an-email"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeacherCommandService teacherCommandService;

    @MockitoBean
    private TeacherQueryService teacherQueryService;

    @Test
    void findAllReturns200WithTeachers() throws Exception {
        // Arrange
        when(teacherQueryService.findAll()).thenReturn(List.of(TeacherFixtures.anaResponse()));

        // Act + Assert
        mockMvc.perform(get("/api/teachers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Ana Popescu"))
                .andExpect(jsonPath("$[0].email").value("ana@school.test"));
    }

    @Test
    void findByIdReturns200() throws Exception {
        // Arrange
        when(teacherQueryService.findById(1L)).thenReturn(TeacherFixtures.anaResponse());

        // Act + Assert
        mockMvc.perform(get("/api/teachers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void findByIdReturns404WithDetailWhenTeacherIsMissing() throws Exception {
        // Arrange
        when(teacherQueryService.findById(99L)).thenThrow(new TeacherNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(get("/api/teachers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 99 not found"));
    }

    @Test
    void findByIdReturns400WithFieldErrorWhenIdIsNotNumeric() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/teachers/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.id").value("Invalid value 'abc'"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        // Arrange
        when(teacherCommandService.create(any(TeacherRequest.class))).thenReturn(TeacherFixtures.anaResponse());

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/teachers/1"))
                .andExpect(jsonPath("$.email").value("ana@school.test"));
    }

    @Test
    void createReturns409WithDetailWhenEmailIsTaken() throws Exception {
        // Arrange
        when(teacherCommandService.create(any(TeacherRequest.class)))
                .thenThrow(new TeacherAlreadyExistsException("ana@school.test"));

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with email 'ana@school.test' already exists"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void updateReturns200() throws Exception {
        // Arrange
        when(teacherCommandService.update(eq(1L), any(TeacherRequest.class))).thenReturn(TeacherFixtures.anaResponse());

        // Act + Assert
        mockMvc.perform(put("/api/teachers/1").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ana Popescu"));
    }

    @Test
    void updateReturns404WithDetailWhenTeacherIsMissing() throws Exception {
        // Arrange
        when(teacherCommandService.update(eq(99L), any(TeacherRequest.class)))
                .thenThrow(new TeacherNotFoundException(99L));

        // Act + Assert
        mockMvc.perform(put("/api/teachers/99").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 99 not found"));
    }

    @Test
    void updateReturns409WithDetailWhenEmailIsTaken() throws Exception {
        // Arrange
        when(teacherCommandService.update(eq(1L), any(TeacherRequest.class)))
                .thenThrow(new TeacherAlreadyExistsException("ana@school.test"));

        // Act + Assert
        mockMvc.perform(put("/api/teachers/1").contentType(MediaType.APPLICATION_JSON).content(VALID_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with email 'ana@school.test' already exists"));
    }

    @Test
    void updateReturns400WithFieldErrorsWhenRequestIsInvalid() throws Exception {
        // Act + Assert
        mockMvc.perform(put("/api/teachers/1").contentType(MediaType.APPLICATION_JSON).content(INVALID_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void deleteReturns204WithoutBody() throws Exception {
        // Act + Assert
        mockMvc.perform(delete("/api/teachers/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(teacherCommandService).delete(1L);
    }

    @Test
    void deleteReturns409WithDetailWhenTeacherHasCourses() throws Exception {
        // Arrange
        doThrow(new TeacherInUseException(1L)).when(teacherCommandService).delete(1L);

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Teacher with id 1 still has courses"));
    }

    @Test
    void deleteReturns404WithDetailWhenTeacherIsMissing() throws Exception {
        // Arrange
        doThrow(new TeacherNotFoundException(99L)).when(teacherCommandService).delete(99L);

        // Act + Assert
        mockMvc.perform(delete("/api/teachers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Teacher with id 99 not found"));
    }
}
