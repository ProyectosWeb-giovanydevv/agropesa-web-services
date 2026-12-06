package pe.agropesa.reports.application;

import static pe.agropesa.reports.application.ReportDocument.DataType.DATE;
import static pe.agropesa.reports.application.ReportDocument.DataType.DATE_TIME;
import static pe.agropesa.reports.application.ReportDocument.DataType.DAYS;
import static pe.agropesa.reports.application.ReportDocument.DataType.INTEGER;
import static pe.agropesa.reports.application.ReportDocument.DataType.KG;
import static pe.agropesa.reports.application.ReportDocument.DataType.PERCENTAGE;
import static pe.agropesa.reports.application.ReportDocument.DataType.PRICE;
import static pe.agropesa.reports.application.ReportDocument.DataType.SOLES;
import static pe.agropesa.reports.application.ReportDocument.DataType.TEXT;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.application.AccountDtos;
import pe.agropesa.accounts.application.CompanyService;
import pe.agropesa.inventory.application.InventoryService;
import pe.agropesa.inventory.application.InventoryService.ShrinkageDto;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.application.PartnerService.PartnerInfo;
import pe.agropesa.partners.domain.PartnerType;
import pe.agropesa.purchases.application.PurchaseDtos.LineDto;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseDto;
import pe.agropesa.purchases.application.PurchaseDtos.SupplierDto;
import pe.agropesa.purchases.application.PurchaseDtos.WeighingDto;
import pe.agropesa.purchases.application.PurchaseService;
import pe.agropesa.reports.application.ReportDocument.Indicator;
import pe.agropesa.reports.application.ReportDocument.Letterhead;
import pe.agropesa.reports.application.ReportDocument.Section;
import pe.agropesa.reports.application.ReportDocument.SectionBuilder;
import pe.agropesa.reports.application.ReportDocument.Tone;
import pe.agropesa.sales.application.SaleDtos.SaleDto;
import pe.agropesa.sales.application.SaleService;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.NotFoundException;
import pe.agropesa.shared.domain.RecordStatus;

/**
 * Builds the reports as {@link ReportDocument}. It is a read model: it consumes the published APIs of purchases,
 * sales, inventory, partners and company, and never changes data. Every text it produces is in Spanish because it
 * is shown to the end user.
 */
@Service
public class ReportService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final DateTimeFormatter LONG_DAY =
            DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", Locale.forLanguageTag("es-PE"));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter SHORT_DAY = DateTimeFormatter.ofPattern("dd/MM");
    private static final DecimalFormatSymbols SYMBOLS = DecimalFormatSymbols.getInstance(Locale.US);

    private final PurchaseService purchases;
    private final SaleService sales;
    private final InventoryService inventory;
    private final PartnerService partners;
    private final CompanyService companies;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service. */
    public ReportService(PurchaseService purchases, SaleService sales, InventoryService inventory,
                         PartnerService partners, CompanyService companies, CurrentUser currentUser, Clock clock) {
        this.purchases = purchases;
        this.sales = sales;
        this.inventory = inventory;
        this.partners = partners;
        this.companies = companies;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * Generates a report of the current company.
     *
     * @param type   report type
     * @param filter filters
     * @return the report
     */
    @Transactional(readOnly = true)
    public ReportDocument generate(ReportType type, ReportFilter filter) {
        return switch (type) {
            case FARMER_SETTLEMENT -> farmerSettlement(filter);
            case PURCHASES -> purchasesReport(filter);
            case SALES -> salesReport(filter);
            case FACTORY_SHRINKAGE -> factoryReport(filter);
            case RANKING -> ranking(filter);
            case SUMMARY -> summary(filter);
            case PURCHASE_RECEIPT -> throw new BusinessRuleException("INVALID_REPORT", "Usa el comprobante de una compra");
        };
    }

    // ================================================================ 1. Farmer settlement
    private ReportDocument farmerSettlement(ReportFilter filter) {
        if (filter.supplierId() == null) {
            throw new BusinessRuleException("SUPPLIER_REQUIRED", "Elige el agricultor para su liquidación");
        }
        UUID companyId = currentUser.companyId();
        PartnerInfo supplier = partners.info(companyId, filter.supplierId())
                .filter(p -> p.type() == PartnerType.SUPPLIER)
                .orElseThrow(() -> new NotFoundException("SUPPLIER", "el proveedor", filter.supplierId()));
        List<PurchaseDto> list = new ArrayList<>(purchases.search(companyId, filter.supplierId(), null, null, null,
                filter.range(), false));
        list.sort(Comparator.comparing(PurchaseDto::dateTime));
        String subtitle = "Agricultor: " + supplier.name()
                + (supplier.document() == null ? "" : " · Doc. " + supplier.document());
        return settlementDocument(ReportType.FARMER_SETTLEMENT, subtitle, filter.from(), filter.to(), list);
    }

    /**
     * Receipt of one purchase with every weighing (to print and hand to the farmer).
     *
     * @param purchaseId purchase
     * @return the receipt
     */
    @Transactional(readOnly = true)
    public ReportDocument purchaseReceipt(UUID purchaseId) {
        PurchaseDto purchase = purchases.get(purchaseId);
        String subtitle = "Compra N° " + purchase.number()
                + (purchase.supplier() == null ? "" : " · Agricultor: " + purchase.supplier().name());
        LocalDate day = purchase.dateTime().toLocalDate();
        return settlementDocument(ReportType.PURCHASE_RECEIPT, subtitle, day, day, List.of(purchase));
    }

    private ReportDocument settlementDocument(ReportType type, String subtitle, LocalDate from, LocalDate to,
                                              List<PurchaseDto> list) {
        List<Section> sections = new ArrayList<>();
        Map<String, BigDecimal[]> byGrade = new LinkedHashMap<>(); // kg, soles
        SectionBuilder detail = new SectionBuilder("Detalle a pagar por compra y calidad")
                .subtitle("Cada calidad tiene su propio precio: se multiplica por separado y luego se suma")
                .column("Fecha", DATE_TIME).column("Compra", INTEGER).column("Calidad", TEXT).column("Kilos", KG)
                .column("Precio por kg", PRICE).column("Cálculo", TEXT).column("Importe", SOLES);
        BigDecimal totalKg = BigDecimal.ZERO;
        BigDecimal totalSoles = BigDecimal.ZERO;
        int weighingCount = 0;
        for (PurchaseDto purchase : list) {
            String when = capitalize(LONG_DAY.format(purchase.dateTime())) + " a las " + TIME.format(purchase.dateTime());
            SectionBuilder purchaseTotal = new SectionBuilder("Total de la compra N° " + purchase.number())
                    .subtitle(when)
                    .column("Calidad", TEXT).column("Kilos", KG).column("Precio por kg", PRICE)
                    .column("Cálculo", TEXT).column("Importe", SOLES);
            List<String> addends = new ArrayList<>();
            BigDecimal purchaseKg = BigDecimal.ZERO;
            BigDecimal purchaseSoles = BigDecimal.ZERO;
            for (LineDto line : purchase.lines()) {
                String calculation = calculation(line.kilograms(), line.pricePerKg(), line.subtotal());
                SectionBuilder weighings = new SectionBuilder("Compra N° " + purchase.number() + " · " + line.grade())
                        .subtitle(when + " · Precio " + price(line.pricePerKg()) + " por kg")
                        .column("Pesa", INTEGER).column("Envase", TEXT).column("Cantidad", INTEGER).column("Kilos", KG);
                int containers = 0;
                for (WeighingDto weighing : line.weighings()) {
                    weighings.row(weighing.number(), weighing.containerType().label(), weighing.containerCount(),
                            weighing.kilograms());
                    containers += weighing.containerCount();
                }
                weighings.total("Suma de " + line.weighings().size() + (line.weighings().size() == 1 ? " pesa" : " pesas"),
                        null, containers, line.kilograms());
                weighings.summary("Kilos sumados", line.kilograms(), KG)
                        .summary("Precio por kg", line.pricePerKg(), PRICE)
                        .summary("Importe " + line.grade(), line.subtotal(), SOLES)
                        .summary("Cálculo", calculation, TEXT);
                sections.add(weighings.build());

                purchaseTotal.row(line.grade(), line.kilograms(), line.pricePerKg(), calculation, line.subtotal());
                detail.row(purchase.dateTime(), purchase.number(), line.grade(), line.kilograms(), line.pricePerKg(),
                        calculation, line.subtotal());
                addends.add(line.grade() + " " + soles(line.subtotal()));
                purchaseKg = purchaseKg.add(line.kilograms());
                purchaseSoles = purchaseSoles.add(line.subtotal());
                weighingCount += line.weighings().size();
                BigDecimal[] accumulated = byGrade.computeIfAbsent(line.grade(),
                        k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                accumulated[0] = accumulated[0].add(line.kilograms());
                accumulated[1] = accumulated[1].add(line.subtotal());
            }
            purchaseTotal.total("Total compra", purchaseKg, null, String.join(" + ", addends), purchaseSoles);
            purchaseTotal.summary("Total de la compra", purchaseSoles, SOLES);
            sections.add(purchaseTotal.build());
            totalKg = totalKg.add(purchaseKg);
            totalSoles = totalSoles.add(purchaseSoles);
        }

        if (list.size() > 1) {
            detail.total("Total a pagar", null, null, totalKg, null, null, totalSoles);
            sections.add(detail.build());

            SectionBuilder gradeSummary = new SectionBuilder("Resumen por calidad")
                    .subtitle("Suma de los importes de cada calidad en el periodo")
                    .column("Calidad", TEXT).column("Kilos", KG).column("Importe", SOLES);
            List<String> addends = new ArrayList<>();
            byGrade.forEach((grade, values) -> {
                gradeSummary.row(grade, values[0], values[1]);
                addends.add(grade + " " + soles(values[1]));
            });
            gradeSummary.total("Total a pagar", totalKg, totalSoles);
            gradeSummary.summary("Suma", String.join(" + ", addends) + " = " + soles(totalSoles), TEXT);
            sections.add(gradeSummary.build());
        }

        List<Indicator> indicators = new ArrayList<>();
        indicators.add(new Indicator("Total a pagar", totalSoles, SOLES, null, Tone.PRIMARY));
        indicators.add(new Indicator("Kilos totales", totalKg, KG,
                list.size() + (list.size() == 1 ? " compra" : " compras"), Tone.ACCENT));
        byGrade.forEach((grade, values) -> indicators.add(new Indicator(grade, values[0], KG, soles(values[1]),
                Tone.NEUTRAL)));
        indicators.add(new Indicator("Pesas registradas", weighingCount, INTEGER, null, Tone.NEUTRAL));
        List<String> notes = list.isEmpty() ? List.of("No hay compras en el periodo elegido.")
                : List.of("Pesos netos en kilogramos.",
                "Cómo se calcula: se suman los kilos de todas las pesas de cada calidad, esos kilos se multiplican por el "
                        + "precio por kg de esa calidad y al final se suman los importes de todas las calidades.");
        return document(type, subtitle, from, to, indicators, sections, notes);
    }

    // ================================================================ 2. Purchases
    private ReportDocument purchasesReport(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        List<PurchaseDto> list = new ArrayList<>(purchases.search(companyId, filter.supplierId(), null,
                filter.gradeId(), filter.containerType(), filter.range(), false));
        list.sort(Comparator.comparing(PurchaseDto::dateTime));
        ContainerType container = filter.containerType();
        SectionBuilder detail = new SectionBuilder("Detalle de compras")
                .column("Fecha", DATE_TIME).column("N°", INTEGER).column("Agricultor", TEXT).column("Calidad", TEXT)
                .column("Pesas", INTEGER).column("Jabas", INTEGER).column("Cajas", INTEGER).column("Kilos", KG)
                .column("Precio", PRICE).column("Importe", SOLES);
        Map<String, BigDecimal[]> bySupplier = new LinkedHashMap<>();
        Map<String, BigDecimal> kgByGrade = new LinkedHashMap<>();
        BigDecimal totalKg = BigDecimal.ZERO;
        BigDecimal totalSoles = BigDecimal.ZERO;
        int weighingCount = 0;
        int crates = 0;
        int boxes = 0;
        for (PurchaseDto purchase : list) {
            for (LineDto line : purchase.lines()) {
                if (filter.gradeId() != null && !line.gradeId().equals(filter.gradeId())) {
                    continue;
                }
                BigDecimal lineKg = container == null ? line.kilograms()
                        : container == ContainerType.CRATE ? line.crateKilograms() : line.boxKilograms();
                if (lineKg.signum() == 0) {
                    continue;
                }
                BigDecimal amount = container == null ? line.subtotal()
                        : lineKg.multiply(line.pricePerKg()).setScale(2, RoundingMode.HALF_UP);
                int lineWeighings = (int) line.weighings().stream()
                        .filter(w -> container == null || w.containerType() == container).count();
                int lineCrates = container == ContainerType.BOX ? 0 : line.crates();
                int lineBoxes = container == ContainerType.CRATE ? 0 : line.boxes();
                String supplier = name(purchase.supplier());
                detail.row(purchase.dateTime(), purchase.number(), supplier, line.grade(), lineWeighings, lineCrates,
                        lineBoxes, lineKg, line.pricePerKg(), amount);
                totalKg = totalKg.add(lineKg);
                totalSoles = totalSoles.add(amount);
                weighingCount += lineWeighings;
                crates += lineCrates;
                boxes += lineBoxes;
                kgByGrade.merge(line.grade(), lineKg, BigDecimal::add);
                BigDecimal[] accumulated = bySupplier.computeIfAbsent(supplier, k -> zeros(3));
                accumulated[0] = accumulated[0].add(lineKg);
                accumulated[1] = accumulated[1].add(amount);
            }
            BigDecimal[] accumulated = bySupplier.get(name(purchase.supplier()));
            if (accumulated != null) {
                accumulated[2] = accumulated[2].add(BigDecimal.ONE);
            }
        }
        detail.total("Total", null, null, null, weighingCount, crates, boxes, totalKg, divide(totalSoles, totalKg, 4),
                totalSoles);
        SectionBuilder perSupplier = new SectionBuilder("Por agricultor")
                .column("Agricultor", TEXT).column("Compras", INTEGER).column("Kilos", KG)
                .column("Precio promedio", PRICE).column("Importe", SOLES);
        bySupplier.entrySet().stream().sorted((x, y) -> y.getValue()[0].compareTo(x.getValue()[0]))
                .forEach(e -> perSupplier.row(e.getKey(), e.getValue()[2].intValue(), e.getValue()[0],
                        divide(e.getValue()[1], e.getValue()[0], 4), e.getValue()[1]));
        perSupplier.total("Total", list.size(), totalKg, divide(totalSoles, totalKg, 4), totalSoles);

        List<Indicator> indicators = new ArrayList<>();
        indicators.add(new Indicator("Total comprado", totalSoles, SOLES, null, Tone.PRIMARY));
        indicators.add(new Indicator("Kilos", totalKg, KG, list.size() + " compras", Tone.ACCENT));
        indicators.add(new Indicator("Precio promedio", divide(totalSoles, totalKg, 4), PRICE, "por kg", Tone.NEUTRAL));
        BigDecimal allKg = totalKg;
        kgByGrade.forEach((grade, kg) -> indicators.add(new Indicator(grade, kg, KG,
                percentage(kg, allKg) + "% del total", Tone.NEUTRAL)));
        return document(ReportType.PURCHASES, filtersText(filter), filter.from(), filter.to(), indicators,
                List.of(detail.build(), perSupplier.build()),
                container == null ? List.of()
                        : List.of("Solo se cuentan las pesas en " + (container == ContainerType.CRATE ? "jaba." : "caja.")));
    }

    // ================================================================ 3. Sales to buyers
    private ReportDocument salesReport(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        List<SaleDto> list = new ArrayList<>(sales.search(companyId, DestinationType.BUYER, filter.buyerId(), null,
                filter.gradeId(), filter.range(), false));
        list.sort(Comparator.comparing(SaleDto::dateTime));
        SectionBuilder detail = new SectionBuilder("Detalle de ventas")
                .column("Fecha", DATE_TIME).column("N°", INTEGER).column("Comprador", TEXT).column("Calidad", TEXT)
                .column("Kilos", KG).column("Precio", PRICE).column("Total", SOLES);
        Map<String, BigDecimal[]> byBuyer = new LinkedHashMap<>();
        BigDecimal totalKg = BigDecimal.ZERO;
        BigDecimal totalSoles = BigDecimal.ZERO;
        for (SaleDto sale : list) {
            String buyer = sale.customer() == null ? "—" : sale.customer().name();
            detail.row(sale.dateTime(), sale.number(), buyer, sale.grade(), sale.kilograms(), sale.pricePerKg(),
                    sale.totalAmount());
            totalKg = totalKg.add(sale.kilograms());
            totalSoles = totalSoles.add(sale.totalAmount());
            BigDecimal[] accumulated = byBuyer.computeIfAbsent(buyer, k -> zeros(3));
            accumulated[0] = accumulated[0].add(sale.kilograms());
            accumulated[1] = accumulated[1].add(sale.totalAmount());
            accumulated[2] = accumulated[2].add(BigDecimal.ONE);
        }
        detail.total("Total", null, null, null, totalKg, divide(totalSoles, totalKg, 4), totalSoles);
        SectionBuilder perBuyer = new SectionBuilder("Por comprador")
                .column("Comprador", TEXT).column("Ventas", INTEGER).column("Kilos", KG)
                .column("Precio promedio", PRICE).column("Total", SOLES);
        byBuyer.entrySet().stream().sorted((x, y) -> y.getValue()[1].compareTo(x.getValue()[1]))
                .forEach(e -> perBuyer.row(e.getKey(), e.getValue()[2].intValue(), e.getValue()[0],
                        divide(e.getValue()[1], e.getValue()[0], 4), e.getValue()[1]));
        perBuyer.total("Total", list.size(), totalKg, divide(totalSoles, totalKg, 4), totalSoles);
        List<Indicator> indicators = List.of(
                new Indicator("Total vendido", totalSoles, SOLES, null, Tone.PRIMARY),
                new Indicator("Kilos vendidos", totalKg, KG, list.size() + " ventas", Tone.ACCENT),
                new Indicator("Precio promedio", divide(totalSoles, totalKg, 4), PRICE, "por kg", Tone.NEUTRAL),
                new Indicator("Compradores", byBuyer.size(), INTEGER, null, Tone.NEUTRAL));
        return document(ReportType.SALES, filtersText(filter), filter.from(), filter.to(), indicators,
                List.of(detail.build(), perBuyer.build()), List.of());
    }

    // ================================================================ 4. Factory and shrinkage
    private ReportDocument factoryReport(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        List<SaleDto> list = new ArrayList<>(sales.search(companyId, DestinationType.FACTORY, filter.buyerId(), null,
                filter.gradeId(), filter.range(), false));
        list.sort(Comparator.comparing(SaleDto::dateTime));
        SectionBuilder detail = new SectionBuilder("Ventas a fábrica: almacenado vs vendido")
                .column("Fecha venta", DATE_TIME).column("N°", INTEGER).column("Fábrica", TEXT).column("Lotes", INTEGER)
                .column("Primer recojo", DATE).column("Días", DAYS).column("Kg almacenados", KG)
                .column("Kg vendidos", KG).column("Merma kg", KG).column("Merma %", PERCENTAGE)
                .column("Precio", PRICE).column("Total", SOLES);
        BigDecimal stored = BigDecimal.ZERO;
        BigDecimal sold = BigDecimal.ZERO;
        BigDecimal totalSoles = BigDecimal.ZERO;
        BigDecimal weightedDays = BigDecimal.ZERO;
        for (SaleDto sale : list) {
            LocalDate firstPickup = sale.lots().stream().map(lot -> lot.purchaseDate().toLocalDate())
                    .min(LocalDate::compareTo).orElse(null);
            detail.row(sale.dateTime(), sale.number(), sale.customer() == null ? "—" : sale.customer().name(),
                    sale.lots().size(), firstPickup, sale.daysSinceFirstPickup(), sale.lotKilograms(),
                    sale.kilograms(), sale.shrinkageKilograms(), sale.shrinkagePercentage(), sale.pricePerKg(),
                    sale.totalAmount());
            stored = stored.add(sale.lotKilograms());
            sold = sold.add(sale.kilograms());
            totalSoles = totalSoles.add(sale.totalAmount());
            weightedDays = weightedDays.add(sale.averageDaysInStock().multiply(sale.lotKilograms()));
        }
        BigDecimal shrinkage = stored.subtract(sold);
        BigDecimal shrinkagePct = stored.signum() == 0 ? BigDecimal.ZERO
                : shrinkage.multiply(HUNDRED).divide(stored, 2, RoundingMode.HALF_UP);
        BigDecimal averageDays = stored.signum() == 0 ? BigDecimal.ZERO
                : weightedDays.divide(stored, 1, RoundingMode.HALF_UP);
        detail.total("Total", null, null, null, null, averageDays, stored, sold, shrinkage, shrinkagePct,
                divide(totalSoles, sold, 4), totalSoles);

        List<ShrinkageDto> manual = inventory.shrinkages(companyId, filter.range()).stream()
                .filter(s -> s.status() == RecordStatus.REGISTERED).toList();
        SectionBuilder manualSection = new SectionBuilder("Mermas registradas a mano")
                .column("Fecha", DATE_TIME).column("Calidad", TEXT).column("Motivo", TEXT).column("Kilos", KG);
        BigDecimal manualKg = BigDecimal.ZERO;
        for (ShrinkageDto record : manual) {
            manualSection.row(record.dateTime(), record.grade(), record.reason(), record.kilograms());
            manualKg = manualKg.add(record.kilograms());
        }
        manualSection.total("Total", null, null, manualKg);

        List<Indicator> indicators = List.of(
                new Indicator("Merma en fábrica", shrinkage, KG, shrinkagePct + "% de lo almacenado",
                        shrinkage.signum() > 0 ? Tone.NEGATIVE : Tone.POSITIVE),
                new Indicator("Kg almacenados", stored, KG, list.size() + " ventas a fábrica", Tone.ACCENT),
                new Indicator("Kg vendidos", sold, KG, null, Tone.NEUTRAL),
                new Indicator("Días promedio en almacén", averageDays, DAYS, "ponderado por kilos", Tone.NEUTRAL),
                new Indicator("Ingresos por fábrica", totalSoles, SOLES, null, Tone.PRIMARY),
                new Indicator("Merma manual", manualKg, KG, manual.size() + " registros", Tone.NEUTRAL));
        List<Section> sections = new ArrayList<>(List.of(detail.build()));
        if (!manual.isEmpty()) {
            sections.add(manualSection.build());
        }
        return document(ReportType.FACTORY_SHRINKAGE, filtersText(filter), filter.from(), filter.to(), indicators,
                sections, List.of("Merma = kilos comprados de los lotes vendidos − kilos que pesó la fábrica. Mientras "
                        + "más días pasan entre el recojo y la venta, más peso pierde la pasa."));
    }

    // ================================================================ 5. Ranking
    private ReportDocument ranking(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        DateRange range = filter.range();
        List<PurchaseDto> purchaseList = purchases.search(companyId, null, null, null, null, range, false);
        record Totals(String name, int[] count, BigDecimal[] values) {
        }
        Map<UUID, Totals> bySupplier = new LinkedHashMap<>();
        for (PurchaseDto purchase : purchaseList) {
            if (purchase.supplier() == null) {
                continue;
            }
            Totals totals = bySupplier.computeIfAbsent(purchase.supplier().id(),
                    k -> new Totals(purchase.supplier().name(), new int[1], zeros(3)));
            totals.count()[0]++;
            totals.values()[0] = totals.values()[0].add(purchase.totalKilograms());
            totals.values()[1] = totals.values()[1].add(purchase.totalAmount());
            totals.values()[2] = totals.values()[2].add(purchase.lines().stream()
                    .filter(line -> !line.factoryDestination()).map(LineDto::kilograms)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
        }
        List<Totals> sorted = bySupplier.values().stream()
                .sorted((x, y) -> y.values()[0].compareTo(x.values()[0])).toList();
        SectionBuilder suppliersSection = new SectionBuilder("Agricultores (por kilos entregados)")
                .column("#", INTEGER).column("Agricultor", TEXT).column("Compras", INTEGER).column("Kilos", KG)
                .column("Kg Primera", KG).column("% Primera", PERCENTAGE).column("Pagado", SOLES)
                .column("Precio promedio", PRICE);
        int position = 1;
        for (Totals totals : sorted) {
            BigDecimal[] v = totals.values();
            suppliersSection.row(position++, totals.name(), totals.count()[0], v[0], v[2], percentage(v[2], v[0]), v[1],
                    divide(v[1], v[0], 4));
        }
        Totals bestQuality = sorted.stream().filter(t -> t.values()[0].compareTo(BigDecimal.valueOf(100)) >= 0)
                .max(Comparator.comparing(t -> percentage(t.values()[2], t.values()[0]))).orElse(null);

        Function<DestinationType, SectionBuilder> salesRanking = destination -> {
            List<SaleDto> saleList = sales.search(companyId, destination, null, null, null, range, false);
            Map<String, BigDecimal[]> byCustomer = new LinkedHashMap<>();
            for (SaleDto sale : saleList) {
                BigDecimal[] accumulated = byCustomer.computeIfAbsent(
                        sale.customer() == null ? "—" : sale.customer().name(), k -> zeros(4));
                accumulated[0] = accumulated[0].add(BigDecimal.ONE);
                accumulated[1] = accumulated[1].add(sale.kilograms());
                accumulated[2] = accumulated[2].add(sale.totalAmount());
                accumulated[3] = accumulated[3].add(sale.shrinkageKilograms());
            }
            boolean factory = destination == DestinationType.FACTORY;
            SectionBuilder section = new SectionBuilder(factory ? "Fábricas (por soles recibidos)"
                    : "Compradores (por soles recibidos)")
                    .column("#", INTEGER).column(factory ? "Fábrica" : "Comprador", TEXT).column("Ventas", INTEGER)
                    .column("Kilos", KG).column("Recibido", SOLES).column("Precio promedio", PRICE);
            if (factory) {
                section.column("Merma kg", KG);
            }
            int rank = 1;
            for (var entry : byCustomer.entrySet().stream()
                    .sorted((x, y) -> y.getValue()[2].compareTo(x.getValue()[2])).toList()) {
                BigDecimal[] v = entry.getValue();
                if (factory) {
                    section.row(rank++, entry.getKey(), v[0].intValue(), v[1], v[2], divide(v[2], v[1], 4), v[3]);
                } else {
                    section.row(rank++, entry.getKey(), v[0].intValue(), v[1], v[2], divide(v[2], v[1], 4));
                }
            }
            return section;
        };
        SectionBuilder buyersSection = salesRanking.apply(DestinationType.BUYER);
        SectionBuilder factoriesSection = salesRanking.apply(DestinationType.FACTORY);

        List<Indicator> indicators = new ArrayList<>();
        if (!sorted.isEmpty()) {
            Totals top = sorted.get(0);
            indicators.add(new Indicator("Mejor agricultor (kilos)", top.name(), TEXT,
                    top.values()[0].setScale(2, RoundingMode.HALF_UP) + " kg en " + top.count()[0] + " compras",
                    Tone.PRIMARY));
            Totals mostPaid = sorted.stream().max(Comparator.comparing(t -> t.values()[1])).orElseThrow();
            indicators.add(new Indicator("Mayor pago", mostPaid.name(), TEXT,
                    "S/ " + mostPaid.values()[1].setScale(2, RoundingMode.HALF_UP), Tone.ACCENT));
        }
        if (bestQuality != null) {
            indicators.add(new Indicator("Mejor fruta (% Primera)", bestQuality.name(), TEXT,
                    percentage(bestQuality.values()[2], bestQuality.values()[0]) + "% de Primera", Tone.POSITIVE));
        }
        indicators.add(new Indicator("Agricultores con compras", sorted.size(), INTEGER, null, Tone.NEUTRAL));
        List<Section> sections = new ArrayList<>(List.of(suppliersSection.build()));
        if (buyersSection.rowCount() > 0) {
            sections.add(buyersSection.build());
        }
        if (factoriesSection.rowCount() > 0) {
            sections.add(factoriesSection.build());
        }
        return document(ReportType.RANKING, "Periodo elegido", filter.from(), filter.to(), indicators, sections,
                List.of("% Primera = kilos de calidades que no van a fábrica ÷ kilos totales entregados. Para "
                        + "'mejor fruta' solo cuentan agricultores con al menos 100 kg."));
    }

    // ================================================================ 6. Business summary
    private ReportDocument summary(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        List<PurchaseDto> purchaseList = purchases.search(companyId, null, null, null, null, filter.range(), false);
        List<SaleDto> saleList = sales.search(companyId, null, null, null, null, filter.range(), false);
        List<ShrinkageDto> shrinkageList = inventory.shrinkages(companyId, filter.range()).stream()
                .filter(s -> s.status() == RecordStatus.REGISTERED).toList();
        // week (Monday) -> [kg bought, soles bought, kg sold, soles sold, kg factory, soles factory, shrinkage kg]
        Map<LocalDate, BigDecimal[]> weeks = new LinkedHashMap<>();
        for (LocalDate monday = monday(filter.from()); !monday.isAfter(filter.to()); monday = monday.plusWeeks(1)) {
            weeks.put(monday, zeros(7));
        }
        for (PurchaseDto purchase : purchaseList) {
            BigDecimal[] week = weeks.get(monday(purchase.dateTime().toLocalDate()));
            week[0] = week[0].add(purchase.totalKilograms());
            week[1] = week[1].add(purchase.totalAmount());
        }
        for (SaleDto sale : saleList) {
            BigDecimal[] week = weeks.get(monday(sale.dateTime().toLocalDate()));
            int index = sale.destination() == DestinationType.FACTORY ? 4 : 2;
            week[index] = week[index].add(sale.kilograms());
            week[index + 1] = week[index + 1].add(sale.totalAmount());
            week[6] = week[6].add(sale.shrinkageKilograms().max(BigDecimal.ZERO));
        }
        for (ShrinkageDto record : shrinkageList) {
            BigDecimal[] week = weeks.get(monday(record.dateTime().toLocalDate()));
            week[6] = week[6].add(record.kilograms());
        }
        SectionBuilder weekly = new SectionBuilder("Semana a semana")
                .column("Semana", TEXT).column("Kg comprados", KG).column("Compras", SOLES).column("Kg vendidos", KG)
                .column("Ventas", SOLES).column("Kg a fábrica", KG).column("Fábrica", SOLES).column("Merma kg", KG)
                .column("Resultado", SOLES);
        BigDecimal[] totals = zeros(7);
        for (var entry : weeks.entrySet()) {
            BigDecimal[] w = entry.getValue();
            LocalDate end = entry.getKey().plusDays(6);
            weekly.row(SHORT_DAY.format(entry.getKey().isBefore(filter.from()) ? filter.from() : entry.getKey())
                            + " – " + SHORT_DAY.format(end.isAfter(filter.to()) ? filter.to() : end),
                    w[0], w[1], w[2], w[3], w[4], w[5], w[6], w[3].add(w[5]).subtract(w[1]));
            for (int i = 0; i < 7; i++) {
                totals[i] = totals[i].add(w[i]);
            }
        }
        BigDecimal income = totals[3].add(totals[5]);
        BigDecimal result = income.subtract(totals[1]);
        weekly.total("Total", totals[0], totals[1], totals[2], totals[3], totals[4], totals[5], totals[6], result);

        BigDecimal averageCost = divide(totals[1], totals[0], 4);
        BigDecimal kgOut = totals[2].add(totals[4]).add(totals[6]);
        BigDecimal margin = income.subtract(averageCost.multiply(kgOut)).setScale(2, RoundingMode.HALF_UP);
        List<Indicator> indicators = List.of(
                new Indicator("Ingresos (ventas + fábrica)", income, SOLES, null, Tone.POSITIVE),
                new Indicator("Pagado en compras", totals[1], SOLES,
                        totals[0].setScale(2, RoundingMode.HALF_UP) + " kg", Tone.ACCENT),
                new Indicator("Resultado de caja", result, SOLES, "ingresos − compras",
                        result.signum() >= 0 ? Tone.PRIMARY : Tone.NEGATIVE),
                new Indicator("Margen estimado", margin, SOLES, "ingresos − costo de lo que salió",
                        margin.signum() >= 0 ? Tone.POSITIVE : Tone.NEGATIVE),
                new Indicator("Merma total", totals[6], KG, percentage(totals[6], totals[0]) + "% de lo comprado",
                        Tone.NEGATIVE),
                new Indicator("Costo promedio", averageCost, PRICE, "por kg comprado", Tone.NEUTRAL));
        return document(ReportType.SUMMARY, "Compras, ventas, fábrica y merma", filter.from(), filter.to(),
                indicators, List.of(weekly.build()),
                List.of("Resultado de caja = lo cobrado − lo pagado en el periodo (no considera el inventario que quedó).",
                        "Margen estimado = ingresos − (costo promedio por kg × kilos que salieron, incluida la merma)."));
    }

    // ================================================================ helpers
    private ReportDocument document(ReportType type, String subtitle, LocalDate from, LocalDate to,
                                    List<Indicator> indicators, List<Section> sections, List<String> notes) {
        AccountDtos.Letterhead letterhead = companies.letterhead(currentUser.companyId());
        return new ReportDocument(type, type.title(), subtitle, from, to, LocalDateTime.now(clock),
                new Letterhead(letterhead.name(), letterhead.ruc(), letterhead.phone(), letterhead.address(),
                        letterhead.logo()),
                indicators, sections, notes);
    }

    private String filtersText(ReportFilter filter) {
        UUID companyId = currentUser.companyId();
        List<String> parts = new ArrayList<>();
        if (filter.supplierId() != null) {
            partners.info(companyId, filter.supplierId()).ifPresent(p -> parts.add("Agricultor: " + p.name()));
        }
        if (filter.buyerId() != null) {
            partners.info(companyId, filter.buyerId()).ifPresent(p -> parts.add(p.type().label() + ": " + p.name()));
        }
        if (filter.containerType() != null) {
            parts.add("Solo " + (filter.containerType() == ContainerType.CRATE ? "jabas" : "cajas"));
        }
        return parts.isEmpty() ? "Todos los registros del periodo" : String.join(" · ", parts);
    }

    private static String calculation(BigDecimal kilograms, BigDecimal pricePerKg, BigDecimal amount) {
        return new DecimalFormat("#,##0.00", SYMBOLS).format(kilograms) + " kg × " + price(pricePerKg) + " = "
                + soles(amount);
    }

    private static String soles(BigDecimal amount) {
        return "S/ " + new DecimalFormat("#,##0.00", SYMBOLS).format(amount);
    }

    private static String price(BigDecimal value) {
        return "S/ " + new DecimalFormat("#,##0.00##", SYMBOLS).format(value);
    }

    private static String name(SupplierDto supplier) {
        return supplier == null ? "—" : supplier.name();
    }

    /** @return {@code a ÷ b} with the given scale, or 0 when {@code b} is 0 */
    static BigDecimal divide(BigDecimal a, BigDecimal b, int scale) {
        return b == null || b.signum() == 0 ? BigDecimal.ZERO.setScale(scale) : a.divide(b, scale, RoundingMode.HALF_UP);
    }

    /** @return {@code part × 100 ÷ total} with 2 decimals, or 0 when {@code total} is 0 */
    static BigDecimal percentage(BigDecimal part, BigDecimal total) {
        return total == null || total.signum() == 0 ? BigDecimal.ZERO.setScale(2)
                : part.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP);
    }

    private static LocalDate monday(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static BigDecimal[] zeros(int size) {
        BigDecimal[] values = new BigDecimal[size];
        Arrays.fill(values, BigDecimal.ZERO);
        return values;
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
