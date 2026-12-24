package pe.agropesa.accounts.domain;

/** Role of an account. */
public enum AccountRole {
    /** User of a client company. */
    ADMIN,
    /** Owner of the platform: approves and manages the companies, but belongs to none of them. */
    PLATFORM_ADMIN
}
