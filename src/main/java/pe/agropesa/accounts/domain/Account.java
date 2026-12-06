package pe.agropesa.accounts.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: credentials of the administrator. An account has a password, a linked Google identity or both.
 */
public class Account {

    private final UUID id;
    private final UUID companyId;
    private final String name;
    private final Email email;
    private final String passwordHash;
    private String googleSubject;
    private final LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;

    private Account(UUID id, UUID companyId, String name, Email email, String passwordHash, String googleSubject,
                    LocalDateTime createdAt, LocalDateTime lastLoginAt) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        this.name = Guard.text(name, "nombre", 120);
        this.email = Guard.notNull(email, "email");
        this.passwordHash = passwordHash;
        this.googleSubject = googleSubject;
        this.createdAt = createdAt;
        this.lastLoginAt = lastLoginAt;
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
                null, now, now);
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
                now, now);
    }

    /**
     * Rebuilds an account read from storage.
     *
     * @return the account
     */
    public static Account restore(UUID id, UUID companyId, String name, Email email, String passwordHash,
                                  String googleSubject, LocalDateTime createdAt, LocalDateTime lastLoginAt) {
        return new Account(id, companyId, name, email, passwordHash, googleSubject, createdAt, lastLoginAt);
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

    /** @param now time of the successful sign-in */
    public void recordLogin(LocalDateTime now) {
        this.lastLoginAt = now;
    }

    /** @return account id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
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
}
