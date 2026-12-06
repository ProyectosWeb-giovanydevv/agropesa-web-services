package pe.agropesa.shared.domain;

/**
 * Thrown when a resource does not exist or does not belong to the current company. Mapped to HTTP 404.
 * The code is built as {@code <RESOURCE>_NOT_FOUND}, for example {@code PURCHASE_NOT_FOUND}.
 */
public class NotFoundException extends DomainException {

    /**
     * @param resource English resource name used in the code, for example {@code "PURCHASE"}
     * @param label    Spanish name with its article used in the message, for example {@code "la compra"}
     * @param id       identifier that was not found
     */
    public NotFoundException(String resource, String label, Object id) {
        super(resource + "_NOT_FOUND", "No se encontró " + label + " " + id);
    }
}
