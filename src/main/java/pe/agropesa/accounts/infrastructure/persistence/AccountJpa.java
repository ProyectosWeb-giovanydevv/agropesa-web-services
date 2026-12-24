package pe.agropesa.accounts.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.accounts.domain.AccountRole;

/** JPA entity of table {@code account}. */
@Entity
@Table(name = "account",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_account_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_account_google_subject", columnNames = "google_subject")},
        indexes = @Index(name = "ix_account_company", columnList = "company_id"))
public class AccountJpa {
    @Id
    UUID id;
    /** The platform administrator has no company: it stores {@link AccountRepositoryAdapter#NO_COMPANY}. */
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(nullable = false, length = 120)
    String name;
    @Column(nullable = false, length = 160)
    String email;
    @Column(name = "password_hash", length = 100)
    String passwordHash;
    @Column(name = "google_subject", length = 64)
    String googleSubject;
    @Column(name = "created_at", nullable = false)
    LocalDateTime createdAt;
    @Column(name = "last_login_at")
    LocalDateTime lastLoginAt;
    /** {@code null} in accounts created before this column existed: they are {@code ADMIN}. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    AccountRole role;
    /** {@code null} means active. */
    @Column
    Boolean active;
    /** {@code null} means no. */
    @Column(name = "must_change_password")
    Boolean mustChangePassword;
    /** {@code null} in accounts that never accepted the terms in this system. */
    @Column(name = "terms_accepted_at")
    LocalDateTime termsAcceptedAt;
    @Column(name = "terms_version", length = 20)
    String termsVersion;
    /** Hash of the last PLATFORM_ADMIN_PASSWORD applied. Only the platform administrator has it. */
    @Column(name = "platform_password_hash", length = 100)
    String platformPasswordHash;
    @Version
    Long version;

    /** Required by JPA. */
    protected AccountJpa() {
    }
}
