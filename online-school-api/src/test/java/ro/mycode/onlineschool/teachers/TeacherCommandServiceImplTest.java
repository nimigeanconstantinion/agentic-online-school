package ro.mycode.onlineschool.teachers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.teachers.dto.TeacherRequest;
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherAlreadyExistsException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherInUseException;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.teachers.service.TeacherCommandServiceImpl;

@ExtendWith(MockitoExtension.class)
class TeacherCommandServiceImplTest {

    @Mock
    private TeacherRepository teacherRepository;

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private TeacherCommandServiceImpl teacherCommandService;

    @Test
    void createSavesTeacherAndReturnsResponse() {
        // Arrange
        when(teacherRepository.existsByEmail("ana@school.test")).thenReturn(false);
        when(teacherRepository.save(any(Teacher.class))).thenReturn(TeacherFixtures.ana());

        // Act
        TeacherResponse response = teacherCommandService.create(TeacherFixtures.anaRequest());

        // Assert
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.fullName()).isEqualTo("Ana Popescu");
        assertThat(response.email()).isEqualTo("ana@school.test");
    }

    @Test
    void createThrowsWhenEmailIsTaken() {
        // Arrange
        when(teacherRepository.existsByEmail("ana@school.test")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.create(TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherAlreadyExistsException.class)
                .hasMessage("Teacher with email 'ana@school.test' already exists");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void updateCopiesFieldsAndSaves() {
        // Arrange
        Teacher existing = TeacherFixtures.ana();
        TeacherRequest request = new TeacherRequest("Ana Maria Popescu", "ana.maria@school.test");
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(teacherRepository.existsByEmailAndIdNot("ana.maria@school.test", 1L)).thenReturn(false);
        when(teacherRepository.save(existing)).thenReturn(existing);

        // Act
        TeacherResponse response = teacherCommandService.update(1L, request);

        // Assert
        assertThat(response.fullName()).isEqualTo("Ana Maria Popescu");
        assertThat(response.email()).isEqualTo("ana.maria@school.test");
        verify(teacherRepository).save(existing);
    }

    @Test
    void updateThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.update(99L, TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 99 not found");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void updateThrowsWhenEmailBelongsToAnotherTeacher() {
        // Arrange
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana()));
        when(teacherRepository.existsByEmailAndIdNot("ana@school.test", 1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.update(1L, TeacherFixtures.anaRequest()))
                .isInstanceOf(TeacherAlreadyExistsException.class)
                .hasMessage("Teacher with email 'ana@school.test' already exists");
        verify(teacherRepository, never()).save(any(Teacher.class));
    }

    @Test
    void deleteRemovesTeacher() {
        // Arrange
        Teacher existing = TeacherFixtures.ana();
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTeacherId(1L)).thenReturn(false);

        // Act
        teacherCommandService.delete(1L);

        // Assert
        verify(teacherRepository).delete(existing);
    }

    @Test
    void deleteThrowsWhenTeacherHasCourses() {
        // Arrange
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana()));
        when(courseRepository.existsByTeacherId(1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.delete(1L))
                .isInstanceOf(TeacherInUseException.class)
                .hasMessage("Teacher with id 1 still has courses");
        verify(teacherRepository, never()).delete(any(Teacher.class));
    }

    @Test
    void deleteThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherCommandService.delete(99L))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 99 not found");
        verify(teacherRepository, never()).delete(any(Teacher.class));
    }
}
