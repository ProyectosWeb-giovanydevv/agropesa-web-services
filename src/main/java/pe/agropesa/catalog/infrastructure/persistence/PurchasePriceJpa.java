package pe.agropesa.catalog.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** JPA entity of table {@code purchase_price}. */
@Entity
@Table(name = "purchase_price",
        indexes = @Index(name = "ix_purchase_price_grade", columnList = "company_id, grade_id, effective_from"))
public class PurchasePriceJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(name = "grade_id", nullable = false)
    UUID gradeId;
    @Column(name = "price_per_kg", nullable = false, precision = 12, scale = 4)
    BigDecimal pricePerKg;
    @Column(name = "effective_from", nullable = false)
    LocalDate effectiveFrom;
    @Column(length = 200)
    String note;
    @Column(name = "recorded_at", nullable = false)
    LocalDateTime recordedAt;

    /** Required by JPA. */
    protected PurchasePriceJpa() {
    }
}
