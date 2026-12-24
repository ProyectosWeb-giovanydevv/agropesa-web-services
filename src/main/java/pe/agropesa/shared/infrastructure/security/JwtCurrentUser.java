package pe.agropesa.shared.infrastructure.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.domain.DomainException;
import pe.agropesa.shared.domain.ForbiddenException;

/** Reads the account and the company (tenant) from the JWT of the current request. */
@Component
class JwtCurrentUser implements CurrentUser {

    /** Name of the JWT claim that holds the company id. */
    static final String COMPANY_CLAIM = "companyId";

    @Override
    public UUID accountId() {
        return UUID.fromString(token().getToken().getSubject());
    }

    @Override
    public UUID companyId() {
        String company = token().getToken().getClaimAsString(COMPANY_CLAIM);
        if (company == null) {
            throw new ForbiddenException("PLATFORM_ADMIN_ONLY_ADMIN",
                    "El superadministrador solo puede usar el panel de administración");
        }
        return UUID.fromString(company);
    }

    private static JwtAuthenticationToken token() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return jwt;
        }
        throw new UnauthenticatedException();
    }

    /** Thrown when a protected use case runs without an authenticated user. */
    static final class UnauthenticatedException extends DomainException {
        UnauthenticatedException() {
            super("UNAUTHENTICATED", "Inicia sesión para continuar");
        }
    }
}
