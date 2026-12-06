package pe.agropesa.purchases.domain;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.Money;
import pe.agropesa.shared.domain.RecordStatus;

/**
 * Aggregate root: what was bought from a farmer at one moment, split by grade, with every weighing.
 * Totals are always calculated, never received from the client.
 */
public class Purchase {

    private final UUID id;
    private final UUID companyId;
    private final long number;
    private UUID supplierId;
    private final UUID productId;
    private LocalDateTime purchasedAt;
    private List<PurchaseLine> lines;
    private String notes;
    private RecordStatus status;
    private LocalDateTime cancelledAt;
    private String cancellationReason;

    private Purchase(UUID id, UUID companyId, long number, UUID supplierId, UUID productId, LocalDateTime purchasedAt,
                     List<PurchaseLine> lines, String notes, RecordStatus status, LocalDateTime cancelledAt,
                     String cancellationReason) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        Guard.check(number > 0, "INVALID_NUMBER", "Número de compra inválido");
        this.number = number;
        this.productId = Guard.notNull(productId, "producto");
        this.purchasedAt = Guard.notNull(purchasedAt, "fecha y hora");
        this.status = Guard.notNull(status, "estado");
        this.cancelledAt = cancelledAt;
        this.cancellationReason = cancellationReason;
        apply(supplierId, lines, notes);
    }

    /**
     * Factory. The application service passes the date and time typed by the user, or the current time.
     *
     * @return the new purchase
     */
    public static Purchase register(UUID companyId, long number, UUID supplierId, UUID productId,
                                    List<PurchaseLine> lines, String notes, LocalDateTime now) {
        return new Purchase(UUID.randomUUID(), companyId, number, supplierId, productId, now, lines, notes,
                RecordStatus.REGISTERED, null, null);
    }

    /** @return a purchase read from storage */
    public static Purchase restore(UUID id, UUID companyId, long number, UUID supplierId, UUID productId,
                                   LocalDateTime purchasedAt, List<PurchaseLine> lines, String notes,
                                   RecordStatus status, LocalDateTime cancelledAt, String cancellationReason) {
        return new Purchase(id, companyId, number, supplierId, productId, purchasedAt, lines, notes, status,
                cancelledAt, cancellationReason);
    }

    /**
     * Corrects a purchase, keeping its number. Every line and weighing is replaced. Not allowed when one of its
     * lots was already sold to a factory.
     *
     * @param purchasedAt new date and time of the purchase
     * @param settledLots ids of the lines already settled by a factory sale
     */
    public void correct(UUID supplierId, LocalDateTime purchasedAt, List<PurchaseLine> lines, String notes,
                        Set<UUID> settledLots) {
        checkActive();
        checkNoSettledLots(settledLots);
        this.purchasedAt = Guard.notNull(purchasedAt, "fecha y hora");
        apply(supplierId, lines, notes);
    }

    /**
     * Cancels the purchase. It is kept with its reason for traceability.
     *
     * @param settledLots ids of the lines already settled by a factory sale
     */
    public void cancel(String reason, LocalDateTime now, Set<UUID> settledLots) {
        checkActive();
        checkNoSettledLots(settledLots);
        this.cancellationReason = Guard.text(reason, "motivo", 200);
        this.status = RecordStatus.CANCELLED;
        this.cancelledAt = now;
    }

    private void apply(UUID supplierId, List<PurchaseLine> lines, String notes) {
        this.supplierId = Guard.notNull(supplierId, "proveedor");
        Guard.notNull(lines, "líneas");
        Guard.check(!lines.isEmpty(), "EMPTY_PURCHASE", "La compra debe tener al menos una pesa");
        Set<UUID> grades = new HashSet<>();
        for (PurchaseLine line : lines) {
            Guard.check(grades.add(line.grade().id()), "REPEATED_GRADE",
                    "La calidad " + line.grade().name() + " aparece dos veces en la compra");
        }
        this.lines = List.copyOf(lines);
        this.notes = Guard.optionalText(notes, "observación", 500);
    }

    private void checkActive() {
        if (status == RecordStatus.CANCELLED) {
            throw new BusinessRuleException("PURCHASE_CANCELLED", "La compra está anulada");
        }
    }

    private void checkNoSettledLots(Set<UUID> settledLots) {
        if (lines.stream().anyMatch(line -> settledLots.contains(line.id()))) {
            throw new BusinessRuleException("LOT_ALREADY_SOLD",
                    "No se puede cambiar: la pasa de esta compra ya se vendió a una fábrica. Anula primero esa venta");
        }
    }

    /** @return total weight of every line */
    public Kilograms totalKilograms() {
        return lines.stream().map(PurchaseLine::kilograms).reduce(Kilograms.ZERO, Kilograms::plus);
    }

    /** @return weight weighed in one container type */
    public Kilograms kilograms(ContainerType containerType) {
        return lines.stream().map(line -> line.kilograms(containerType)).reduce(Kilograms.ZERO, Kilograms::plus);
    }

    /** @return sum of the subtotals of every grade */
    public Money totalAmount() {
        return lines.stream().map(PurchaseLine::subtotal).reduce(Money.ZERO, Money::plus);
    }

    /** @return number of weighings of every line */
    public int weighingCount() {
        return lines.stream().mapToInt(line -> line.weighings().size()).sum();
    }

    /** @return {@code true} when the purchase was cancelled */
    public boolean isCancelled() {
        return status == RecordStatus.CANCELLED;
    }

    /** @return purchase id */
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

    /** @return supplier id */
    public UUID supplierId() {
        return supplierId;
    }

    /** @return product id */
    public UUID productId() {
        return productId;
    }

    /** @return date and time of the purchase (Lima time) */
    public LocalDateTime purchasedAt() {
        return purchasedAt;
    }

    /** @return lines by grade */
    public List<PurchaseLine> lines() {
        return lines;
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
