package pe.agropesa.shared.domain;

/** Thrown when the user is known but may not do this now. Mapped to HTTP 403. */
public class ForbiddenException extends DomainException {

    /**
     * @param code    stable error code
     * @param message message for the end user
     */
    public ForbiddenException(String code, String message) {
        super(code, message);
    }
}
