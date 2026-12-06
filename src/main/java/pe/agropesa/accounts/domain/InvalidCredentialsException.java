package pe.agropesa.accounts.domain;

import pe.agropesa.shared.domain.DomainException;

/** Mapped to HTTP 401. The default message is generic so it does not reveal whether an email exists. */
public class InvalidCredentialsException extends DomainException {

    /** Creates the exception with the generic message. */
    public InvalidCredentialsException() {
        super("INVALID_CREDENTIALS", "Correo o contraseña incorrectos");
    }

    /** @param message specific message for the end user */
    public InvalidCredentialsException(String message) {
        super("INVALID_CREDENTIALS", message);
    }
}
