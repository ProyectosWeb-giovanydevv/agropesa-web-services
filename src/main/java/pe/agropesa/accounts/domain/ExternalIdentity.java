package pe.agropesa.accounts.domain;

/**
 * Our own model of an identity verified by an external provider (Google), already translated by the ACL.
 *
 * @param subject       stable id of the user at the provider
 * @param email         email of the user
 * @param name          display name, may be {@code null}
 * @param emailVerified whether the provider verified the email
 */
public record ExternalIdentity(String subject, Email email, String name, boolean emailVerified) {
}
