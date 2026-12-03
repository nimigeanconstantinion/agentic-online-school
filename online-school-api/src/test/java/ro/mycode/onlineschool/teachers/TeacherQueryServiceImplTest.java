package ro.mycode.onlineschool.teachers;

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
import ro.mycode.onlineschool.teachers.dto.TeacherResponse;
import ro.mycode.onlineschool.teachers.exceptions.TeacherNotFoundException;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;
import ro.mycode.onlineschool.teachers.service.TeacherQueryServiceImpl;

@ExtendWith(MockitoExtension.class)
class TeacherQueryServiceImplTest {

    @Mock
    private TeacherRepository teacherRepository;

    @InjectMocks
    private TeacherQueryServiceImpl teacherQueryService;

    @Test
    void findAllReturnsTeachersInRepositoryOrder() {
        // Arrange
        when(teacherRepository.findAllByOrderByFullNameAscIdAsc())
                .thenReturn(List.of(TeacherFixtures.ana(), TeacherFixtures.bogdan()));

        // Act
        List<TeacherResponse> teachers = teacherQueryService.findAll();

        // Assert
        assertThat(teachers).extracting(TeacherResponse::fullName)
                .containsExactly("Ana Popescu", "Bogdan Ionescu");
    }

    @Test
    void findByIdReturnsTeacher() {
        // Arrange
        when(teacherRepository.findById(1L)).thenReturn(Optional.of(TeacherFixtures.ana()));

        // Act
        TeacherResponse teacher = teacherQueryService.findById(1L);

        // Assert
        assertThat(teacher.email()).isEqualTo("ana@school.test");
    }

    @Test
    void findByIdThrowsWhenTeacherIsMissing() {
        // Arrange
        when(teacherRepository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThatThrownBy(() -> teacherQueryService.findById(99L))
                .isInstanceOf(TeacherNotFoundException.class)
                .hasMessage("Teacher with id 99 not found");
    }
}
