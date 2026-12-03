package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.dto.CourseRequest;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseAlreadyExistsException;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.courses.service.CourseCommandServiceImpl;
import ro.mycode.onlineschool.teachers.TeacherFixtures;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@ExtendWith(MockitoExtension.class)
class CourseCommandServiceImplTest {

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private TeacherRepository teacherRepository;

    @InjectMocks
    private CourseCommandServiceImpl courseCommandService;

    @Test
    void createSavesCourseAndReturnsResponse() {
        // Arrange
        when(courseRepository.existsByTitle("Java Basics")).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana()));
        when(courseRepository.save(any(Course.class))).thenReturn(CourseFixtures.javaBasicsCourse());

        // Act
        CourseResponse response = courseCommandService.create(CourseFixtures.javaBasicsRequest());

        // Assert
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.title()).isEqualTo("Java Basics");
        assertThat(response.availableSeats()).isEqualTo(20);
        assertThat(response.teacher().fullName()).isEqualTo("Ana Popescu");
    }

    @Test
    void createThrowsWhenTeacherIsMissing() {
        // Arrange
        when(courseRepository.existsByTitle("Java Basics")).thenReturn(false);
        when(teacherRepository.findById(1L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.create(CourseFixtures.javaBasicsRequest()))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 1 not found");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void createThrowsWhenTitleIsTaken() {
        // Arrange
        when(courseRepository.existsByTitle("Java Basics")).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.create(CourseFixtures.javaBasicsRequest()))
                .isInstanceOf(CourseAlreadyExistsException.class)
                .hasMessage("Course with title 'Java Basics' already exists");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateCopiesFieldsAndSaves() {
        // Arrange
        Course existing = CourseFixtures.javaBasicsCourse();
        CourseRequest request = new CourseRequest("Java Advanced", "Deep dive", new BigDecimal("250.00"), 15, 2L);
        when(courseRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(courseRepository.existsByTitleAndIdNot("Java Advanced", 1L)).thenReturn(false);
        when(teacherRepository.findById(2L)).thenReturn(Optional.of(TeacherFixtures.bogdan()));
        when(courseRepository.save(existing)).thenReturn(existing);

        // Act
        CourseResponse response = courseCommandService.update(1L, request);

        // Assert
        assertThat(response.title()).isEqualTo("Java Advanced");
        assertThat(response.description()).isEqualTo("Deep dive");
        assertThat(response.price()).isEqualByComparingTo("250.00");
        assertThat(response.capacity()).isEqualTo(15);
        assertThat(response.teacher().id()).isEqualTo(2L);
        verify(courseRepository).save(existing);
    }

    @Test
    void updateThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(99L, CourseFixtures.javaBasicsRequest()))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 not found");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void updateThrowsWhenTitleBelongsToAnotherCourse() {
        // Arrange
        when(courseRepository.findById(1L)).thenReturn(Optional.of(CourseFixtures.javaBasicsCourse()));
        when(courseRepository.existsByTitleAndIdNot("Java Basics", 1L)).thenReturn(true);

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.update(1L, CourseFixtures.javaBasicsRequest()))
                .isInstanceOf(CourseAlreadyExistsException.class)
                .hasMessage("Course with title 'Java Basics' already exists");
        verify(courseRepository, never()).save(any(Course.class));
    }

    @Test
    void deleteRemovesCourse() {
        // Arrange
        Course existing = CourseFixtures.javaBasicsCourse();
        when(courseRepository.findById(1L)).thenReturn(Optional.of(existing));

        // Act
        courseCommandService.delete(1L);

        // Assert
        verify(courseRepository).delete(existing);
    }

    @Test
    void deleteThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseCommandService.delete(99L))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 not found");
        verify(courseRepository, never()).delete(any(Course.class));
    }
}
