package ro.mycode.onlineschool.support;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.security.oauth2.jwt.Jwt;

public final class JwtFixtures {

    private JwtFixtures() {
    }

    public static Jwt jwt(String subject, String email, String name, List<String> roles) {
        Jwt.Builder builder = Jwt.withTokenValue("token-" + subject)
                .header("alg", "RS256")
                .subject(subject)
                .claim("email", email)
                .claim("realm_access", Map.of("roles", roles))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300));
        if (name != null) {
            builder.claim("name", name);
        }
        return builder.build();
    }
}
