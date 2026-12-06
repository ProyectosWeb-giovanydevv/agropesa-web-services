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
     * A sale. {@code kilograms} is used when there are no weighings. For factory sales, {@code lots} are the purchase
     * lines being sold, or {@code settleAllPending = true} takes every pending lot of the grade.
     */
    public record SaleCommand(UUID customerId, UUID productId, UUID gradeId, BigDecimal pricePerKg,
                              BigDecimal kilograms, List<SaleWeighingCommand> weighings, List<UUID> lots,
                              boolean settleAllPending, String notes) {
    }

    /** Buyer, factory or supplier summary. */
    public record PartyDto(UUID id, String name, String document) {
    }

    /** One weighing. */
    public record WeighingDto(int number, BigDecimal kilograms, int containerCount, ContainerType containerType) {
    }

    /** One settled lot. */
    public record LotDto(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                         BigDecimal kilograms) {
    }

    /**
     * A sale with its calculation: {@code kilograms × pricePerKg = totalAmount}. For factory sales,
     * {@code shrinkageKilograms = lotKilograms − kilograms}.
     */
    public record SaleDto(UUID id, long number, LocalDateTime dateTime, DestinationType destination,
                          PartyDto customer, UUID productId, UUID gradeId, String grade, BigDecimal pricePerKg,
                          BigDecimal kilograms, BigDecimal totalAmount, List<WeighingDto> weighings, List<LotDto> lots,
                          BigDecimal lotKilograms, BigDecimal shrinkageKilograms, BigDecimal shrinkagePercentage,
                          BigDecimal averageDaysInStock, long daysSinceFirstPickup, String notes,
                          RecordStatus status, LocalDateTime cancelledAt, String cancellationReason) {
    }

    /** A factory lot not sold yet. */
    public record PendingLotDto(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                                PartyDto supplier, UUID gradeId, String grade, BigDecimal kilograms,
                                BigDecimal pricePerKg, BigDecimal cost, long daysInStock) {
    }

    /** "Pending factory fruit" screen: what is stored and not sold to a factory yet. */
    public record PendingFactoryFruitDto(List<PendingLotDto> lots, BigDecimal totalKilograms, BigDecimal totalCost,
                                         LocalDateTime firstPickup, long daysSinceFirstPickup) {
    }

    /** Comparison shown before saving a factory sale. {@code result = saleAmount − lotCost}. */
    public record FactoryComparisonDto(BigDecimal storedKilograms, BigDecimal soldKilograms,
                                       BigDecimal shrinkageKilograms, BigDecimal shrinkagePercentage,
                                       BigDecimal lotCost, BigDecimal saleAmount, BigDecimal result,
                                       BigDecimal averageDaysInStock, long daysSinceFirstPickup, int lotCount) {
    }
}
