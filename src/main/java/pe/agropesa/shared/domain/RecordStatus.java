package pe.agropesa.shared.domain;

/** Business records are never deleted: they are cancelled to keep traceability. */
public enum RecordStatus {
    /** The record is valid and counts in totals. */
    REGISTERED,
    /** The record was cancelled and is ignored in totals. */
    CANCELLED
}
