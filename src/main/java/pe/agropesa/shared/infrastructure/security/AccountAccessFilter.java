package pe.agropesa.shared.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pe.agropesa.shared.application.AccountAccess;
import pe.agropesa.shared.application.AccountAccess.Grant;
import pe.agropesa.shared.domain.ForbiddenException;

/**
 * Runs after the token is validated and checks in the database that its account may still work. It also replaces the
 * authorities with the stored role, so a token never keeps a permission the account has lost.
 *
 * <p>Not a Spring bean on purpose: Spring Boot would also register it outside the security chain.</p>
 */
class AccountAccessFilter extends OncePerRequestFilter {

    /** The only endpoints available with a temporary password. */
    private static final RequestMatcher PASSWORD_CHANGE = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/v1/auth/me"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.PATCH, "/api/v1/auth/me/password"));

    /** The only endpoints for the platform administrator: the rest belong to a company. */
    private static final RequestMatcher PLATFORM_ENDPOINTS = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher(SecurityConfig.ADMIN_ENDPOINTS),
            PathPatternRequestMatcher.withDefaults().matcher("/api/v1/auth/**"));

    private final AccountAccess access;
    private final SecurityErrorHandler errorHandler;
    private final RequestMatcher publicEndpoints;

    AccountAccessFilter(AccountAccess access, SecurityErrorHandler errorHandler, RequestMatcher publicEndpoints) {
        this.access = access;
        this.errorHandler = errorHandler;
        this.publicEndpoints = publicEndpoints;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicEndpoints.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            Optional<Grant> grant;
            try {
                grant = access.verify(UUID.fromString(token.getToken().getSubject()));
                grant.ifPresent(found -> checkEndpoint(found, request));
            } catch (ForbiddenException e) {
                errorHandler.forbidden(request, response, e);
                return;
            }
            if (grant.isEmpty()) {
                SecurityContextHolder.clearContext();
                errorHandler.commence(request, response, new InsufficientAuthenticationException("Unknown account"));
                return;
            }
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(new JwtAuthenticationToken(token.getToken(),
                    List.of(new SimpleGrantedAuthority("ROLE_" + grant.get().role()))));
            SecurityContextHolder.setContext(context);
        }
        chain.doFilter(request, response);
    }

    private static void checkEndpoint(Grant grant, HttpServletRequest request) {
        if (grant.mustChangePassword() && !PASSWORD_CHANGE.matches(request)) {
            throw new ForbiddenException("PASSWORD_CHANGE_REQUIRED",
                    "Debes cambiar tu contraseña temporal para continuar");
        }
        if (Grant.PLATFORM_ADMIN.equals(grant.role()) && !PLATFORM_ENDPOINTS.matches(request)) {
            throw new ForbiddenException("PLATFORM_ADMIN_ONLY_ADMIN",
                    "El superadministrador solo puede usar el panel de administración");
        }
    }
}
