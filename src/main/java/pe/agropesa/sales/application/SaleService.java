package pe.agropesa.sales.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.sales.application.SaleDtos.FactoryComparisonDto;
import pe.agropesa.sales.application.SaleDtos.LotDto;
import pe.agropesa.sales.application.SaleDtos.PartyDto;
import pe.agropesa.sales.application.SaleDtos.PendingFactoryFruitDto;
import pe.agropesa.sales.application.SaleDtos.PendingLotDto;
import pe.agropesa.sales.application.SaleDtos.SaleCommand;
import pe.agropesa.sales.application.SaleDtos.SaleDto;
import pe.agropesa.sales.application.SaleDtos.SaleWeighingCommand;
import pe.agropesa.sales.application.SaleDtos.WeighingDto;
import pe.agropesa.sales.application.SalePorts.CustomerRef;
import pe.agropesa.sales.application.SalePorts.GradeInfo;
import pe.agropesa.sales.application.SalePorts.PurchaseLot;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.sales.domain.Sale;
import pe.agropesa.sales.domain.SaleRepository;
import pe.agropesa.sales.domain.SaleRepository.Filter;
import pe.agropesa.sales.domain.SaleWeighing;
import pe.agropesa.sales.domain.SettledLot;
import pe.agropesa.sales.domain.SoldGrade;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.application.PageResult;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.NotFoundException;
import pe.agropesa.shared.domain.PricePerKg;

/** Use cases of sales to buyers and sales to factories (lot settlement and shrinkage). */
@Service
public class SaleService {

    private final SaleRepository repository;
    private final SalePorts.Customers customers;
    private final SalePorts.Catalog catalog;
    private final SalePorts.PurchaseLots purchaseLots;
    private final SalePorts.Stock stock;
    private final CurrentUser currentUser;
    private final Clock clock;
    private final boolean allowNegativeStock;

    /** Creates the service with its ports. */
    public SaleService(SaleRepository repository, SalePorts.Customers customers, SalePorts.Catalog catalog,
                       SalePorts.PurchaseLots purchaseLots, SalePorts.Stock stock, CurrentUser currentUser,
                       Clock clock, @Value("${app.inventory.allow-negative-stock:false}") boolean allowNegativeStock) {
        this.repository = repository;
        this.customers = customers;
        this.catalog = catalog;
        this.purchaseLots = purchaseLots;
        this.stock = stock;
        this.currentUser = currentUser;
        this.clock = clock;
        this.allowNegativeStock = allowNegativeStock;
    }

    /** @return the new sale */
    @Transactional
    public SaleDto register(DestinationType destination, SaleCommand command) {
        UUID companyId = currentUser.companyId();
        LocalDateTime dateTime = resolveDateTime(command, LocalDateTime.now(clock));
        Prepared prepared = prepare(companyId, destination, command, dateTime, null, null);
        Sale sale = Sale.register(companyId, repository.nextNumber(companyId), prepared.customer().id(), destination,
                prepared.productId(), prepared.grade(), prepared.price(), prepared.kilograms(), prepared.weighings(),
                prepared.lots(), prepared.carryover(), command.notes(), dateTime);
        checkStock(companyId, sale, null);
        repository.save(sale);
        return toDto(sale, prepared.customer(), true);
    }

    /** @return the corrected sale (same number; same date and time unless dateTime is sent) */
    @Transactional
    public SaleDto correct(DestinationType destination, UUID id, SaleCommand command) {
        UUID companyId = currentUser.companyId();
        Sale sale = load(companyId, destination, id);
        checkCarryoverNotUsed(companyId, sale);
        if (command.productId() != null && !command.productId().equals(sale.productId())) {
            throw new BusinessRuleException("PRODUCT_NOT_EDITABLE", "No se puede cambiar el producto de una venta");
        }
        Kilograms previousKilograms = sale.kilograms();
        LocalDateTime dateTime = resolveDateTime(command, sale.soldAt());
        Prepared prepared = prepare(companyId, destination, command, dateTime, sale.productId(), sale);
        sale.correct(prepared.customer().id(), destination, prepared.grade(), dateTime, prepared.price(), prepared.kilograms(),
                prepared.weighings(), prepared.lots(), prepared.carryover(), command.notes());
        checkStock(companyId, sale, previousKilograms);
        repository.save(sale);
        return toDto(sale, prepared.customer(), true);
    }

    /** @return the cancelled sale; its lots become pending again (and its carry-over disappears) */
    @Transactional
    public SaleDto cancel(DestinationType destination, UUID id, String reason) {
        UUID companyId = currentUser.companyId();
        Sale sale = load(companyId, destination, id);
        checkCarryoverNotUsed(companyId, sale);
        sale.cancel(reason, LocalDateTime.now(clock));
        repository.save(sale);
        return toDto(sale, customers.customer(companyId, sale.customerId()).orElse(null), false);
    }

    /** @return one sale */
    @Transactional(readOnly = true)
    public SaleDto get(DestinationType destination, UUID id) {
        UUID companyId = currentUser.companyId();
        Sale sale = load(companyId, destination, id);
        return toDto(sale, customers.customer(companyId, sale.customerId()).orElse(null),
                !sale.isCancelled() && usedCarryovers(companyId, List.of(sale)).isEmpty());
    }

    /** @return one page of sales, newest first */
    @Transactional(readOnly = true)
    public PageResult<SaleDto> list(DestinationType destination, UUID customerId, UUID gradeId, DateRange range,
                                    boolean includeCancelled, int page, int size) {
        Guard.check(page >= 0 && size >= 1 && size <= 200, "INVALID_PAGINATION", "Paginación inválida");
        List<SaleDto> all = search(currentUser.companyId(), destination, customerId, null, gradeId, range,
                includeCancelled);
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageResult<>(all.subList(from, to), page, size, all.size(), (int) Math.ceil(all.size() / (double) size));
    }

    /** Full query for reports and the dashboard, newest first. */
    @Transactional(readOnly = true)
    public List<SaleDto> search(UUID companyId, DestinationType destination, UUID customerId, UUID productId,
                                UUID gradeId, DateRange range, boolean includeCancelled) {
        DateRange dates = range == null ? new DateRange(null, null) : range;
        List<Sale> sales = repository.search(companyId, new Filter(customerId, destination, productId, gradeId,
                dates.start(), dates.endExclusive(), includeCancelled));
        Map<UUID, CustomerRef> customerMap = customers.customers(companyId,
                sales.stream().map(Sale::customerId).collect(Collectors.toSet()));
        Set<UUID> used = usedCarryovers(companyId, sales);
        return sales.stream().sorted(Comparator.comparing(Sale::soldAt).reversed())
                .map(sale -> toDto(sale, customerMap.get(sale.customerId()),
                        !sale.isCancelled() && !used.contains(sale.id()))).toList();
    }

    /**
     * "Pending factory fruit" screen.
     *
     * @param productId product, or {@code null} for the default one
     * @param gradeId   factory grade, or {@code null} for all
     * @return pending lots with their totals
     */
    @Transactional(readOnly = true)
    public PendingFactoryFruitDto pendingFactoryFruit(UUID productId, UUID gradeId) {
        UUID companyId = currentUser.companyId();
        LocalDateTime now = LocalDateTime.now(clock);
        List<PendingLotDto> lots = pending(companyId, productId, gradeId, null).stream()
                .map(lot -> new PendingLotDto(lot.purchaseLineId(), lot.purchaseId(), lot.purchaseNumber(),
                        lot.purchaseDate(), new PartyDto(lot.supplierId(), lot.supplier(), null), lot.gradeId(),
                        lot.grade(), lot.kilograms(), lot.pricePerKg(), lot.cost(),
                        ChronoUnit.DAYS.between(lot.purchaseDate().toLocalDate(), now.toLocalDate()), lot.carryOver()))
                .toList();
        BigDecimal kilograms = lots.stream().map(PendingLotDto::kilograms).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cost = lots.stream().map(PendingLotDto::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDateTime first = lots.stream().map(PendingLotDto::purchaseDate).min(LocalDateTime::compareTo).orElse(null);
        return new PendingFactoryFruitDto(lots, kilograms, cost, first,
                first == null ? 0 : ChronoUnit.DAYS.between(first.toLocalDate(), now.toLocalDate()));
    }

    /**
     * Calculates the comparison (stored vs sold, shrinkage, days) without saving anything.
     *
     * @return the comparison
     */
    @Transactional(readOnly = true)
    public FactoryComparisonDto compare(SaleCommand command) {
        UUID companyId = currentUser.companyId();
        LocalDateTime dateTime = resolveDateTime(command, LocalDateTime.now(clock));
        Prepared prepared = prepare(companyId, DestinationType.FACTORY, command, dateTime, null, null);
        Sale simulated = Sale.register(companyId, 1, prepared.customer().id(), DestinationType.FACTORY,
                prepared.productId(), prepared.grade(), prepared.price(), prepared.kilograms(), prepared.weighings(),
                prepared.lots(), prepared.carryover(), null, dateTime);
        BigDecimal cost = prepared.lotCost();
        BigDecimal amount = simulated.totalAmount().amount();
        return new FactoryComparisonDto(simulated.lotKilograms().value(), simulated.kilograms().value(),
                simulated.carriedOverKilograms().value(),
                simulated.shrinkageKilograms(), simulated.shrinkagePercentage(), cost, amount, amount.subtract(cost),
                simulated.averageDaysInStock(), simulated.daysSinceFirstPickup(), simulated.lots().size());
    }

    /**
     * Date and time of a sale: the requested one (seconds kept, nanos dropped) or the fallback.
     *
     * @throws BusinessRuleException FUTURE_DATE when the requested date is in the future
     */
    private LocalDateTime resolveDateTime(SaleCommand command, LocalDateTime fallback) {
        LocalDateTime requested = command == null ? null : command.dateTime();
        if (requested == null) {
            return fallback.withNano(0);
        }
        if (requested.isAfter(LocalDateTime.now(clock).plusMinutes(1))) {
            throw new BusinessRuleException("FUTURE_DATE", "La fecha y hora de la venta no puede ser futura");
        }
        return requested.withNano(0);
    }

    private record Prepared(CustomerRef customer, UUID productId, SoldGrade grade, PricePerKg price,
                            Kilograms kilograms, List<SaleWeighing> weighings, List<SettledLot> lots,
                            Sale.Carryover carryover, BigDecimal lotCost) {
    }

    private Prepared prepare(UUID companyId, DestinationType destination, SaleCommand command, LocalDateTime saleDate,
                             UUID fixedProductId, Sale existing) {
        Guard.notNull(command, "venta");
        CustomerRef customer = customers.customer(companyId, Guard.notNull(command.customerId(), "comprador"))
                .filter(c -> c.type() == destination)
                .orElseThrow(() -> destination == DestinationType.FACTORY
                        ? new NotFoundException("FACTORY", "la fábrica", command.customerId())
                        : new NotFoundException("BUYER", "el comprador", command.customerId()));
        boolean sameCustomer = existing != null && existing.customerId().equals(customer.id());
        Guard.check(customer.active() || sameCustomer, "INACTIVE_CUSTOMER", customer.name() + " está dado de baja");

        UUID productId = fixedProductId != null ? fixedProductId : resolveProduct(companyId, command.productId());
        GradeInfo grade = catalog.grade(companyId, Guard.notNull(command.gradeId(), "calidad"))
                .orElseThrow(() -> new NotFoundException("GRADE", "la calidad", command.gradeId()));
        Guard.check(grade.productId().equals(productId), "GRADE_OF_OTHER_PRODUCT",
                "La calidad no pertenece al producto");
        boolean sameGrade = existing != null && existing.grade().id().equals(grade.id());
        Guard.check(grade.active() || sameGrade, "INACTIVE_GRADE", "La calidad " + grade.name() + " está desactivada");

        List<SaleWeighing> weighings = new ArrayList<>();
        if (command.weighings() != null) {
            int number = 1;
            for (SaleWeighingCommand weighing : command.weighings()) {
                Guard.notNull(weighing, "pesa");
                weighings.add(new SaleWeighing(number,
                        Kilograms.positive(weighing.kilograms(), "kilos de la pesa " + number),
                        weighing.containerCount() == null ? 0 : weighing.containerCount(),
                        Guard.notNull(weighing.containerType(), "tipo de envase de la pesa " + number)));
                number++;
            }
        }
        Kilograms kilograms = weighings.isEmpty() ? Kilograms.positive(command.kilograms(), "kilos") : null;

        List<SettledLot> lots = new ArrayList<>();
        BigDecimal cost = BigDecimal.ZERO;
        if (destination == DestinationType.FACTORY) {
            UUID excludeSaleId = existing == null ? null : existing.id();
            List<PurchaseLot> chosen;
            if (command.settleAllPending()) {
                chosen = pending(companyId, productId, grade.id(), excludeSaleId).stream()
                        .filter(lot -> !lot.purchaseDate().isAfter(saleDate)).toList();
                Guard.check(!chosen.isEmpty(), "NO_PENDING_FACTORY_FRUIT", "No hay pasa pendiente de vender");
            } else {
                Guard.check(command.lots() != null && !command.lots().isEmpty(), "LOTS_REQUIRED",
                        "Elige qué compras de pasa estás vendiendo");
                Set<UUID> requested = new HashSet<>(command.lots());
                Guard.check(requested.size() == command.lots().size(), "REPEATED_LOT", "Un lote aparece dos veces");
                chosen = new ArrayList<>(purchaseLots.lots(companyId, productId, requested));
                carryoverLots(companyId, productId, excludeSaleId).stream()
                        .filter(lot -> requested.contains(lot.purchaseLineId())).forEach(chosen::add);
                Guard.check(chosen.size() == requested.size(), "LOT_NOT_FOUND",
                        "Alguna de las compras elegidas no existe o está anulada");
                Set<UUID> taken = repository.settledLots(companyId, requested, excludeSaleId);
                Guard.check(taken.isEmpty(), "LOT_ALREADY_SOLD",
                        "Parte de esa pasa ya se vendió en otra venta a fábrica");
                Guard.check(chosen.stream().allMatch(lot -> lot.gradeId().equals(grade.id())), "LOT_OF_OTHER_GRADE",
                        "Los lotes elegidos deben ser de la calidad " + grade.name());
            }
            for (PurchaseLot lot : chosen) {
                lots.add(new SettledLot(lot.purchaseLineId(), lot.purchaseId(), lot.purchaseNumber(),
                        lot.purchaseDate(), Kilograms.of(lot.kilograms()), lot.carryOver()));
                cost = cost.add(lot.cost());
            }
        }
        Sale.Carryover carryover = Sale.Carryover.NONE;
        BigDecimal carried = command.carriedOverKilograms();
        if (carried != null && carried.signum() != 0) {
            Guard.check(carried.signum() > 0, "INVALID_WEIGHT", "El sobrante no puede ser negativo");
            BigDecimal stored = lots.stream().map(lot -> lot.kilograms().value()).reduce(BigDecimal.ZERO, BigDecimal::add);
            // The carry-over keeps the average purchase cost of the lots it comes from.
            BigDecimal carriedCost = stored.signum() == 0 ? BigDecimal.ZERO
                    : cost.multiply(carried).divide(stored, 2, RoundingMode.HALF_UP);
            carryover = new Sale.Carryover(Kilograms.of(carried), carriedCost);
            cost = cost.subtract(carriedCost);
        }
        PricePerKg price = PricePerKg.of(Guard.notNull(command.pricePerKg(), "precio por kg"));
        return new Prepared(customer, productId, new SoldGrade(grade.id(), grade.name(), grade.factoryDestination()), price,
                kilograms, weighings, lots, carryover, cost);
    }

    private List<PurchaseLot> pending(UUID companyId, UUID productId, UUID gradeId, UUID excludeSaleId) {
        UUID product = productId != null ? productId : resolveProduct(companyId, null);
        List<PurchaseLot> all = new ArrayList<>(purchaseLots.lots(companyId, product, null));
        all.addAll(carryoverLots(companyId, product, excludeSaleId));
        Set<UUID> settled = repository.settledLots(companyId, null, excludeSaleId);
        return all.stream()
                .filter(lot -> !settled.contains(lot.purchaseLineId()))
                .filter(lot -> gradeId == null || lot.gradeId().equals(gradeId))
                .sorted(Comparator.comparing(PurchaseLot::purchaseDate))
                .toList();
    }

    /**
     * Carry-overs left by active factory sales, as lots that a later sale can settle.
     *
     * @param excludeSaleId sale whose own carry-over is skipped (the one being corrected), or {@code null}
     * @return carry-over lots of the product (settled or not)
     */
    private List<PurchaseLot> carryoverLots(UUID companyId, UUID productId, UUID excludeSaleId) {
        return repository.withCarryover(companyId).stream()
                .filter(sale -> sale.productId().equals(productId) && !sale.id().equals(excludeSaleId))
                .map(sale -> {
                    BigDecimal kilograms = sale.carriedOverKilograms().value();
                    BigDecimal pricePerKg = sale.carriedOverCost().divide(kilograms, 4, RoundingMode.HALF_UP);
                    return new PurchaseLot(sale.id(), sale.id(), sale.number(), sale.firstPickup(), null, null,
                            sale.grade().id(), sale.grade().name(), kilograms, pricePerKg, sale.carriedOverCost(), true);
                })
                .toList();
    }

    /** @return ids of the given sales whose carry-over was already settled by another active sale */
    private Set<UUID> usedCarryovers(UUID companyId, List<Sale> sales) {
        List<UUID> withCarryover = sales.stream().filter(Sale::hasCarryover).map(Sale::id).toList();
        return withCarryover.isEmpty() ? Set.of() : repository.settledLots(companyId, withCarryover, null);
    }

    private void checkCarryoverNotUsed(UUID companyId, Sale sale) {
        if (!usedCarryovers(companyId, List.of(sale)).isEmpty()) {
            throw new BusinessRuleException("CARRY_OVER_ALREADY_SOLD", "El sobrante de esta venta ya se entregó en "
                    + "otra venta a fábrica: anula o corrige primero esa venta");
        }
    }

    /** First grade and custom grades: never sell more than what is in stock (unless configured otherwise). */
    private void checkStock(UUID companyId, Sale sale, Kilograms previousKilograms) {
        if (allowNegativeStock || sale.destination() == DestinationType.FACTORY) {
            return;
        }
        BigDecimal available = stock.available(companyId, sale.grade().id());
        if (previousKilograms != null) {
            available = available.add(previousKilograms.value());
        }
        if (sale.kilograms().value().compareTo(available) > 0) {
            throw new BusinessRuleException("INSUFFICIENT_STOCK", "Solo hay "
                    + available.max(BigDecimal.ZERO).toPlainString() + " kg de " + sale.grade().name()
                    + " en inventario");
        }
    }

    private UUID resolveProduct(UUID companyId, UUID productId) {
        if (productId == null) {
            return catalog.defaultProduct(companyId)
                    .orElseThrow(() -> new BusinessRuleException("NO_PRODUCT", "Primero registra un producto"));
        }
        if (!catalog.productExists(companyId, productId)) {
            throw new NotFoundException("PRODUCT", "el producto", productId);
        }
        return productId;
    }

    private Sale load(UUID companyId, DestinationType destination, UUID id) {
        return repository.findById(companyId, id).filter(sale -> sale.destination() == destination)
                .orElseThrow(() -> new NotFoundException("SALE", "la venta", id));
    }

    static SaleDto toDto(Sale sale, CustomerRef customer, boolean editable) {
        return new SaleDto(sale.id(), sale.number(), sale.soldAt(), sale.destination(),
                customer == null ? null : new PartyDto(customer.id(), customer.name(), customer.document()),
                sale.productId(), sale.grade().id(), sale.grade().name(), sale.price().value(),
                sale.kilograms().value(), sale.totalAmount().amount(),
                sale.weighings().stream().map(w -> new WeighingDto(w.number(), w.kilograms().value(),
                        w.containerCount(), w.containerType())).toList(),
                sale.lots().stream().map(lot -> new LotDto(lot.purchaseLineId(), lot.purchaseId(),
                        lot.purchaseNumber(), lot.purchaseDate(), lot.kilograms().value(), lot.carryOver())).toList(),
                sale.lotKilograms().value(), sale.carriedOverKilograms().value(), editable && !sale.isCancelled(), sale.shrinkageKilograms(), sale.shrinkagePercentage(),
                sale.averageDaysInStock(), sale.daysSinceFirstPickup(), sale.notes(), sale.status(),
                sale.cancelledAt(), sale.cancellationReason());
    }
}
