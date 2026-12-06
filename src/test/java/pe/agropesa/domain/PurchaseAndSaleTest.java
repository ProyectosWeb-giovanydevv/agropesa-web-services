package pe.agropesa.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pe.agropesa.purchases.domain.GradeRef;
import pe.agropesa.purchases.domain.Purchase;
import pe.agropesa.purchases.domain.PurchaseLine;
import pe.agropesa.purchases.domain.Weighing;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.sales.domain.Sale;
import pe.agropesa.sales.domain.SaleWeighing;
import pe.agropesa.sales.domain.SettledLot;
import pe.agropesa.sales.domain.SoldGrade;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.PricePerKg;

/** Rules of the purchase and sale aggregates: totals, cancellation and factory shrinkage. */
class PurchaseAndSaleTest {

    static final UUID COMPANY = UUID.randomUUID();
    static final GradeRef FIRST = new GradeRef(UUID.randomUUID(), "Primera", false);
    static final GradeRef FACTORY = new GradeRef(UUID.randomUUID(), "Fábrica", true);
    static final LocalDateTime MONDAY = LocalDateTime.of(2026, 11, 30, 8, 0);

    static Weighing weighing(String kg, int containers, ContainerType type) {
        return new Weighing(99, Kilograms.of(kg), containers, type);
    }

    static PurchaseLine line(GradeRef grade, String price, Weighing... weighings) {
        return new PurchaseLine(UUID.randomUUID(), grade, PricePerKg.of(new BigDecimal(price)), List.of(weighings));
    }

    static Purchase purchase() {
        PurchaseLine first = line(FIRST, "1.50", weighing("100.00", 5, ContainerType.CRATE),
                weighing("98.50", 5, ContainerType.CRATE), weighing("60", 3, ContainerType.BOX));
        PurchaseLine factory = line(FACTORY, "0.60", weighing("120", 6, ContainerType.CRATE));
        return Purchase.register(COMPANY, 1, UUID.randomUUID(), UUID.randomUUID(), List.of(first, factory), null, MONDAY);
    }

    @Test
    void purchaseComputesTotalsAndRenumbersWeighings() {
        Purchase purchase = purchase();
        assertThat(purchase.totalKilograms().value()).isEqualByComparingTo("378.50");
        // 258.50 × 1.50 + 120 × 0.60 = 387.75 + 72.00
        assertThat(purchase.totalAmount().amount()).isEqualByComparingTo("459.75");
        assertThat(purchase.kilograms(ContainerType.BOX).value()).isEqualByComparingTo("60.00");
        assertThat(purchase.lines().get(0).weighings()).extracting(Weighing::number).containsExactly(1, 2, 3);
        assertThat(purchase.lines().get(0).containers(ContainerType.CRATE)).isEqualTo(10);
        assertThat(purchase.weighingCount()).isEqualTo(4);
    }

    @Test
    void purchaseRejectsRepeatedGradeAndEmptyPurchase() {
        PurchaseLine a = line(FIRST, "1", weighing("10", 1, ContainerType.BOX));
        PurchaseLine b = line(FIRST, "1", weighing("10", 1, ContainerType.BOX));
        assertThatThrownBy(() -> Purchase.register(COMPANY, 1, UUID.randomUUID(), UUID.randomUUID(), List.of(a, b), null, MONDAY))
                .hasMessageContaining("dos veces");
        assertThatThrownBy(() -> Purchase.register(COMPANY, 1, UUID.randomUUID(), UUID.randomUUID(), List.of(), null, MONDAY))
                .hasMessageContaining("al menos una pesa");
        assertThatThrownBy(() -> weighing("0", 1, ContainerType.BOX)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void purchaseWithSoldLotCannotBeCorrectedOrCancelled() {
        Purchase purchase = purchase();
        UUID factoryLot = purchase.lines().get(1).id();
        assertThatThrownBy(() -> purchase.cancel("error", MONDAY.plusDays(1), Set.of(factoryLot)))
                .hasMessageContaining("ya se vendió");
        purchase.cancel("error de digitación", MONDAY.plusDays(1), Set.of());
        assertThat(purchase.isCancelled()).isTrue();
        assertThatThrownBy(() -> purchase.cancel("otra vez", MONDAY.plusDays(1), Set.of())).hasMessageContaining("anulada");
    }

    @Test
    void factorySaleComputesShrinkageAndDays() {
        LocalDateTime saturday = LocalDateTime.of(2026, 12, 5, 10, 0);
        List<SettledLot> lots = List.of(
                new SettledLot(UUID.randomUUID(), UUID.randomUUID(), 1, MONDAY, Kilograms.of("600")),
                new SettledLot(UUID.randomUUID(), UUID.randomUUID(), 2, MONDAY.plusDays(2), Kilograms.of("400")));
        Sale sale = Sale.register(COMPANY, 1, UUID.randomUUID(), DestinationType.FACTORY, UUID.randomUUID(),
                new SoldGrade(FACTORY.id(), "Fábrica", true), PricePerKg.of(new BigDecimal("0.80")), Kilograms.of("950"),
                List.of(), lots, Sale.Carryover.NONE, null, saturday);
        assertThat(sale.lotKilograms().value()).isEqualByComparingTo("1000");
        assertThat(sale.shrinkageKilograms()).isEqualByComparingTo("50");
        assertThat(sale.shrinkagePercentage()).isEqualByComparingTo("5.00");
        assertThat(sale.daysSinceFirstPickup()).isEqualTo(5);
        assertThat(sale.totalAmount().amount()).isEqualByComparingTo("760.00");
        assertThat(sale.averageDaysInStock()).isEqualByComparingTo("4.3"); // (5.08×600 + 3.08×400)/1000

        // 30 kg did not fit in the truck: they are kept for the next delivery, not counted as shrinkage
        Sale withCarryover = Sale.register(COMPANY, 2, UUID.randomUUID(), DestinationType.FACTORY, UUID.randomUUID(),
                new SoldGrade(FACTORY.id(), "Fábrica", true), PricePerKg.of(new BigDecimal("0.80")), Kilograms.of("950"),
                List.of(), lots, new Sale.Carryover(Kilograms.of("30"), new BigDecimal("18")), null, saturday);
        assertThat(withCarryover.shrinkageKilograms()).isEqualByComparingTo("20");
        assertThat(withCarryover.shrinkagePercentage()).isEqualByComparingTo("2.00");
        assertThat(withCarryover.settledKilograms().value()).isEqualByComparingTo("970");
        assertThatThrownBy(() -> Sale.register(COMPANY, 3, UUID.randomUUID(), DestinationType.FACTORY, UUID.randomUUID(),
                new SoldGrade(FACTORY.id(), "Fábrica", true), PricePerKg.of(BigDecimal.ONE), Kilograms.of("10"),
                List.of(), lots, new Sale.Carryover(Kilograms.of("1000"), BigDecimal.ZERO), null, saturday))
                .hasMessageContaining("sobrante");
    }

    @Test
    void destinationAndWeighingRules() {
        SoldGrade first = new SoldGrade(FIRST.id(), "Primera", false);
        SoldGrade factory = new SoldGrade(FACTORY.id(), "Fábrica", true);
        assertThatThrownBy(() -> Sale.register(COMPANY, 1, UUID.randomUUID(), DestinationType.BUYER, UUID.randomUUID(),
                factory, PricePerKg.of(BigDecimal.ONE), Kilograms.of("10"), List.of(), List.of(), Sale.Carryover.NONE, null, MONDAY))
                .hasMessageContaining("fábricas");
        assertThatThrownBy(() -> Sale.register(COMPANY, 1, UUID.randomUUID(), DestinationType.FACTORY, UUID.randomUUID(),
                factory, PricePerKg.of(BigDecimal.ONE), Kilograms.of("10"), List.of(), List.of(), Sale.Carryover.NONE, null, MONDAY))
                .hasMessageContaining("Elige");
        Sale withWeighings = Sale.register(COMPANY, 1, UUID.randomUUID(), DestinationType.BUYER, UUID.randomUUID(), first,
                PricePerKg.of(new BigDecimal("2")), null,
                List.of(new SaleWeighing(1, Kilograms.of("50"), 2, ContainerType.CRATE),
                        new SaleWeighing(2, Kilograms.of("25.5"), 1, ContainerType.BOX)),
                List.of(), Sale.Carryover.NONE, null, MONDAY);
        assertThat(withWeighings.kilograms().value()).isEqualByComparingTo("75.50");
        assertThat(withWeighings.totalAmount().amount()).isEqualByComparingTo("151.00");
        assertThat(withWeighings.shrinkageKilograms()).isEqualByComparingTo("0");
    }
}
