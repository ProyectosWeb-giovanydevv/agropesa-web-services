package pe.agropesa.shared.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import pe.agropesa.shared.domain.ForbiddenException;
import tools.jackson.databind.json.JsonMapper;

/** Answers 401 and 403 with the same RFC 9457 ProblemDetail format used by the rest of the API. */
@Component
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper json;

    /** @param json mapper that escapes the texts */
    public SecurityErrorHandler(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        write(response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Inicia sesión para continuar",
                request.getRequestURI());
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        write(response, HttpStatus.FORBIDDEN, "ACCESS_DENIED", "No tienes permiso para esta acción",
                request.getRequestURI());
    }

    /**
     * Answers 403 with the code and message of a domain rule.
     *
     * @param request  current request
     * @param response current response
     * @param ex       rule that blocked the request
     * @throws IOException when the response cannot be written
     */
    void forbidden(HttpServletRequest request, HttpServletResponse response, ForbiddenException ex)
            throws IOException {
        write(response, HttpStatus.FORBIDDEN, ex.code(), ex.getMessage(), request.getRequestURI());
    }

    private void write(HttpServletResponse response, HttpStatus status, String code, String detail, String path)
            throws IOException {
        Map<String, Object> problem = new LinkedHashMap<>();
        problem.put("type", "about:blank");
        problem.put("title", status.getReasonPhrase());
        problem.put("status", status.value());
        problem.put("detail", detail);
        problem.put("instance", path);
        problem.put("code", code);
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json.writeValueAsString(problem));
    }
}
