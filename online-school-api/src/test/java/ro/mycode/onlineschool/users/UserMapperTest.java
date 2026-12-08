package ro.mycode.onlineschool.users;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import ro.mycode.onlineschool.security.KeycloakJwtAuthenticationConverter;
import ro.mycode.onlineschool.support.JwtFixtures;
import ro.mycode.onlineschool.users.dto.UserResponse;
import ro.mycode.onlineschool.users.mapper.UserMapper;

class UserMapperTest {

    private JwtAuthenticationToken authenticate(String name, List<String> roles) {
        return (JwtAuthenticationToken) new KeycloakJwtAuthenticationConverter()
                .convert(JwtFixtures.jwt("sub-1", "ana@school.test", name, roles));
    }

    @Test
    void mapsSubjectEmailNameRolesAndPermissions() {
        // Act
        UserResponse response = UserMapper.toResponse(authenticate("Ana Pop", List.of("STUDENT", "offline_access")));

        // Assert
        assertThat(response.id()).isEqualTo("sub-1");
        assertThat(response.email()).isEqualTo("ana@school.test");
        assertThat(response.fullName()).isEqualTo("Ana Pop");
        assertThat(response.roles()).containsExactly("STUDENT");
        assertThat(response.authorities()).containsExactlyInAnyOrder("ENROLLMENT_CREATE", "ENROLLMENT_READ_OWN");
    }

    @Test
    void fullNameFallsBackToEmailWhenNameClaimIsMissing() {
        // Act
        UserResponse response = UserMapper.toResponse(authenticate(null, List.of("TEACHER")));

        // Assert
        assertThat(response.fullName()).isEqualTo("ana@school.test");
    }
}
