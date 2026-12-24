package pe.agropesa.accounts.domain;

/** Whether a client company may use the system. The platform administrator moves it from one status to another. */
public enum CompanyStatus {
    /** Just signed up: waits for the approval of the platform administrator. */
    PENDING,
    /** Approved: its users can work. */
    ACTIVE,
    /** Temporarily blocked, for example for lack of payment. Its data is kept. */
    SUSPENDED,
    /** The sign-up request was turned down. It can still be approved later. */
    REJECTED
}
