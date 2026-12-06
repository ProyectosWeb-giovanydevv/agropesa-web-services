package pe.agropesa.sales.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** JPA entity of table {@code sale_lot}: a purchase line (or the carry-over of another sale) settled by a factory sale. */
@Entity
@Table(name = "sale_lot", indexes = @Index(name = "ix_sale_lot_purchase_line", columnList = "purchase_line_id"))
public class SaleLotJpa {
    @Id
    UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id")
    SaleJpa sale;
    @Column(name = "purchase_line_id", nullable = false)
    UUID purchaseLineId;
    @Column(name = "purchase_id", nullable = false)
    UUID purchaseId;
    @Column(name = "purchase_number", nullable = false)
    long purchaseNumber;
    @Column(name = "purchase_date", nullable = false)
    LocalDateTime purchaseDate;
    @Column(nullable = false, precision = 14, scale = 2)
    BigDecimal kilograms;
    /** Nullable so that Hibernate can add the column to existing tables; {@code null} means {@code false}. */
    @Column(name = "carry_over")
    Boolean carryOver;

    /** Required by JPA. */
    protected SaleLotJpa() {
    }
}
