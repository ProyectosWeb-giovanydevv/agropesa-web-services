package pe.agropesa.sales.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;

/**
 * Factory lot settled by a factory sale. It is either a purchase line or the leftover ("carry-over") of an earlier
 * factory sale. It keeps the kilograms at settlement time: shrinkage is
 * {@code kilograms of the lots − kilograms weighed by the factory − kilograms carried over}.
 *
 * @param purchaseLineId purchase line id (lot id); for a carry-over, the id of the sale that left it
 * @param purchaseId     purchase id; for a carry-over, the id of the sale that left it
 * @param purchaseNumber purchase number; for a carry-over, the number of the sale that left it
 * @param purchaseDate   date and time of the purchase; for a carry-over, the oldest pickup of that sale
 * @param kilograms      kilograms bought, or kilograms carried over
 * @param carryOver      {@code true} when the lot is the leftover of an earlier factory sale
 */
public record SettledLot(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                         Kilograms kilograms, boolean carryOver) {

    /** Creates a lot that comes from a purchase line. */
    public SettledLot(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                      Kilograms kilograms) {
        this(purchaseLineId, purchaseId, purchaseNumber, purchaseDate, kilograms, false);
    }

    /** Validates the fields. */
    public SettledLot {
        Guard.notNull(purchaseLineId, "lote");
        Guard.notNull(purchaseId, "compra");
        Guard.notNull(purchaseDate, "fecha de compra");
        Guard.notNull(kilograms, "kilos");
    }
}
