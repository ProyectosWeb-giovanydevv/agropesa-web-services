package pe.agropesa.sales.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.Money;
import pe.agropesa.shared.domain.PricePerKg;
import pe.agropesa.shared.domain.RecordStatus;

/**
 * Aggregate root: a sale to a buyer (first-grade fruit) or to a factory (factory-grade fruit).
 * A factory sale settles purchase lots, and the shrinkage comes from comparing both weights. Fruit that did not fit
 * in the delivery can be kept as a "carry-over" for the next one, so it is not counted as shrinkage.
 */
public class Sale {

    /** Maximum weighings per sale. */
    public static final int MAX_WEIGHINGS = 500;

    private final UUID id;
    private final UUID companyId;
    private final long number;
    private UUID customerId;
    private DestinationType destination;
    private final UUID productId;
    private SoldGrade grade;
    private LocalDateTime soldAt;
    private PricePerKg price;
    private Kilograms kilograms;
    private List<SaleWeighing> weighings;
    private List<SettledLot> lots;
    private Kilograms carriedOverKilograms;
    private BigDecimal carriedOverCost;
    private String notes;
    private RecordStatus status;
    private LocalDateTime cancelledAt;
    private String cancellationReason;

    private Sale(UUID id, UUID companyId, long number, UUID customerId, DestinationType destination, UUID productId,
                 SoldGrade grade, LocalDateTime soldAt, PricePerKg price, Kilograms kilograms,
                 List<SaleWeighing> weighings, List<SettledLot> lots, Carryover carryover, String notes,
                 RecordStatus status, LocalDateTime cancelledAt, String cancellationReason) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        Guard.check(number > 0, "INVALID_NUMBER", "Número de venta inválido");
        this.number = number;
        this.productId = Guard.notNull(productId, "producto");
        this.soldAt = Guard.notNull(soldAt, "fecha y hora");
        this.status = Guard.notNull(status, "estado");
        this.cancelledAt = cancelledAt;
        this.cancellationReason = cancellationReason;
        apply(customerId, destination, grade, price, kilograms, weighings, lots, carryover, notes);
    }

    /**
     * Fruit of the settled lots kept for the next factory delivery.
     *
     * @param kilograms kilograms kept (0 = none)
     * @param cost      purchase cost of those kilograms (proportional to the lots)
     */
    public record Carryover(Kilograms kilograms, BigDecimal cost) {

        /** No carry-over. */
        public static final Carryover NONE = new Carryover(Kilograms.ZERO, BigDecimal.ZERO);

        /** Validates the fields. */
        public Carryover {
            kilograms = kilograms == null ? Kilograms.ZERO : kilograms;
            cost = cost == null ? BigDecimal.ZERO : cost;
        }
    }

    /**
     * Factory: the date and time are set by the system.
     *
     * @param kilograms used only when there are no weighings
     * @return the new sale
     */
    public static Sale register(UUID companyId, long number, UUID customerId, DestinationType destination,
                                UUID productId, SoldGrade grade, PricePerKg price, Kilograms kilograms,
                                List<SaleWeighing> weighings, List<SettledLot> lots, Carryover carryover,
                                String notes, LocalDateTime now) {
        return new Sale(UUID.randomUUID(), companyId, number, customerId, destination, productId, grade, now, price,
                kilograms, weighings, lots, carryover, notes, RecordStatus.REGISTERED, null, null);
    }

    /** @return a sale read from storage */
    public static Sale restore(UUID id, UUID companyId, long number, UUID customerId, DestinationType destination,
                               UUID productId, SoldGrade grade, LocalDateTime soldAt, PricePerKg price,
                               Kilograms kilograms, List<SaleWeighing> weighings, List<SettledLot> lots,
                               Carryover carryover, String notes, RecordStatus status, LocalDateTime cancelledAt,
                               String cancellationReason) {
        return new Sale(id, companyId, number, customerId, destination, productId, grade, soldAt, price, kilograms,
                weighings, lots, carryover, notes, status, cancelledAt, cancellationReason);
    }

    /** Corrects the sale, keeping its number; the date and time may change. */
    public void correct(UUID customerId, DestinationType destination, SoldGrade grade, LocalDateTime soldAt,
                        PricePerKg price,
                        Kilograms kilograms, List<SaleWeighing> weighings, List<SettledLot> lots,
                        Carryover carryover, String notes) {
        checkActive();
        this.soldAt = Guard.notNull(soldAt, "fecha y hora");
        apply(customerId, destination, grade, price, kilograms, weighings, lots, carryover, notes);
    }

    /**
     * Cancels the sale. The lots it settled become pending again.
     *
     * @param reason reason shown in the history
     * @param now    current time
     */
    public void cancel(String reason, LocalDateTime now) {
        checkActive();
        this.cancellationReason = Guard.text(reason, "motivo", 200);
        this.status = RecordStatus.CANCELLED;
        this.cancelledAt = now;
    }

    private void apply(UUID customerId, DestinationType destination, SoldGrade grade, PricePerKg price,
                       Kilograms kilograms, List<SaleWeighing> weighings, List<SettledLot> lots,
                       Carryover carryover, String notes) {
        this.customerId = Guard.notNull(customerId, "comprador");
        this.destination = Guard.notNull(destination, "destino");
        this.grade = Guard.notNull(grade, "calidad");
        this.price = Guard.notNull(price, "precio por kg");
        this.weighings = weighings == null ? List.of() : List.copyOf(weighings);
        this.lots = lots == null ? List.of() : List.copyOf(lots);
        // With weighings, the kilograms are their sum. Without them, the typed kilograms are used.
        this.kilograms = this.weighings.isEmpty()
                ? Guard.notNull(kilograms, "kilos")
                : this.weighings.stream().map(SaleWeighing::kilograms).reduce(Kilograms.ZERO, Kilograms::plus);
        Guard.check(this.kilograms.isPositive(), "INVALID_WEIGHT", "Los kilos vendidos deben ser mayores que cero");
        Guard.check(this.weighings.size() <= MAX_WEIGHINGS, "TOO_MANY_WEIGHINGS",
                "Máximo " + MAX_WEIGHINGS + " pesas por venta");

        if (grade.factoryDestination()) {
            Guard.check(destination == DestinationType.FACTORY, "GRADE_FACTORY_ONLY",
                    "La calidad " + grade.name() + " se vende a fábricas: usa la sección Fábrica");
            Guard.check(!this.lots.isEmpty(), "LOTS_REQUIRED", "Elige qué compras de pasa estás vendiendo");
        } else {
            Guard.check(destination == DestinationType.BUYER, "GRADE_NOT_FOR_FACTORY",
                    "La calidad " + grade.name() + " no es para fábrica");
            Guard.check(this.lots.isEmpty(), "LOTS_NOT_ALLOWED", "Solo las ventas a fábrica liquidan lotes");
        }
        Set<UUID> seen = new HashSet<>();
        for (SettledLot lot : this.lots) {
            Guard.check(seen.add(lot.purchaseLineId()), "REPEATED_LOT", "Un lote aparece dos veces");
            if (lot.purchaseDate().isAfter(soldAt)) {
                throw new BusinessRuleException("LOT_AFTER_SALE",
                        "No puedes vender pasa de una compra posterior a la venta");
            }
            Guard.check(!lot.purchaseLineId().equals(id), "OWN_CARRY_OVER",
                    "Una venta no puede usar su propio sobrante");
        }
        Carryover kept = carryover == null ? Carryover.NONE : carryover;
        Guard.check(kept.kilograms().value().signum() == 0 || !this.lots.isEmpty(), "CARRY_OVER_WITHOUT_LOTS",
                "Solo una venta a fábrica puede dejar sobrante para la próxima entrega");
        Guard.check(!kept.kilograms().isPositive() || kept.kilograms().value().compareTo(lotKilograms().value()) < 0,
                "CARRY_OVER_TOO_LARGE",
                "El sobrante debe ser menor que los kilos almacenados de los lotes ("
                        + lotKilograms().value().toPlainString() + " kg)");
        this.carriedOverKilograms = kept.kilograms();
        this.carriedOverCost = kept.cost();
        this.notes = Guard.optionalText(notes, "observación", 500);
    }

    private void checkActive() {
        if (status == RecordStatus.CANCELLED) {
            throw new BusinessRuleException("SALE_CANCELLED", "La venta está anulada");
        }
    }

    /** @return {@code kilograms × price} */
    public Money totalAmount() {
        return price.times(kilograms);
    }

    /** @return kilograms bought in the settled lots */
    public Kilograms lotKilograms() {
        return lots.stream().map(SettledLot::kilograms).reduce(Kilograms.ZERO, Kilograms::plus);
    }

    /**
     * Shrinkage = kilograms of the lots − kilograms sold − kilograms carried over to the next delivery.
     * Negative when the factory weighed more.
     *
     * @return the shrinkage, or 0 when there are no lots
     */
    public BigDecimal shrinkageKilograms() {
        return lots.isEmpty() ? BigDecimal.ZERO.setScale(2)
                : lotKilograms().value().subtract(kilograms.value()).subtract(carriedOverKilograms.value());
    }

    /** @return kilograms kept for the next factory delivery (0 = none) */
    public Kilograms carriedOverKilograms() {
        return carriedOverKilograms;
    }

    /** @return purchase cost of the kilograms carried over */
    public BigDecimal carriedOverCost() {
        return carriedOverCost;
    }

    /** @return {@code true} when this sale left fruit for the next delivery */
    public boolean hasCarryover() {
        return carriedOverKilograms.isPositive();
    }

    /** @return the kilograms bought in the lots minus the carry-over: what this sale really settled */
    public Kilograms settledKilograms() {
        return Kilograms.of(lotKilograms().value().subtract(carriedOverKilograms.value()));
    }

    /** @return the oldest pickup among the lots, or {@code null} */
    public LocalDateTime firstPickup() {
        return lots.stream().map(SettledLot::purchaseDate).min(LocalDateTime::compareTo).orElse(null);
    }

    /** @return shrinkage as a percentage of the kilograms of the lots, 2 decimals */
    public BigDecimal shrinkagePercentage() {
        BigDecimal base = lotKilograms().value();
        return base.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : shrinkageKilograms().multiply(BigDecimal.valueOf(100)).divide(base, 2, RoundingMode.HALF_UP);
    }

    /** @return average days (weighted by kilograms) between each lot's purchase and this sale, 1 decimal */
    public BigDecimal averageDaysInStock() {
        BigDecimal base = lotKilograms().value();
        if (base.signum() == 0) {
            return BigDecimal.ZERO.setScale(1);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (SettledLot lot : lots) {
            BigDecimal days = BigDecimal.valueOf(Duration.between(lot.purchaseDate(), soldAt).toMinutes())
                    .divide(BigDecimal.valueOf(1440), 4, RoundingMode.HALF_UP);
            sum = sum.add(days.multiply(lot.kilograms().value()));
        }
        return sum.divide(base, 1, RoundingMode.HALF_UP);
    }

    /** @return days between the first pickup (oldest lot purchase) and this sale */
    public long daysSinceFirstPickup() {
        return lots.stream().map(SettledLot::purchaseDate).min(LocalDateTime::compareTo)
                .map(first -> ChronoUnit.DAYS.between(first.toLocalDate(), soldAt.toLocalDate()))
                .orElse(0L);
    }

    /** @return {@code true} when the sale was cancelled */
    public boolean isCancelled() {
        return status == RecordStatus.CANCELLED;
    }

    /** @return sale id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
    public UUID companyId() {
        return companyId;
    }

    /** @return correlative number inside the company */
    public long number() {
        return number;
    }

    /** @return buyer or factory id */
    public UUID customerId() {
        return customerId;
    }

    /** @return destination */
    public DestinationType destination() {
        return destination;
    }

    /** @return product id */
    public UUID productId() {
        return productId;
    }

    /** @return sold grade */
    public SoldGrade grade() {
        return grade;
    }

    /** @return date and time of the sale */
    public LocalDateTime soldAt() {
        return soldAt;
    }

    /** @return price per kg */
    public PricePerKg price() {
        return price;
    }

    /** @return kilograms sold */
    public Kilograms kilograms() {
        return kilograms;
    }

    /** @return optional weighings */
    public List<SaleWeighing> weighings() {
        return weighings;
    }

    /** @return settled lots (factory sales only) */
    public List<SettledLot> lots() {
        return lots;
    }

    /** @return optional notes */
    public String notes() {
        return notes;
    }

    /** @return status */
    public RecordStatus status() {
        return status;
    }

    /** @return cancellation time, or {@code null} */
    public LocalDateTime cancelledAt() {
        return cancelledAt;
    }

    /** @return cancellation reason, or {@code null} */
    public String cancellationReason() {
        return cancellationReason;
    }
}
