package pe.agropesa.shared.domain;

/**
 * Base class of every domain exception.
 *
 * <p>Each exception carries a stable, machine-readable {@code code} (for example {@code INSUFFICIENT_STOCK})
 * that clients use to react, and a human-readable message in Spanish that can be shown to the end user.</p>
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    /**
     * @param code    stable error code in UPPER_SNAKE_CASE
     * @param message message for the end user
     */
    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    /** @return the stable error code */
    public String code() {
        return code;
    }
}
