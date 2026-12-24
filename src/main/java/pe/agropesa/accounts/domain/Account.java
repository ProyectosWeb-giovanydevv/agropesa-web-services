package pe.agropesa.accounts.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: credentials of a user. An account has a password, a linked Google identity or both.
 */
public class Account {

    private final UUID id;
    private final UUID companyId;
    private final String name;
    private final Email email;
    private String passwordHash;
    private String googleSubject;
    private final LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
    private final AccountRole role;
    private boolean active;
    private boolean mustChangePassword;
    private LocalDateTime termsAcceptedAt;
    private String termsVersion;
    private String platformPasswordHash;

    private Account(UUID id, UUID companyId, String name, Email email, String passwordHash, String googleSubject,
                    LocalDateTime createdAt, LocalDateTime lastLoginAt, AccountRole role, boolean active,
                    boolean mustChangePassword, LocalDateTime termsAcceptedAt, String termsVersion,
                    String platformPasswordHash) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.text(name, "nombre", 120);
        this.email = Guard.notNull(email, "email");
        this.passwordHash = passwordHash;
        this.googleSubject = googleSubject;
        this.createdAt = createdAt;
        this.lastLoginAt = lastLoginAt;
        this.role = Guard.notNull(role, "rol");
        this.companyId = role == AccountRole.PLATFORM_ADMIN ? null : Guard.notNull(companyId, "companyId");
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.termsAcceptedAt = termsAcceptedAt;
        this.termsVersion = termsVersion;
        this.platformPasswordHash = platformPasswordHash;
        Guard.check(passwordHash != null || googleSubject != null, "ACCOUNT_WITHOUT_CREDENTIAL",
                "La cuenta necesita contraseña o Google");
    }

    /**
     * Factory for sign-up with email and password.
     *
     * @param companyId    company the account belongs to
     * @param name         full name of the administrator
     * @param email        login email
     * @param passwordHash hash produced by a {@link PasswordHasher}
     * @param now          current time
     * @return a new account
     */
    public static Account withPassword(UUID companyId, String name, Email email, String passwordHash, LocalDateTime now) {
        return new Account(UUID.randomUUID(), companyId, name, email, Guard.notNull(passwordHash, "contraseña"),
                null, now, null, AccountRole.ADMIN, true, false, null, null, null);
    }

    /**
     * Factory for a user created by the platform administrator: the password is temporary.
     *
     * @param companyId    company the account belongs to
     * @param name         full name
     * @param email        login email
     * @param passwordHash hash of the temporary password
     * @param now          current time
     * @return a new account that must change its password
     */
    public static Account withTemporaryPassword(UUID companyId, String name, Email email, String passwordHash,
                                                LocalDateTime now) {
        return new Account(UUID.randomUUID(), companyId, name, email, Guard.notNull(passwordHash, "contraseña"),
                null, now, null, AccountRole.ADMIN, true, true, null, null, null);
    }

    /**
     * Factory for the first Google sign-in.
     *
     * @param companyId     company the account belongs to
     * @param name          name shared by Google
     * @param email         verified Google email
     * @param googleSubject Google subject ("sub" claim)
     * @param now           current time
     * @return a new account
     */
    public static Account withGoogle(UUID companyId, String name, Email email, String googleSubject, LocalDateTime now) {
        return new Account(UUID.randomUUID(), companyId, name, email, null, Guard.notNull(googleSubject, "googleSubject"),
                now, null, AccountRole.ADMIN, true, false, null, null, null);
    }

    /**
     * Factory for the owner of the platform, who belongs to no company.
     *
     * @param name         display name
     * @param email        login email
     * @param passwordHash hash of the configured password
     * @param now          current time
     * @return a new platform administrator
     */
    public static Account platformAdmin(String name, Email email, String passwordHash, LocalDateTime now) {
        return new Account(UUID.randomUUID(), null, name, email, Guard.notNull(passwordHash, "contraseña"),
                null, now, null, AccountRole.PLATFORM_ADMIN, true, false, null, null, passwordHash);
    }

    /**
     * Rebuilds an account read from storage.
     *
     * @return the account
     */
    public static Account restore(UUID id, UUID companyId, String name, Email email, String passwordHash,
                                  String googleSubject, LocalDateTime createdAt, LocalDateTime lastLoginAt,
                                  AccountRole role, boolean active, boolean mustChangePassword,
                                  LocalDateTime termsAcceptedAt, String termsVersion,
                                  String platformPasswordHash) {
        return new Account(id, companyId, name, email, passwordHash, googleSubject, createdAt, lastLoginAt, role,
                active, mustChangePassword, termsAcceptedAt, termsVersion, platformPasswordHash);
    }

    /**
     * Links Google to an account created with email (same verified email).
     *
     * @param subject Google subject
     * @throws ConflictException with code {@code GOOGLE_ALREADY_LINKED} when another Google account is linked
     */
    public void linkGoogle(String subject) {
        if (googleSubject != null && !googleSubject.equals(subject)) {
            throw new ConflictException("GOOGLE_ALREADY_LINKED", "Esta cuenta ya está vinculada a otra cuenta de Google");
        }
        this.googleSubject = Guard.notNull(subject, "googleSubject");
    }

    /** @return {@code true} when the account can sign in with a password */
    public boolean hasPassword() {
        return passwordHash != null;
    }

    /**
     * Records that the user accepted the terms and the privacy policy.
     *
     * @param version accepted version
     * @param now     current time
     */
    public void acceptTerms(String version, LocalDateTime now) {
        this.termsVersion = Guard.text(version, "versión de los términos", 20);
        this.termsAcceptedAt = now;
    }

    /** @param hash hash of the password chosen by the user; it is no longer temporary */
    public void changePassword(String hash) {
        this.passwordHash = Guard.notNull(hash, "contraseña");
        this.mustChangePassword = false;
    }

    /** @param hash hash of a temporary password that the user must change after signing in */
    public void assignTemporaryPassword(String hash) {
        this.passwordHash = Guard.notNull(hash, "contraseña");
        this.mustChangePassword = true;
    }

    /**
     * Applies the password set in the server configuration. Its hash is also kept apart, so a later start can tell
     * whether the configuration changed even if the administrator has chosen another password meanwhile.
     *
     * @param hash hash of the configured password
     */
    public void applyPlatformPassword(String hash) {
        changePassword(hash);
        this.platformPasswordHash = hash;
    }

    /** Blocks the account without deleting it. */
    public void deactivate() {
        this.active = false;
    }

    /** Lets the account sign in again. */
    public void activate() {
        this.active = true;
    }

    /** @param now time of the successful sign-in */
    public void recordLogin(LocalDateTime now) {
        this.lastLoginAt = now;
    }

    /** @return account id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id, or {@code null} for the platform administrator */
    public UUID companyId() {
        return companyId;
    }

    /** @return full name */
    public String name() {
        return name;
    }

    /** @return login email */
    public Email email() {
        return email;
    }

    /** @return password hash, or {@code null} for Google-only accounts */
    public String passwordHash() {
        return passwordHash;
    }

    /** @return Google subject, or {@code null} when Google is not linked */
    public String googleSubject() {
        return googleSubject;
    }

    /** @return creation time */
    public LocalDateTime createdAt() {
        return createdAt;
    }

    /** @return time of the last successful sign-in */
    public LocalDateTime lastLoginAt() {
        return lastLoginAt;
    }

    /** @return role of the account */
    public AccountRole role() {
        return role;
    }

    /** @return {@code false} when the account was deactivated */
    public boolean active() {
        return active;
    }

    /** @return {@code true} while the password is a temporary one */
    public boolean mustChangePassword() {
        return mustChangePassword;
    }

    /** @return when the terms were accepted, or {@code null} for accounts older than this record */
    public LocalDateTime termsAcceptedAt() {
        return termsAcceptedAt;
    }

    /** @return accepted version of the terms, or {@code null} */
    public String termsVersion() {
        return termsVersion;
    }

    /** @return {@code true} for the owner of the platform */
    public boolean isPlatformAdmin() {
        return role == AccountRole.PLATFORM_ADMIN;
    }

    /** @return hash of the last configured password that was applied, or {@code null} */
    public String platformPasswordHash() {
        return platformPasswordHash;
    }
}
