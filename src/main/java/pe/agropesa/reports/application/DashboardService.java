package pe.agropesa.reports.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.catalog.application.CatalogQueries;
import pe.agropesa.catalog.application.CatalogQueries.PricePoint;
import pe.agropesa.catalog.application.CatalogQueries.ProductInfo;
import pe.agropesa.inventory.application.InventoryService;
import pe.agropesa.inventory.application.InventoryService.ShrinkageDto;
import pe.agropesa.inventory.application.InventoryService.StockDto;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.domain.PartnerType;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseDto;
import pe.agropesa.purchases.application.PurchaseService;
import pe.agropesa.sales.application.SaleDtos.PendingFactoryFruitDto;
import pe.agropesa.sales.application.SaleDtos.SaleDto;
import pe.agropesa.sales.application.SaleService;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.domain.RecordStatus;

/** Everything the Home screen needs in a single call. */
@Service
public class DashboardService {

    private final CatalogQueries catalog;
    private final PurchaseService purchases;
    private final SaleService sales;
    private final InventoryService inventory;
    private final PartnerService partners;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service. */
    public DashboardService(CatalogQueries catalog, PurchaseService purchases, SaleService sales,
                            InventoryService inventory, PartnerService partners, CurrentUser currentUser, Clock clock) {
        this.catalog = catalog;
        this.purchases = purchases;
        this.sales = sales;
        this.inventory = inventory;
        this.partners = partners;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** Direction of the price compared with the previous one. */
    public enum Trend { UP, DOWN, SAME, NO_DATA }

    /** Price of the day of one grade, with its change and its recent history. */
    public record DailyPrice(UUID gradeId, String grade, boolean factoryDestination, BigDecimal currentPrice,
                             LocalDate effectiveFrom, BigDecimal previousPrice, BigDecimal changePercentage,
                             Trend trend, List<PricePoint> history) {
    }

    /** Totals of a period. {@code result = salesAmount + factoryAmount − purchaseAmount}. */
    public record Totals(int purchases, BigDecimal purchasedKilograms, BigDecimal purchaseAmount, int sales,
                         BigDecimal soldKilograms, BigDecimal salesAmount, BigDecimal factoryKilograms,
                         BigDecimal factoryAmount, BigDecimal shrinkageKilograms, BigDecimal result) {
    }

    /** One day of the 30-day chart. */
    public record DayPoint(LocalDate date, BigDecimal purchasedKilograms, BigDecimal soldKilograms,
                           BigDecimal purchaseAmount, BigDecimal salesAmount) {
    }

    /** One of the top suppliers of the month. */
    public record TopSupplier(UUID id, String name, int purchases, BigDecimal kilograms, BigDecimal amount) {
    }

    /** Active partner counters. */
    public record Counters(long activeSuppliers, long activeBuyers, long activeFactories) {
    }

    /** The Home screen. */
    public record DashboardDto(LocalDateTime generatedAt, UUID productId, String product, List<DailyPrice> dailyPrices,
                               Totals today, Totals month, List<StockDto> inventory,
                               PendingFactoryFruitDto pendingFactoryFruit, PurchaseDto lastPurchase, SaleDto lastSale,
                               List<DayPoint> last30Days, List<TopSupplier> topSuppliersOfMonth, Counters counters) {
    }

    /** @return the Home screen of the current company */
    @Transactional(readOnly = true)
    public DashboardDto get() {
        UUID companyId = currentUser.companyId();
        LocalDate today = LocalDate.now(clock);
        ProductInfo product = catalog.defaultProduct(companyId).orElse(null);

        List<DailyPrice> prices = new ArrayList<>();
        if (product != null) {
            for (CatalogQueries.GradeInfo grade : catalog.grades(companyId, product.id())) {
                if (grade.active()) {
                    prices.add(dailyPrice(companyId, grade.id(), grade.name(), grade.factoryDestination(), today));
                }
            }
        }

        LocalDate start30 = today.minusDays(29);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate from = start30.isBefore(monthStart) ? start30 : monthStart;
        DateRange range = new DateRange(from, today);
        List<PurchaseDto> purchaseList = purchases.search(companyId, null, null, null, null, range, false);
        List<SaleDto> saleList = sales.search(companyId, null, null, null, null, range, false);
        List<ShrinkageDto> shrinkageList = inventory.shrinkages(companyId, range).stream()
                .filter(s -> s.status() == RecordStatus.REGISTERED).toList();

        Map<LocalDate, BigDecimal[]> series = new LinkedHashMap<>();
        for (LocalDate day = start30; !day.isAfter(today); day = day.plusDays(1)) {
            series.put(day, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }
        purchaseList.forEach(p -> {
            BigDecimal[] point = series.get(p.dateTime().toLocalDate());
            if (point != null) {
                point[0] = point[0].add(p.totalKilograms());
                point[2] = point[2].add(p.totalAmount());
            }
        });
        saleList.forEach(s -> {
            BigDecimal[] point = series.get(s.dateTime().toLocalDate());
            if (point != null) {
                point[1] = point[1].add(s.kilograms());
                point[3] = point[3].add(s.totalAmount());
            }
        });
        List<DayPoint> points = series.entrySet().stream()
                .map(e -> new DayPoint(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .toList();

        Map<UUID, TopSupplier> top = new LinkedHashMap<>();
        purchaseList.stream()
                .filter(p -> !p.dateTime().toLocalDate().isBefore(monthStart) && p.supplier() != null)
                .forEach(p -> top.merge(p.supplier().id(),
                        new TopSupplier(p.supplier().id(), p.supplier().name(), 1, p.totalKilograms(), p.totalAmount()),
                        (a, b) -> new TopSupplier(a.id(), a.name(), a.purchases() + 1, a.kilograms().add(b.kilograms()),
                                a.amount().add(b.amount()))));

        PurchaseDto lastPurchase = purchases.search(companyId, null, null, null, null, null, false).stream()
                .findFirst().orElse(null);
        SaleDto lastSale = sales.search(companyId, null, null, null, null, null, false).stream()
                .findFirst().orElse(null);

        return new DashboardDto(LocalDateTime.now(clock), product == null ? null : product.id(),
                product == null ? null : product.name(), prices,
                totals(purchaseList, saleList, shrinkageList, today, today),
                totals(purchaseList, saleList, shrinkageList, monthStart, today), inventory.stock(companyId),
                sales.pendingFactoryFruit(null, null), lastPurchase, lastSale, points,
                top.values().stream().sorted(Comparator.comparing(TopSupplier::kilograms).reversed()).limit(5).toList(),
                new Counters(partners.countActive(companyId, PartnerType.SUPPLIER),
                        partners.countActive(companyId, PartnerType.BUYER),
                        partners.countActive(companyId, PartnerType.FACTORY)));
    }

    /**
     * Price of the day of one grade, compared with the previous effective price.
     *
     * @return the daily price
     */
    DailyPrice dailyPrice(UUID companyId, UUID gradeId, String name, boolean factoryDestination, LocalDate today) {
        List<PricePoint> history = catalog.priceHistory(companyId, gradeId, today, 12);
        if (history.isEmpty()) {
            return new DailyPrice(gradeId, name, factoryDestination, null, null, null, null, Trend.NO_DATA, history);
        }
        PricePoint current = history.get(history.size() - 1);
        PricePoint previous = history.size() > 1 ? history.get(history.size() - 2) : null;
        BigDecimal change = null;
        Trend trend = Trend.NO_DATA;
        if (previous != null) {
            change = current.pricePerKg().subtract(previous.pricePerKg()).multiply(BigDecimal.valueOf(100))
                    .divide(previous.pricePerKg(), 2, RoundingMode.HALF_UP);
            trend = change.signum() > 0 ? Trend.UP : change.signum() < 0 ? Trend.DOWN : Trend.SAME;
        }
        return new DailyPrice(gradeId, name, factoryDestination, current.pricePerKg(), current.effectiveFrom(),
                previous == null ? null : previous.pricePerKg(), change, trend, history);
    }

    private static Totals totals(List<PurchaseDto> purchaseList, List<SaleDto> saleList,
                                 List<ShrinkageDto> shrinkageList, LocalDate from, LocalDate to) {
        int purchaseCount = 0;
        int saleCount = 0;
        BigDecimal purchasedKg = BigDecimal.ZERO;
        BigDecimal purchaseAmount = BigDecimal.ZERO;
        BigDecimal soldKg = BigDecimal.ZERO;
        BigDecimal salesAmount = BigDecimal.ZERO;
        BigDecimal factoryKg = BigDecimal.ZERO;
        BigDecimal factoryAmount = BigDecimal.ZERO;
        BigDecimal shrinkage = BigDecimal.ZERO;
        for (PurchaseDto purchase : purchaseList) {
            if (within(purchase.dateTime(), from, to)) {
                purchaseCount++;
                purchasedKg = purchasedKg.add(purchase.totalKilograms());
                purchaseAmount = purchaseAmount.add(purchase.totalAmount());
            }
        }
        for (SaleDto sale : saleList) {
            if (within(sale.dateTime(), from, to)) {
                saleCount++;
                if (sale.destination() == DestinationType.FACTORY) {
                    factoryKg = factoryKg.add(sale.kilograms());
                    factoryAmount = factoryAmount.add(sale.totalAmount());
                    shrinkage = shrinkage.add(sale.shrinkageKilograms().max(BigDecimal.ZERO));
                } else {
                    soldKg = soldKg.add(sale.kilograms());
                    salesAmount = salesAmount.add(sale.totalAmount());
                }
            }
        }
        for (ShrinkageDto record : shrinkageList) {
            if (within(record.dateTime(), from, to)) {
                shrinkage = shrinkage.add(record.kilograms());
            }
        }
        return new Totals(purchaseCount, purchasedKg, purchaseAmount, saleCount, soldKg, salesAmount, factoryKg,
                factoryAmount, shrinkage, salesAmount.add(factoryAmount).subtract(purchaseAmount));
    }

    private static boolean within(LocalDateTime dateTime, LocalDate from, LocalDate to) {
        LocalDate day = dateTime.toLocalDate();
        return !day.isBefore(from) && !day.isAfter(to);
    }
}
