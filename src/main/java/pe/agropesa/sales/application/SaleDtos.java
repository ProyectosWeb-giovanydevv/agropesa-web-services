package pe.agropesa.sales.application;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.RecordStatus;

/** Input commands and output DTOs of the sales context. */
public final class SaleDtos {

    private SaleDtos() {
    }

    /** One weighing typed by the user. */
    public record SaleWeighingCommand(BigDecimal kilograms, Integer containerCount, ContainerType containerType) {
    }

    /**
     * A sale. {@code kilograms} is used when there are no weighings. For factory sales, {@code lots} are the pending
     * lots being sold (purchase lines or carry-overs), or {@code settleAllPending = true} takes every pending lot of
     * the grade. {@code carriedOverKilograms} is the fruit of those lots kept for the next delivery (not shrinkage).
     */
    public record SaleCommand(UUID customerId, UUID productId, UUID gradeId, BigDecimal pricePerKg,
                              BigDecimal kilograms, List<SaleWeighingCommand> weighings, List<UUID> lots,
                              boolean settleAllPending, BigDecimal carriedOverKilograms, String notes,
                              LocalDateTime dateTime) {
    }

    /** Buyer, factory or supplier summary. */
    public record PartyDto(UUID id, String name, String document) {
    }

    /** One weighing. */
    public record WeighingDto(int number, BigDecimal kilograms, int containerCount, ContainerType containerType) {
    }

    /**
     * One settled lot.
     *
     * @param carryOver {@code true} when the lot is the leftover of an earlier factory sale; then
     *                  {@code purchaseLineId} and {@code purchaseId} are that sale's id and {@code purchaseNumber} its
     *                  number
     */
    public record LotDto(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                         BigDecimal kilograms, boolean carryOver) {
    }

    /**
     * A sale with its calculation: {@code kilograms × pricePerKg = totalAmount}. For factory sales,
     * {@code shrinkageKilograms = lotKilograms − kilograms − carriedOverKilograms}.
     *
     * @param carriedOverKilograms fruit kept for the next delivery (pending again, not shrinkage)
     * @param editable             {@code false} when cancelled or when its carry-over was already used by another sale
     */
    public record SaleDto(UUID id, long number, LocalDateTime dateTime, DestinationType destination,
                          PartyDto customer, UUID productId, UUID gradeId, String grade, BigDecimal pricePerKg,
                          BigDecimal kilograms, BigDecimal totalAmount, List<WeighingDto> weighings, List<LotDto> lots,
                          BigDecimal lotKilograms, BigDecimal carriedOverKilograms, boolean editable,
                          BigDecimal shrinkageKilograms, BigDecimal shrinkagePercentage,
                          BigDecimal averageDaysInStock, long daysSinceFirstPickup, String notes,
                          RecordStatus status, LocalDateTime cancelledAt, String cancellationReason) {
    }

    /**
     * A factory lot not sold yet.
     *
     * @param carryOver {@code true} for the leftover of an earlier factory sale: {@code purchaseLineId} and
     *                  {@code purchaseId} are that sale's id, {@code purchaseNumber} its number, {@code supplier} is
     *                  {@code null} and {@code purchaseDate} is its oldest pickup
     */
    public record PendingLotDto(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                                PartyDto supplier, UUID gradeId, String grade, BigDecimal kilograms,
                                BigDecimal pricePerKg, BigDecimal cost, long daysInStock, boolean carryOver) {
    }

    /** "Pending factory fruit" screen: what is stored and not sold to a factory yet. */
    public record PendingFactoryFruitDto(List<PendingLotDto> lots, BigDecimal totalKilograms, BigDecimal totalCost,
                                         LocalDateTime firstPickup, long daysSinceFirstPickup) {
    }

    /**
     * Comparison shown before saving a factory sale. {@code shrinkage = stored − sold − carriedOver};
     * {@code lotCost} excludes the cost of the carry-over, and {@code result = saleAmount − lotCost}.
     */
    public record FactoryComparisonDto(BigDecimal storedKilograms, BigDecimal soldKilograms,
                                       BigDecimal carriedOverKilograms, BigDecimal shrinkageKilograms, BigDecimal shrinkagePercentage,
                                       BigDecimal lotCost, BigDecimal saleAmount, BigDecimal result,
                                       BigDecimal averageDaysInStock, long daysSinceFirstPickup, int lotCount) {
    }
}
