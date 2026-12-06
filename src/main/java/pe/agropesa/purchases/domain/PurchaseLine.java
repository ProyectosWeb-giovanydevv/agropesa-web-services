package pe.agropesa.purchases.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.Money;
import pe.agropesa.shared.domain.PricePerKg;

/**
 * Entity: what was bought of one grade inside a purchase (the "Primera" or "Pasa" block) with its price and its
 * weighings. When the grade goes to factories, this line is a "lot" that is later settled by a factory sale.
 */
public class PurchaseLine {

    /** Maximum weighings per grade. */
    public static final int MAX_WEIGHINGS = 500;

    private final UUID id;
    private final GradeRef grade;
    private final PricePerKg price;
    private final List<Weighing> weighings;

    /**
     * @param id        line id (identity of the lot)
     * @param grade     grade of the fruit
     * @param price     price per kg agreed in this purchase
     * @param weighings weighings; they are renumbered from 1
     */
    public PurchaseLine(UUID id, GradeRef grade, PricePerKg price, List<Weighing> weighings) {
        this.id = Guard.notNull(id, "línea");
        this.grade = Guard.notNull(grade, "calidad");
        this.price = Guard.notNull(price, "precio de " + grade.name());
        Guard.notNull(weighings, "pesas");
        Guard.check(!weighings.isEmpty(), "LINE_WITHOUT_WEIGHINGS", "Registra al menos una pesa de " + grade.name());
        Guard.check(weighings.size() <= MAX_WEIGHINGS, "TOO_MANY_WEIGHINGS",
                "Máximo " + MAX_WEIGHINGS + " pesas por calidad");
        List<Weighing> numbered = new ArrayList<>(weighings.size());
        for (int i = 0; i < weighings.size(); i++) {
            numbered.add(weighings.get(i).renumber(i + 1));
        }
        this.weighings = Collections.unmodifiableList(numbered);
    }

    /** @return total weight of the line */
    public Kilograms kilograms() {
        return weighings.stream().map(Weighing::kilograms).reduce(Kilograms.ZERO, Kilograms::plus);
    }

    /** @return weight weighed in one container type */
    public Kilograms kilograms(ContainerType containerType) {
        return weighings.stream().filter(w -> w.containerType() == containerType).map(Weighing::kilograms)
                .reduce(Kilograms.ZERO, Kilograms::plus);
    }

    /** @return number of containers of one type */
    public int containers(ContainerType containerType) {
        return weighings.stream().filter(w -> w.containerType() == containerType)
                .mapToInt(Weighing::containerCount).sum();
    }

    /** @return {@code kilograms × price}, rounded to cents */
    public Money subtotal() {
        return price.times(kilograms());
    }

    /** @return line id */
    public UUID id() {
        return id;
    }

    /** @return grade */
    public GradeRef grade() {
        return grade;
    }

    /** @return price per kg */
    public PricePerKg price() {
        return price;
    }

    /** @return weighings, numbered from 1 */
    public List<Weighing> weighings() {
        return weighings;
    }
}
