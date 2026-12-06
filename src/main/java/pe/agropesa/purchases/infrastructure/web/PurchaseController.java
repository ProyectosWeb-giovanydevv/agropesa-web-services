package pe.agropesa.purchases.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.purchases.application.PurchaseDtos.LineCommand;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseCommand;
import pe.agropesa.purchases.application.PurchaseDtos.PurchaseDto;
import pe.agropesa.purchases.application.PurchaseDtos.WeighingCommand;
import pe.agropesa.purchases.application.PurchaseService;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.application.PageResult;
import pe.agropesa.shared.domain.ContainerType;

/** Purchases from farmers. */
@Tag(name = "Purchases")
@RestController
@RequestMapping("/api/v1/purchases")
class PurchaseController {

    private final PurchaseService service;

    PurchaseController(PurchaseService service) {
        this.service = service;
    }

    /** One weighing. */
    record WeighingRequest(@NotNull @DecimalMin(value = "0.01") BigDecimal kilograms,
                           @Min(0) @Max(1000) Integer containerCount,
                           @NotNull ContainerType containerType) {
    }

    /** One grade block. */
    record LineRequest(@NotNull UUID gradeId,
                       @DecimalMin(value = "0.0001") BigDecimal pricePerKg,
                       @Size(max = 500) List<@Valid @NotNull WeighingRequest> weighings) {
    }

    /** Purchase form. */
    record PurchaseRequest(@NotNull UUID supplierId, UUID productId, LocalDateTime dateTime,
                           @Size(max = 500) String notes,
                           @NotEmpty @Size(max = 20) List<@Valid @NotNull LineRequest> lines) {

        PurchaseCommand toCommand() {
            return new PurchaseCommand(supplierId, productId, dateTime, notes, lines.stream().map(line -> new LineCommand(
                    line.gradeId(), line.pricePerKg(), line.weighings() == null ? List.of() : line.weighings().stream()
                    .map(w -> new WeighingCommand(w.kilograms(), w.containerCount(), w.containerType())).toList()))
                    .toList());
        }
    }

    /** Cancellation form. */
    record CancelRequest(@NotBlank @Size(max = 200) String reason) {
    }

    @Operation(summary = "Register a purchase. The server sets the date and time. A grade block without weighings "
            + "is ignored; when pricePerKg is null the price in force is used.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PurchaseDto register(@Valid @RequestBody PurchaseRequest request) {
        return service.register(request.toCommand());
    }

    @Operation(summary = "List purchases with filters (supplier, grade, container, date range), newest first")
    @GetMapping
    PageResult<PurchaseDto> list(@RequestParam(required = false) UUID supplierId,
                                 @RequestParam(required = false) UUID gradeId,
                                 @RequestParam(required = false) ContainerType containerType,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                 LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                 LocalDate to,
                                 @RequestParam(defaultValue = "false") boolean includeCancelled,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "20") int size) {
        return service.list(supplierId, gradeId, containerType, new DateRange(from, to), includeCancelled, page, size);
    }

    @Operation(summary = "Get one purchase with its weighings")
    @GetMapping("/{id}")
    PurchaseDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @Operation(summary = "Correct a purchase (keeps its number, date and time)")
    @PutMapping("/{id}")
    PurchaseDto correct(@PathVariable UUID id, @Valid @RequestBody PurchaseRequest request) {
        return service.correct(id, request.toCommand());
    }

    @Operation(summary = "Cancel (never deleted; it stays in the history with its reason)")
    @PostMapping("/{id}/cancel")
    PurchaseDto cancel(@PathVariable UUID id, @Valid @RequestBody CancelRequest request) {
        return service.cancel(id, request.reason());
    }
}
