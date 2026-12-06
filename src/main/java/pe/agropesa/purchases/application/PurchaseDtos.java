package pe.agropesa.purchases.application;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import pe.agropesa.purchases.domain.Purchase;
import pe.agropesa.purchases.domain.PurchaseLine;
import pe.agropesa.purchases.domain.Weighing;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.RecordStatus;

/** Input commands and output DTOs of the purchases context. */
public final class PurchaseDtos {

    private PurchaseDtos() {
    }

    /** One weighing typed by the user. */
    public record WeighingCommand(BigDecimal kilograms, Integer containerCount, ContainerType containerType) {
    }

    /** One grade block; {@code pricePerKg = null} uses the price in force on the Prices screen. */
    public record LineCommand(UUID gradeId, BigDecimal pricePerKg, List<WeighingCommand> weighings) {
    }

    /**
     * A purchase; {@code productId = null} uses the default product.
     *
     * @param dateTime date and time of the purchase (Lima time); {@code null} uses the current time when
     *                 registering and keeps the stored one when correcting
     */
    public record PurchaseCommand(UUID supplierId, UUID productId, LocalDateTime dateTime, String notes,
                                  List<LineCommand> lines) {
    }

    /** Supplier summary inside a purchase. */
    public record SupplierDto(UUID id, String name, String document) {
    }

    /** One weighing. */
    public record WeighingDto(int number, BigDecimal kilograms, int containerCount, ContainerType containerType) {

        static WeighingDto from(Weighing w) {
            return new WeighingDto(w.number(), w.kilograms().value(), w.containerCount(), w.containerType());
        }
    }

    /**
     * One grade block with its calculation: {@code kilograms × pricePerKg = subtotal}.
     *
     * @param id             line id (factory lot id when {@code factoryDestination})
     * @param gradeId        grade id
     * @param grade          grade name
     * @param factoryDestination     whether this fruit goes to factories
     * @param pricePerKg     price per kg
     * @param kilograms      total weight of the block
     * @param subtotal       {@code kilograms × pricePerKg}
     * @param boxKilograms   weight weighed in boxes
     * @param crateKilograms weight weighed in crates
     * @param boxes          number of boxes
     * @param crates         number of crates
     * @param weighings      every weighing
     */
    public record LineDto(UUID id, UUID gradeId, String grade, boolean factoryDestination, BigDecimal pricePerKg,
                          BigDecimal kilograms, BigDecimal subtotal, BigDecimal boxKilograms,
                          BigDecimal crateKilograms, int boxes, int crates, List<WeighingDto> weighings) {

        static LineDto from(PurchaseLine l) {
            return new LineDto(l.id(), l.grade().id(), l.grade().name(), l.grade().factoryDestination(), l.price().value(),
                    l.kilograms().value(), l.subtotal().amount(), l.kilograms(ContainerType.BOX).value(),
                    l.kilograms(ContainerType.CRATE).value(), l.containers(ContainerType.BOX),
                    l.containers(ContainerType.CRATE), l.weighings().stream().map(WeighingDto::from).toList());
        }
    }

    /**
     * A purchase with its totals ({@code totalAmount} is the sum of the line subtotals).
     *
     * @param editable {@code false} when cancelled or when a factory lot was already sold
     */
    public record PurchaseDto(UUID id, long number, LocalDateTime dateTime, SupplierDto supplier, UUID productId,
                              List<LineDto> lines, BigDecimal totalKilograms, BigDecimal totalAmount,
                              int weighingCount, int boxes, int crates, String notes, RecordStatus status,
                              LocalDateTime cancelledAt, String cancellationReason, boolean editable) {

        static PurchaseDto from(Purchase p, SupplierDto supplier, boolean editable) {
            List<LineDto> lines = p.lines().stream().map(LineDto::from).toList();
            return new PurchaseDto(p.id(), p.number(), p.purchasedAt(), supplier, p.productId(), lines,
                    p.totalKilograms().value(), p.totalAmount().amount(), p.weighingCount(),
                    lines.stream().mapToInt(LineDto::boxes).sum(), lines.stream().mapToInt(LineDto::crates).sum(),
                    p.notes(), p.status(), p.cancelledAt(), p.cancellationReason(), editable && !p.isCancelled());
        }
    }

    /**
     * Factory lot: the factory-grade fruit of one purchase, sold or still pending.
     *
     * @param lineId         purchase line id (lot id)
     * @param purchaseId     purchase id
     * @param purchaseNumber purchase number
     * @param purchaseDate   date and time of the purchase
     * @param supplier       supplier
     * @param gradeId        grade id
     * @param grade          grade name
     * @param kilograms      weight bought
     * @param pricePerKg     purchase price
     * @param cost           {@code kilograms × pricePerKg}
     */
    public record FactoryLotDto(UUID lineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                                SupplierDto supplier, UUID gradeId, String grade, BigDecimal kilograms,
                                BigDecimal pricePerKg, BigDecimal cost) {
    }
}
