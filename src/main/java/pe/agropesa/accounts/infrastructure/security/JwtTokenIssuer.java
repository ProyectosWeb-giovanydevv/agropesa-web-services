package pe.agropesa.accounts.infrastructure.security;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import pe.agropesa.accounts.application.TokenIssuer;
import pe.agropesa.accounts.domain.AccountRole;
import pe.agropesa.shared.infrastructure.security.SecurityProperties;

/** Issues HS256-signed JWTs. The {@code companyId} claim is the tenant of every query. */
@Component
class JwtTokenIssuer implements TokenIssuer {

    private final JwtEncoder encoder;
    private final SecurityProperties properties;
    private final Clock clock;

    JwtTokenIssuer(JwtEncoder encoder, SecurityProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public IssuedToken issue(UUID accountId, UUID companyId, String email, AccountRole role) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.tokenDuration());
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(SecurityProperties.ISSUER)
                .subject(accountId.toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("email", email)
                .claim("role", role.name());
        if (companyId != null) {
            claims.claim("companyId", companyId.toString());
        }
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build()))
                .getTokenValue();
        return new IssuedToken(token, expiresAt);
    }
}
