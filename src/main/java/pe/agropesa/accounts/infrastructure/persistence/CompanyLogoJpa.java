package pe.agropesa.accounts.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** JPA entity of table {@code company_logo}: one row per company. */
@Entity
@Table(name = "company_logo")
public class CompanyLogoJpa {
    @Id
    @Column(name = "company_id")
    UUID companyId;
    @Column(nullable = false)
    byte[] content;
    @Column(name = "content_type", nullable = false, length = 40)
    String contentType;

    /** Required by JPA. */
    protected CompanyLogoJpa() {
    }

    CompanyLogoJpa(UUID companyId) {
        this.companyId = companyId;
    }
}
