package pe.agropesa.shared.domain;

/** Thrown when the resource already exists or clashes with the current state. Mapped to HTTP 409. */
public class ConflictException extends DomainException {

    /**
     * @param code    stable error code
     * @param message message for the end user
     */
    public ConflictException(String code, String message) {
        super(code, message);
    }
}
