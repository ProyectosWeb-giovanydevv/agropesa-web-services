package pe.agropesa.shared.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Security settings (prefix {@code app.security}).
 *
 * @param jwtSecret          HS256 secret, at least 32 bytes ({@code JWT_SECRET} in production)
 * @param tokenDuration      lifetime of the session token
 * @param googleClientId     Google OAuth client id; when empty, Google sign-in answers 503
 * @param corsAllowedOrigins frontend origins allowed by CORS
 */
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(String jwtSecret, Duration tokenDuration, String googleClientId,
                                 List<String> corsAllowedOrigins) {

    /** Issuer claim of the tokens emitted by this API. */
    public static final String ISSUER = "agropesa-api";

    /** Validates the secret and applies defaults. */
    public SecurityProperties {
        if (jwtSecret == null || jwtSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.security.jwt-secret must be at least 32 characters long");
        }
        tokenDuration = tokenDuration == null ? Duration.ofHours(12) : tokenDuration;
        corsAllowedOrigins = corsAllowedOrigins == null ? List.of("http://localhost:4200") : corsAllowedOrigins;
    }
}
