package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.courses.service.CourseQueryServiceImpl;

@ExtendWith(MockitoExtension.class)
class CourseQueryServiceImplTest {

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private CourseQueryServiceImpl courseQueryService;

    @Test
    void findAllReturnsCoursesInRepositoryOrder() {
        // Arrange
        when(courseRepository.findAllByOrderByTitleAsc())
                .thenReturn(List.of(CourseFixtures.javaBasicsCourse(), CourseFixtures.springCourse()));

        // Act
        List<CourseResponse> responses = courseQueryService.findAll();

        // Assert
        assertThat(responses).extracting(CourseResponse::title).containsExactly("Java Basics", "Spring Boot");
    }

    @Test
    void findByIdReturnsCourseWithAvailableSeatsEqualToCapacity() {
        // Arrange
        when(courseRepository.findById(1L)).thenReturn(Optional.of(CourseFixtures.javaBasicsCourse()));

        // Act
        CourseResponse response = courseQueryService.findById(1L);

        // Assert
        assertThat(response.title()).isEqualTo("Java Basics");
        assertThat(response.capacity()).isEqualTo(20);
        assertThat(response.availableSeats()).isEqualTo(20);
    }

    @Test
    void findByIdThrowsWhenCourseIsMissing() {
        // Arrange
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> courseQueryService.findById(99L))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Course with id 99 not found");
    }
}
