package pe.agropesa.purchases.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.purchases.application.PurchaseDtos.FactoryLotDto;
import pe.agropesa.purchases.application.PurchaseDtos.LineCommand;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseCommand;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseDto;
import pe.agropesa.purchases.application.PurchaseDtos.SupplierDto;
import pe.agropesa.purchases.application.PurchaseDtos.WeighingCommand;
import pe.agropesa.purchases.application.PurchasePorts.GradeInfo;
import pe.agropesa.purchases.application.PurchasePorts.SupplierRef;
import pe.agropesa.purchases.domain.GradeRef;
import pe.agropesa.purchases.domain.Purchase;
import pe.agropesa.purchases.domain.PurchaseLine;
import pe.agropesa.purchases.domain.PurchaseRepository;
import pe.agropesa.purchases.domain.PurchaseRepository.Filter;
import pe.agropesa.purchases.domain.SettledLots;
import pe.agropesa.purchases.domain.Weighing;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.application.PageResult;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.NotFoundException;
import pe.agropesa.shared.domain.PricePerKg;

/** Purchase use cases: register (with weighings by grade), correct, cancel and query. */
@Service
public class PurchaseService {

    private final PurchaseRepository repository;
    private final PurchasePorts.Suppliers suppliers;
    private final PurchasePorts.Catalog catalog;
    private final SettledLots settledLots;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service with its ports. */
    public PurchaseService(PurchaseRepository repository, PurchasePorts.Suppliers suppliers,
                           PurchasePorts.Catalog catalog, SettledLots settledLots, CurrentUser currentUser,
                           Clock clock) {
        this.repository = repository;
        this.suppliers = suppliers;
        this.catalog = catalog;
        this.settledLots = settledLots;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * Registers a purchase. Without {@code dateTime} the server uses the current time; a future date is rejected.
     * A grade block without weighings is ignored.
     *
     * @return the new purchase
     */
    @Transactional
    public PurchaseDto register(PurchaseCommand command) {
        UUID companyId = currentUser.companyId();
        SupplierRef supplier = activeSupplier(companyId, command.supplierId());
        UUID productId = resolveProduct(companyId, command.productId());
        LocalDateTime dateTime = resolveDateTime(command.dateTime(), LocalDateTime.now(clock));
        List<PurchaseLine> lines = buildLines(companyId, productId, command.lines(), dateTime.toLocalDate(), List.of());
        Purchase purchase = Purchase.register(companyId, repository.nextNumber(companyId), supplier.id(), productId,
                lines, command.notes(), dateTime);
        repository.save(purchase);
        return PurchaseDto.from(purchase, toDto(supplier), true);
    }

    /**
     * Corrects a purchase, keeping its number. Lines and weighings are replaced completely; without
     * {@code dateTime} the stored date and time are kept. Not allowed when a factory lot was already sold.
     *
     * @return the corrected purchase
     */
    @Transactional
    public PurchaseDto correct(UUID id, PurchaseCommand command) {
        UUID companyId = currentUser.companyId();
        Purchase purchase = load(companyId, id);
        SupplierRef supplier = Guard.notNull(command.supplierId(), "proveedor").equals(purchase.supplierId())
                ? suppliers.supplier(companyId, purchase.supplierId())
                        .orElseThrow(() -> new NotFoundException("SUPPLIER", "el proveedor", purchase.supplierId()))
                : activeSupplier(companyId, command.supplierId());
        if (command.productId() != null && !command.productId().equals(purchase.productId())) {
            throw new BusinessRuleException("PRODUCT_NOT_EDITABLE", "No se puede cambiar el producto de una compra");
        }
        LocalDateTime dateTime = resolveDateTime(command.dateTime(), purchase.purchasedAt());
        List<PurchaseLine> lines = buildLines(companyId, purchase.productId(), command.lines(),
                dateTime.toLocalDate(), purchase.lines());
        purchase.correct(supplier.id(), dateTime, lines, command.notes(), settled(companyId, purchase));
        repository.save(purchase);
        return PurchaseDto.from(purchase, toDto(supplier), true);
    }

    /**
     * Cancels a purchase; it is kept with its reason.
     *
     * @return the cancelled purchase
     */
    @Transactional
    public PurchaseDto cancel(UUID id, String reason) {
        UUID companyId = currentUser.companyId();
        Purchase purchase = load(companyId, id);
        purchase.cancel(reason, LocalDateTime.now(clock), settled(companyId, purchase));
        repository.save(purchase);
        return PurchaseDto.from(purchase, supplierDto(companyId, purchase.supplierId()), false);
    }

    /** @return one purchase of the current company */
    @Transactional(readOnly = true)
    public PurchaseDto get(UUID id) {
        UUID companyId = currentUser.companyId();
        Purchase purchase = load(companyId, id);
        return PurchaseDto.from(purchase, supplierDto(companyId, purchase.supplierId()),
                settled(companyId, purchase).isEmpty());
    }

    /**
     * Paginated list, newest first.
     *
     * @param page zero-based page
     * @param size page size (1 to 200)
     * @return one page of purchases
     */
    @Transactional(readOnly = true)
    public PageResult<PurchaseDto> list(UUID supplierId, UUID gradeId, ContainerType containerType, DateRange range,
                                        boolean includeCancelled, int page, int size) {
        Guard.check(page >= 0 && size >= 1 && size <= 200, "INVALID_PAGINATION", "Paginación inválida");
        List<PurchaseDto> all = search(currentUser.companyId(), supplierId, null, gradeId, containerType, range,
                includeCancelled);
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageResult<>(all.subList(from, to), page, size, all.size(), (int) Math.ceil(all.size() / (double) size));
    }

    /**
     * Full query (with weighings) for reports and the dashboard, newest first.
     *
     * @return matching purchases
     */
    @Transactional(readOnly = true)
    public List<PurchaseDto> search(UUID companyId, UUID supplierId, UUID productId, UUID gradeId,
                                    ContainerType containerType, DateRange range, boolean includeCancelled) {
        DateRange dates = range == null ? new DateRange(null, null) : range;
        List<Purchase> purchases = repository.search(companyId, new Filter(supplierId, productId, gradeId,
                containerType, dates.start(), dates.endExclusive(), includeCancelled));
        Map<UUID, SupplierRef> supplierMap = suppliers.suppliers(companyId,
                purchases.stream().map(Purchase::supplierId).collect(Collectors.toSet()));
        Set<UUID> settled = settledLots.settledAmong(companyId,
                purchases.stream().flatMap(p -> p.lines().stream().map(PurchaseLine::id)).toList());
        return purchases.stream()
                .sorted(Comparator.comparing(Purchase::purchasedAt).reversed())
                .map(p -> PurchaseDto.from(p, toDto(supplierMap.get(p.supplierId())),
                        p.lines().stream().noneMatch(line -> settled.contains(line.id()))))
                .toList();
    }

    /**
     * Factory lots (lines of a factory grade) of active purchases, oldest first.
     *
     * @param productId product, or {@code null} for all
     * @param onlyLines restrict to these lines, or {@code null} for all
     * @return the lots
     */
    @Transactional(readOnly = true)
    public List<FactoryLotDto> factoryLots(UUID companyId, UUID productId, Collection<UUID> onlyLines) {
        List<Purchase> purchases = onlyLines == null
                ? repository.search(companyId, new Filter(null, productId, null, null, null, null, false))
                : repository.findByLines(companyId, onlyLines);
        Map<UUID, SupplierRef> supplierMap = suppliers.suppliers(companyId,
                purchases.stream().map(Purchase::supplierId).collect(Collectors.toSet()));
        List<FactoryLotDto> lots = new ArrayList<>();
        for (Purchase purchase : purchases) {
            if (purchase.isCancelled()) {
                continue;
            }
            for (PurchaseLine line : purchase.lines()) {
                if (line.grade().factoryDestination() && (onlyLines == null || onlyLines.contains(line.id()))) {
                    lots.add(new FactoryLotDto(line.id(), purchase.id(), purchase.number(), purchase.purchasedAt(),
                            toDto(supplierMap.get(purchase.supplierId())), line.grade().id(), line.grade().name(),
                            line.kilograms().value(), line.price().value(), line.subtotal().amount()));
                }
            }
        }
        lots.sort(Comparator.comparing(FactoryLotDto::purchaseDate));
        return lots;
    }

    private List<PurchaseLine> buildLines(UUID companyId, UUID productId, List<LineCommand> commands, LocalDate date,
                                          List<PurchaseLine> previous) {
        Guard.notNull(commands, "líneas");
        List<PurchaseLine> lines = new ArrayList<>();
        for (LineCommand command : commands) {
            Guard.notNull(command, "línea");
            // A block without weighings (for example, no factory fruit that day) is simply not stored.
            if (command.weighings() == null || command.weighings().isEmpty()) {
                continue;
            }
            GradeInfo grade = catalog.grade(companyId, Guard.notNull(command.gradeId(), "calidad"))
                    .orElseThrow(() -> new NotFoundException("GRADE", "la calidad", command.gradeId()));
            Guard.check(grade.productId().equals(productId), "GRADE_OF_OTHER_PRODUCT",
                    "La calidad " + grade.name() + " no pertenece al producto de la compra");
            boolean wasThere = previous.stream().anyMatch(line -> line.grade().id().equals(grade.id()));
            Guard.check(grade.active() || wasThere, "INACTIVE_GRADE",
                    "La calidad " + grade.name() + " está desactivada");
            BigDecimal price = command.pricePerKg() != null ? command.pricePerKg()
                    : catalog.currentPrice(companyId, grade.id(), date).orElseThrow(() -> new BusinessRuleException(
                    "PRICE_REQUIRED", "No hay precio vigente para " + grade.name()
                    + ": ingrésalo en la compra o en Precios"));
            List<Weighing> weighings = new ArrayList<>();
            int number = 1;
            for (WeighingCommand weighing : command.weighings()) {
                Guard.notNull(weighing, "pesa");
                weighings.add(new Weighing(number, Kilograms.positive(weighing.kilograms(), "kilos de la pesa " + number),
                        weighing.containerCount() == null ? 0 : weighing.containerCount(),
                        Guard.notNull(weighing.containerType(), "tipo de envase de la pesa " + number)));
                number++;
            }
            // When a purchase is corrected, the line keeps its id (identity of the factory lot).
            UUID lineId = previous.stream().filter(line -> line.grade().id().equals(grade.id()))
                    .map(PurchaseLine::id).findFirst().orElseGet(UUID::randomUUID);
            lines.add(new PurchaseLine(lineId, new GradeRef(grade.id(), grade.name(), grade.factoryDestination()),
                    PricePerKg.of(price), weighings));
        }
        return lines;
    }

    /**
     * @param requested date and time typed by the user, or {@code null}
     * @param fallback  value used when nothing was typed
     * @return the date and time to store, truncated to seconds
     */
    private LocalDateTime resolveDateTime(LocalDateTime requested, LocalDateTime fallback) {
        if (requested == null) {
            return fallback.withNano(0);
        }
        // One minute of tolerance for small clock differences between the browser and the server.
        if (requested.isAfter(LocalDateTime.now(clock).plusMinutes(1))) {
            throw new BusinessRuleException("FUTURE_DATE", "La fecha y hora de la compra no puede ser futura");
        }
        return requested.withNano(0);
    }

    private Set<UUID> settled(UUID companyId, Purchase purchase) {
        return settledLots.settledAmong(companyId, purchase.lines().stream().map(PurchaseLine::id).toList());
    }

    private SupplierRef activeSupplier(UUID companyId, UUID id) {
        SupplierRef supplier = suppliers.supplier(companyId, Guard.notNull(id, "proveedor"))
                .orElseThrow(() -> new NotFoundException("SUPPLIER", "el proveedor", id));
        Guard.check(supplier.active(), "INACTIVE_SUPPLIER", "El proveedor " + supplier.name() + " está dado de baja");
        return supplier;
    }

    private UUID resolveProduct(UUID companyId, UUID productId) {
        if (productId == null) {
            return catalog.defaultProduct(companyId).orElseThrow(() -> new BusinessRuleException(
                    "NO_PRODUCT", "Primero registra un producto"));
        }
        if (!catalog.productExists(companyId, productId)) {
            throw new NotFoundException("PRODUCT", "el producto", productId);
        }
        return productId;
    }

    private Purchase load(UUID companyId, UUID id) {
        return repository.findById(companyId, id).orElseThrow(() -> new NotFoundException("PURCHASE", "la compra", id));
    }

    private SupplierDto supplierDto(UUID companyId, UUID supplierId) {
        return toDto(suppliers.supplier(companyId, supplierId).orElse(null));
    }

    private static SupplierDto toDto(SupplierRef supplier) {
        return supplier == null ? null : new SupplierDto(supplier.id(), supplier.name(), supplier.document());
    }
}
