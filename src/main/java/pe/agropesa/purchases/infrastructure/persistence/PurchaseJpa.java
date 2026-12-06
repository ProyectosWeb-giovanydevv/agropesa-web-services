package pe.agropesa.purchases.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import pe.agropesa.shared.domain.RecordStatus;

/** JPA entity of table {@code purchase}. Totals are stored to make reports and filters cheap. */
@Entity
@Table(name = "purchase",
        uniqueConstraints = @UniqueConstraint(name = "uk_purchase_number", columnNames = {"company_id", "number"}),
        indexes = {@Index(name = "ix_purchase_date", columnList = "company_id, purchased_at"),
                @Index(name = "ix_purchase_supplier", columnList = "company_id, supplier_id")})
public class PurchaseJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(nullable = false)
    long number;
    @Column(name = "supplier_id", nullable = false)
    UUID supplierId;
    @Column(name = "product_id", nullable = false)
    UUID productId;
    @Column(name = "purchased_at", nullable = false)
    LocalDateTime purchasedAt;
    @Column(name = "total_kilograms", nullable = false, precision = 14, scale = 2)
    BigDecimal totalKilograms;
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    BigDecimal totalAmount;
    @Column(length = 500)
    String notes;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    RecordStatus status;
    @Column(name = "cancelled_at")
    LocalDateTime cancelledAt;
    @Column(name = "cancellation_reason", length = 200)
    String cancellationReason;
    @Version
    Long version;
    @OneToMany(mappedBy = "purchase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position asc")
    List<PurchaseLineJpa> lines = new ArrayList<>();

    /** Required by JPA. */
    protected PurchaseJpa() {
    }
}
