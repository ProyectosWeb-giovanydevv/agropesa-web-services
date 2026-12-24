package pe.agropesa.accounts.application;

import java.time.Instant;
import java.util.UUID;
import pe.agropesa.accounts.domain.AccountRole;

/** Port: issues the session token of this API (a JWT in infrastructure). */
public interface TokenIssuer {

    /**
     * @param accountId account that signs in
     * @param companyId company (tenant) of the account, or {@code null} for the platform administrator
     * @param email     email of the account
     * @param role      role of the account
     * @return the signed token and its expiration
     */
    IssuedToken issue(UUID accountId, UUID companyId, String email, AccountRole role);

    /**
     * @param token     signed token
     * @param expiresAt expiration time
     */
    record IssuedToken(String token, Instant expiresAt) {
    }
}
