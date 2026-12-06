package pe.agropesa.accounts.domain;

import pe.agropesa.shared.domain.DomainException;

/** Mapped to HTTP 503: an external integration is not configured or does not answer. */
public class ServiceUnavailableException extends DomainException {

    /**
     * @param code    stable error code
     * @param message message for the end user
     */
    public ServiceUnavailableException(String code, String message) {
        super(code, message);
    }
}
