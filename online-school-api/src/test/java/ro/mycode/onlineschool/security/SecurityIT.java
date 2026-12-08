package ro.mycode.onlineschool.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ro.mycode.onlineschool.TestcontainersConfiguration;
import ro.mycode.onlineschool.courses.repository.CourseRepository;
import ro.mycode.onlineschool.support.AuthSupport;
import ro.mycode.onlineschool.support.KeycloakTestContainer;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.teachers.repository.TeacherRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private TeacherRepository teacherRepository;

    private final AuthSupport auth = new AuthSupport();

    private Teacher prof;

    @BeforeEach
    void cleanDatabase() {
        courseRepository.deleteAll();
        teacherRepository.deleteAll();
        prof = teacherRepository.save(Teacher.builder().fullName("Prof Unu").email(AuthSupport.TEACHER_EMAIL).build());
    }

    private String courseJson() {
        return """
                {"title": "Spring F3", "description": "d", "price": 100, "capacity": 5, "teacherId": %d}
                """.formatted(prof.getId());
    }

    private String forgedToken(String issuer) throws Exception {
        RSAKey strangerKey = new RSAKeyGenerator(2048).keyID("stranger").generate();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("sub-forged")
                .claim("email", "forged@example.com")
                .claim("name", "Forged")
                .claim("realm_access", Map.of("roles", List.of("ADMIN")))
                .expirationTime(new Date(System.currentTimeMillis() + 300_000))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("stranger").build(), claims);
        jwt.sign(new RSASSASigner(strangerKey));
        return jwt.serialize();
    }

    @Test
    void meReturnsStudentFromRealToken() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me").header("Authorization", AuthSupport.bearer(auth.studentToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(Matchers.matchesPattern("[0-9a-f-]{36}")))
                .andExpect(jsonPath("$.email").value(AuthSupport.STUDENT_EMAIL))
                .andExpect(jsonPath("$.fullName").value("Student Unu"))
                .andExpect(jsonPath("$.roles").value(Matchers.contains("STUDENT")))
                .andExpect(jsonPath("$.authorities").value(
                        Matchers.containsInAnyOrder("ENROLLMENT_CREATE", "ENROLLMENT_READ_OWN")));
    }

    @Test
    void meReturnsTeacherWithOnlyTeacherPermissions() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me").header("Authorization", AuthSupport.bearer(auth.teacherToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").value(Matchers.contains("TEACHER")))
                .andExpect(jsonPath("$.authorities").value(Matchers.containsInAnyOrder(
                        "COURSE_WRITE_OWN", "ENROLLMENT_READ_TEACHING", "ENROLLMENT_COMPLETE_TEACHING")));
    }

    @Test
    void meReturnsAdminWithOnlyAdminPermissions() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me").header("Authorization", AuthSupport.bearer(auth.adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").value(Matchers.contains("ADMIN")))
                .andExpect(jsonPath("$.authorities").value(
                        Matchers.containsInAnyOrder("COURSE_WRITE", "TEACHER_WRITE", "ENROLLMENT_READ_ALL")));
    }

    @Test
    void meReturns401ProblemDetailWithoutToken() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Authentication is required to access this resource"));
    }

    @Test
    void meReturns401ForTokenSignedWithAnotherKey() throws Exception {
        // Arrange
        String token = forgedToken(KeycloakTestContainer.issuerUri());

        // Act + Assert
        mockMvc.perform(get("/api/users/me").header("Authorization", AuthSupport.bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void publicReadsWorkWithoutTokenButRejectInvalidToken() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/api/courses")).andExpect(status().isOk());
        mockMvc.perform(get("/api/teachers")).andExpect(status().isOk());
        mockMvc.perform(get("/api/courses").header("Authorization", "Bearer abc"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createCourseReturns401WithoutToken() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createCourseReturns403ProblemDetailForStudentAndTeacher() throws Exception {
        // Act + Assert
        for (String token : List.of(auth.studentToken(), auth.teacherToken())) {
            mockMvc.perform(post("/api/courses").header("Authorization", AuthSupport.bearer(token))
                            .contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.detail").value("You do not have permission to access this resource"));
        }
    }

    @Test
    void createCourseReturns201ForAdmin() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/courses").header("Authorization", AuthSupport.bearer(auth.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                .andExpect(status().isCreated());
    }

    @Test
    void courseUpdateAndDeleteAreForbiddenForTeacher() throws Exception {
        // Arrange
        String teacher = AuthSupport.bearer(auth.teacherToken());

        // Act + Assert
        mockMvc.perform(put("/api/courses/1").header("Authorization", teacher)
                        .contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/courses/1").header("Authorization", teacher))
                .andExpect(status().isForbidden());
    }

    @Test
    void teacherWritesAreForbiddenForNonAdminsAndAllowedForAdmin() throws Exception {
        // Arrange
        String json = """
                {"fullName": "Prof Doi", "email": "prof2@school.test"}
                """;

        // Act + Assert
        mockMvc.perform(post("/api/teachers").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/teachers").header("Authorization", AuthSupport.bearer(auth.teacherToken()))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/teachers/" + prof.getId())
                        .header("Authorization", AuthSupport.bearer(auth.studentToken())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/teachers").header("Authorization", AuthSupport.bearer(auth.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void swaggerAndHealthArePublic() throws Exception {
        // Act + Assert
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void registerRouteDoesNotExist() throws Exception {
        // Act + Assert
        mockMvc.perform(post("/api/auth/register").header("Authorization", AuthSupport.bearer(auth.adminToken()))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }
}
