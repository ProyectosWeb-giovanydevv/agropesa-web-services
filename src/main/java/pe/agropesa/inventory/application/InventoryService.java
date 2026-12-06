package pe.agropesa.inventory.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.inventory.application.InventoryPorts.GradeInfo;
import pe.agropesa.inventory.domain.ManualShrinkage;
import pe.agropesa.inventory.domain.ShrinkageRepository;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.NotFoundException;
import pe.agropesa.shared.domain.RecordStatus;

/**
 * Inventory by grade, always calculated from the movements (never an editable number):
 * {@code available = purchased − sold without lots − lots settled to factories − manual shrinkage}.
 */
@Service
public class InventoryService {

    private final InventoryPorts.Movements movements;
    private final InventoryPorts.Grades grades;
    private final ShrinkageRepository shrinkages;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service with its ports. */
    public InventoryService(InventoryPorts.Movements movements, InventoryPorts.Grades grades,
                            ShrinkageRepository shrinkages, CurrentUser currentUser, Clock clock) {
        this.movements = movements;
        this.grades = grades;
        this.shrinkages = shrinkages;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * Stock of one grade.
     *
     * @param purchased        kilograms bought
     * @param sold             kilograms sold to buyers
     * @param settledToFactory purchase kilograms settled by factory sales
     * @param manualShrinkage  kilograms lost by hand
     * @param available        {@code purchased − sold − settledToFactory − manualShrinkage}
     */
    public record StockDto(UUID gradeId, UUID productId, String product, String grade, boolean factoryDestination,
                           BigDecimal purchased, BigDecimal sold, BigDecimal settledToFactory,
                           BigDecimal manualShrinkage, BigDecimal available) {
    }

    /** A manual shrinkage record. */
    public record ShrinkageDto(UUID id, UUID gradeId, String grade, LocalDateTime dateTime, BigDecimal kilograms,
                               String reason, RecordStatus status) {

        static ShrinkageDto from(ManualShrinkage s) {
            return new ShrinkageDto(s.id(), s.gradeId(), s.gradeName(), s.recordedAt(), s.kilograms().value(),
                    s.reason(), s.status());
        }
    }

    /** @return stock of the current company */
    @Transactional(readOnly = true)
    public List<StockDto> stock() {
        return stock(currentUser.companyId());
    }

    /** @return stock of a company, by product and grade position */
    @Transactional(readOnly = true)
    public List<StockDto> stock(UUID companyId) {
        Map<UUID, BigDecimal> purchased = movements.purchasedByGrade(companyId);
        Map<UUID, BigDecimal> sold = movements.soldWithoutLotsByGrade(companyId);
        Map<UUID, BigDecimal> settled = movements.settledLotsByGrade(companyId);
        Map<UUID, BigDecimal> shrinkage = shrinkages.kilogramsByGrade(companyId);
        return grades.all(companyId).stream()
                .filter(grade -> grade.active() || purchased.containsKey(grade.id()))
                .sorted(Comparator.comparing(GradeInfo::product).thenComparingInt(GradeInfo::sortOrder))
                .map(grade -> {
                    BigDecimal in = valueOf(purchased, grade.id());
                    BigDecimal out = valueOf(sold, grade.id());
                    BigDecimal toFactory = valueOf(settled, grade.id());
                    BigDecimal lost = valueOf(shrinkage, grade.id());
                    return new StockDto(grade.id(), grade.productId(), grade.product(), grade.name(),
                            grade.factoryDestination(), in, out, toFactory, lost,
                            in.subtract(out).subtract(toFactory).subtract(lost).setScale(2, RoundingMode.HALF_UP));
                }).toList();
    }

    /** @return kilograms available of one grade */
    @Transactional(readOnly = true)
    public BigDecimal available(UUID companyId, UUID gradeId) {
        return stock(companyId).stream().filter(s -> s.gradeId().equals(gradeId)).map(StockDto::available)
                .findFirst().orElse(BigDecimal.ZERO);
    }

    /** @return the new shrinkage record */
    @Transactional
    public ShrinkageDto registerShrinkage(UUID gradeId, BigDecimal kilograms, String reason) {
        UUID companyId = currentUser.companyId();
        GradeInfo grade = grades.grade(companyId, gradeId)
                .orElseThrow(() -> new NotFoundException("GRADE", "la calidad", gradeId));
        ManualShrinkage shrinkage = ManualShrinkage.register(companyId, grade.id(), grade.name(),
                Kilograms.positive(kilograms, "kilos"), reason, LocalDateTime.now(clock));
        return ShrinkageDto.from(shrinkages.save(shrinkage));
    }

    /** @return the cancelled shrinkage record */
    @Transactional
    public ShrinkageDto cancel(UUID id) {
        ManualShrinkage shrinkage = shrinkages.findById(currentUser.companyId(), id)
                .orElseThrow(() -> new NotFoundException("SHRINKAGE", "la merma", id));
        shrinkage.cancel();
        return ShrinkageDto.from(shrinkages.save(shrinkage));
    }

    /** @return shrinkage records of a company in a date range, newest first */
    @Transactional(readOnly = true)
    public List<ShrinkageDto> shrinkages(UUID companyId, DateRange range) {
        DateRange dates = range == null ? new DateRange(null, null) : range;
        return shrinkages.search(companyId, dates.start(), dates.endExclusive()).stream()
                .map(ShrinkageDto::from).toList();
    }

    /** @return shrinkage records of the current company */
    @Transactional(readOnly = true)
    public List<ShrinkageDto> shrinkages(DateRange range) {
        return shrinkages(currentUser.companyId(), range);
    }

    private static BigDecimal valueOf(Map<UUID, BigDecimal> map, UUID key) {
        return map.getOrDefault(key, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }
}
