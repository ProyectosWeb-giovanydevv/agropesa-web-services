package pe.agropesa.sales.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import pe.agropesa.sales.application.SaleDtos.SaleCommand;
import pe.agropesa.sales.application.SaleDtos.SaleDto;
import pe.agropesa.sales.application.SaleDtos.SaleWeighingCommand;
import pe.agropesa.sales.application.SaleService;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.application.PageResult;
import pe.agropesa.shared.domain.ContainerType;

/** Template Method: the same endpoints for sales to buyers and sales to factories. */
abstract class SaleController {

    /** Use cases. */
    protected final SaleService service;
    private final DestinationType destination;

    SaleController(SaleService service, DestinationType destination) {
        this.service = service;
        this.destination = destination;
    }

    /** One weighing. */
    record WeighingRequest(@NotNull @DecimalMin("0.01") BigDecimal kilograms,
                           @Min(0) @Max(1000) Integer containerCount,
                           @NotNull ContainerType containerType) {
    }

    /** Sale form. {@code customerId} is the buyer or the factory. */
    record SaleRequest(@NotNull UUID customerId, UUID productId, @NotNull UUID gradeId,
                       @NotNull @DecimalMin("0.0001") BigDecimal pricePerKg,
                       @DecimalMin("0.01") BigDecimal kilograms,
                       @Size(max = 500) List<@Valid @NotNull WeighingRequest> weighings,
                       @Size(max = 500) List<@NotNull UUID> lots,
                       Boolean settleAllPending,
                       @DecimalMin("0") BigDecimal carriedOverKilograms,
                       @Size(max = 500) String notes,
                       LocalDateTime dateTime) {

        SaleCommand toCommand() {
            return new SaleCommand(customerId, productId, gradeId, pricePerKg, kilograms,
                    weighings == null ? List.of() : weighings.stream()
                            .map(w -> new SaleWeighingCommand(w.kilograms(), w.containerCount(), w.containerType()))
                            .toList(),
                    lots, Boolean.TRUE.equals(settleAllPending), carriedOverKilograms, notes, dateTime);
        }
    }

    /** Cancellation form. */
    record CancelRequest(@NotBlank @Size(max = 200) String reason) {
    }

    @Operation(summary = "Register a sale. Without dateTime the server sets the date and time; total = kilograms × price. "
            + "When weighings are sent, the kilograms are their sum.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SaleDto register(@Valid @RequestBody SaleRequest request) {
        return service.register(destination, request.toCommand());
    }

    @Operation(summary = "List sales with filters, newest first")
    @GetMapping
    PageResult<SaleDto> list(@RequestParam(required = false) UUID customerId,
                             @RequestParam(required = false) UUID gradeId,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                             LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                             LocalDate to,
                             @RequestParam(defaultValue = "false") boolean includeCancelled,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "20") int size) {
        return service.list(destination, customerId, gradeId, new DateRange(from, to), includeCancelled, page, size);
    }

    @Operation(summary = "Get one sale")
    @GetMapping("/{id}")
    SaleDto get(@PathVariable UUID id) {
        return service.get(destination, id);
    }

    @Operation(summary = "Correct a sale (keeps its number; without dateTime keeps its date and time)")
    @PutMapping("/{id}")
    SaleDto correct(@PathVariable UUID id, @Valid @RequestBody SaleRequest request) {
        return service.correct(destination, id, request.toCommand());
    }

    @Operation(summary = "Cancel (for factory sales, its lots become pending again; not allowed when its carry-over "
            + "was already used by another sale)")
    @PostMapping("/{id}/cancel")
    SaleDto cancel(@PathVariable UUID id, @Valid @RequestBody CancelRequest request) {
        return service.cancel(destination, id, request.reason());
    }
}
