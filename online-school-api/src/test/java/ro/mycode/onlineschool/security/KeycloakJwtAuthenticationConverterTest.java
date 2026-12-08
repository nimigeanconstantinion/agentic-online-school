package ro.mycode.onlineschool.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import ro.mycode.onlineschool.support.JwtFixtures;

class KeycloakJwtAuthenticationConverterTest {

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    private List<String> authoritiesOf(List<String> roles) {
        Jwt jwt = JwtFixtures.jwt("sub-1", "x@school.test", "X", roles);
        return converter.convert(jwt).getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
    }

    @Test
    void studentRoleGrantsOnlyEnrollmentPermissions() {
        // Act + Assert
        assertThat(authoritiesOf(List.of("STUDENT", "offline_access")))
                .containsExactlyInAnyOrder("ENROLLMENT_CREATE", "ENROLLMENT_READ_OWN");
    }

    @Test
    void teacherRoleGrantsOnlyTeachingPermissions() {
        // Act + Assert
        assertThat(authoritiesOf(List.of("TEACHER")))
                .containsExactlyInAnyOrder("COURSE_WRITE_OWN", "ENROLLMENT_READ_TEACHING", "ENROLLMENT_COMPLETE_TEACHING");
    }

    @Test
    void adminRoleDoesNotInheritStudentOrTeacherPermissions() {
        // Act + Assert
        assertThat(authoritiesOf(List.of("ADMIN")))
                .containsExactlyInAnyOrder("COURSE_WRITE", "TEACHER_WRITE", "ENROLLMENT_READ_ALL");
    }

    @Test
    void subjectBecomesTheAuthenticationName() {
        // Arrange
        Jwt jwt = JwtFixtures.jwt("sub-42", "x@school.test", "X", List.of("STUDENT"));

        // Act
        JwtAuthenticationToken authentication = (JwtAuthenticationToken) converter.convert(jwt);

        // Assert
        assertThat(authentication.getName()).isEqualTo("sub-42");
    }

    @Test
    void tokenWithoutRealmAccessGrantsNothing() {
        // Arrange
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("sub-3").build();

        // Act + Assert
        assertThat(converter.convert(jwt).getAuthorities()).isEmpty();
    }

    @Test
    void unknownRolesAreIgnored() {
        // Act + Assert
        assertThat(authoritiesOf(List.of("uma_authorization", "SOMETHING"))).isEmpty();
    }
}
