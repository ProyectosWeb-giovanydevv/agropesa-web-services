package pe.agropesa.shared.application;

import java.util.Optional;
import java.util.UUID;
import pe.agropesa.shared.domain.ForbiddenException;

/**
 * Port that tells, on every request, whether the account of a valid token may still work. A token lasts hours, so this
 * is what makes a suspension or a deactivation effective at once.
 */
public interface AccountAccess {

    /**
     * @param accountId account of the token
     * @return what the account may do, or empty when it no longer exists
     * @throws ForbiddenException when the account is deactivated or its company is not active
     */
    Optional<Grant> verify(UUID accountId);

    /**
     * @param role role name stored for the account (never the one in the token)
     * @param mustChangePassword whether the password is temporary and only changing it is allowed
     */
    record Grant(String role, boolean mustChangePassword) {

        /** Role that manages the platform and belongs to no company. */
        public static final String PLATFORM_ADMIN = "PLATFORM_ADMIN";
    }
}
