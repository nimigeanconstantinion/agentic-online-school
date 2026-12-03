package ro.mycode.onlineschool.courses;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import ro.mycode.onlineschool.courses.dto.CourseResponse;
import ro.mycode.onlineschool.courses.dto.CourseSearchRequest;
import ro.mycode.onlineschool.courses.exceptions.CourseNotFoundException;
import ro.mycode.onlineschool.courses.model.Course;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.courses.service.CourseQueryServiceImpl;
import ro.mycode.onlineschool.system.PageResponse;

@ExtendWith(MockitoExtension.class)
class CourseQueryServiceImplTest {

    @Mock
    private CourseRepository courseRepository;

    @InjectMocks
    private CourseQueryServiceImpl courseQueryService;

    @Test
    @SuppressWarnings("unchecked")
    void searchMapsPageAndBuildsPageableFromRequest() {
        // Arrange
        Page<Course> page = new PageImpl<>(List.of(CourseFixtures.javaBasicsCourse(), CourseFixtures.springCourse()),
                PageRequest.of(1, 2), 5);
        when(courseRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        // Act
        PageResponse<CourseResponse> result = courseQueryService.search(
                new CourseSearchRequest(null, null, 1, 2, "price", "desc"));

        // Assert
        assertThat(result.content()).extracting(CourseResponse::title).containsExactly("Java Basics", "Spring Boot");
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(5);
        assertThat(result.totalPages()).isEqualTo(3);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(courseRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(2);
        assertThat(pageable.getValue().getSort().getOrderFor("price").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getValue().getSort().getOrderFor("id").getDirection()).isEqualTo(Sort.Direction.ASC);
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
        assertThat(response.teacher().email()).isEqualTo("ana@school.test");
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
