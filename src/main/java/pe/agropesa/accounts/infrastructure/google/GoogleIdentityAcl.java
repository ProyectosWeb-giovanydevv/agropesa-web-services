package pe.agropesa.accounts.infrastructure.google;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.ExternalIdentity;
import pe.agropesa.accounts.domain.ExternalIdentityVerifier;
import pe.agropesa.accounts.domain.InvalidCredentialsException;
import pe.agropesa.shared.infrastructure.security.SecurityProperties;

/**
 * Anti-corruption layer for Google Identity. Verifies the ID token signature with Google's public keys, the issuer,
 * the audience (our client id) and the expiration, then translates Google's claims into {@link ExternalIdentity}.
 * If Google changes its format, only this class changes.
 */
@Component
class GoogleIdentityAcl implements ExternalIdentityVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleIdentityAcl.class);
    /** Google's public signing keys. */
    static final String JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    /** Accepted issuers of Google ID tokens. */
    static final List<String> ISSUERS = List.of("https://accounts.google.com", "accounts.google.com");

    private final String clientId;
    private volatile JwtDecoder decoder;

    GoogleIdentityAcl(SecurityProperties properties) {
        this.clientId = properties.googleClientId();
    }

    @Override
    public boolean isConfigured() {
        return clientId != null && !clientId.isBlank();
    }

    @Override
    public ExternalIdentity verify(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidCredentialsException("Falta el token de Google");
        }
        Jwt jwt;
        try {
            jwt = decoder().decode(token);
        } catch (JwtException e) {
            log.info("Google token rejected: {}", e.getMessage());
            throw new InvalidCredentialsException("El inicio de sesión con Google no es válido o expiró");
        }
        return translate(jwt);
    }

    /**
     * Translates Google's claims into our model.
     *
     * @param jwt verified Google ID token
     * @return the identity
     */
    static ExternalIdentity translate(Jwt jwt) {
        Object verified = jwt.getClaims().get("email_verified");
        boolean emailVerified = Boolean.TRUE.equals(verified) || "true".equals(String.valueOf(verified));
        String email = jwt.getClaimAsString("email");
        if (email == null) {
            throw new InvalidCredentialsException("Google no compartió el correo de la cuenta");
        }
        return new ExternalIdentity(jwt.getSubject(), new Email(email), jwt.getClaimAsString("name"), emailVerified);
    }

    private JwtDecoder decoder() {
        if (decoder == null) {
            synchronized (this) {
                if (decoder == null) {
                    NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(JWKS_URI).build();
                    nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                            new JwtTimestampValidator(), validIssuer(), validAudience(clientId)));
                    decoder = nimbus;
                }
            }
        }
        return decoder;
    }

    private static OAuth2TokenValidator<Jwt> validIssuer() {
        return jwt -> jwt.getIssuer() != null && ISSUERS.contains(jwt.getIssuer().toString())
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Issuer is not Google", null));
    }

    /**
     * @param clientId our Google client id
     * @return a validator that requires our client id in the audience
     */
    static OAuth2TokenValidator<Jwt> validAudience(String clientId) {
        return jwt -> jwt.getAudience() != null && jwt.getAudience().contains(clientId)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid audience", null));
    }
}
