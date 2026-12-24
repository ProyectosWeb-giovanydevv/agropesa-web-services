package pe.agropesa.accounts.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.accounts.domain.CompanyStatus;

/** JPA entity of table {@code company}. */
@Entity
@Table(name = "company", uniqueConstraints = @UniqueConstraint(name = "uk_company_ruc", columnNames = "ruc"))
public class CompanyJpa {
    @Id
    UUID id;
    @Column(nullable = false, length = 150)
    String name;
    @Column(length = 11)
    String ruc;
    @Column(length = 30)
    String phone;
    @Column(length = 200)
    String address;
    @Column(name = "profile_complete", nullable = false)
    boolean profileComplete;
    @Column(name = "created_at", nullable = false)
    LocalDateTime createdAt;
    /** {@code null} in companies created before this column existed: they are active. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    CompanyStatus status;
    @Column(name = "status_reason", length = 300)
    String statusReason;
    @Column(name = "status_changed_at")
    LocalDateTime statusChangedAt;
    @Column(name = "approved_at")
    LocalDateTime approvedAt;
    @Version
    Long version;

    /** Required by JPA. */
    protected CompanyJpa() {
    }
}
