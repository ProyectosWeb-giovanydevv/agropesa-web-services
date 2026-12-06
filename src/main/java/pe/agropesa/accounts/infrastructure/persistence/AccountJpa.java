package pe.agropesa.accounts.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;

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
    @Version
    Long version;

    /** Required by JPA. */
    protected AccountJpa() {
    }
}
