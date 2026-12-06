package pe.agropesa.shared.domain;

/** Thrown when an operation violates a business rule. Mapped to HTTP 422. */
public class BusinessRuleException extends DomainException {

    /**
     * @param code    stable error code
     * @param message message for the end user
     */
    public BusinessRuleException(String code, String message) {
        super(code, message);
    }
}
