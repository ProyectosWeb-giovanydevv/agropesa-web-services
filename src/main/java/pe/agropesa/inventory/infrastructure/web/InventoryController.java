package pe.agropesa.inventory.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.inventory.application.InventoryService;
import pe.agropesa.inventory.application.InventoryService.ShrinkageDto;
import pe.agropesa.inventory.application.InventoryService.StockDto;
import pe.agropesa.shared.application.DateRange;

/** Stock by grade and manual shrinkage. */
@Tag(name = "Inventory and shrinkage")
@RestController
@RequestMapping("/api/v1/inventory")
class InventoryController {

    private final InventoryService service;

    InventoryController(InventoryService service) {
        this.service = service;
    }

    /** Manual shrinkage form. */
    record ShrinkageRequest(@NotNull UUID gradeId, @NotNull @DecimalMin("0.01") BigDecimal kilograms,
                            @NotBlank @Size(max = 200) String reason) {
    }

    @Operation(summary = "Current stock by grade (calculated from purchases, sales and shrinkage)")
    @GetMapping
    List<StockDto> stock() {
        return service.stock();
    }

    @Operation(summary = "Record manual shrinkage (spoiled fruit, discard...)")
    @PostMapping("/shrinkage")
    @ResponseStatus(HttpStatus.CREATED)
    ShrinkageDto registerShrinkage(@Valid @RequestBody ShrinkageRequest request) {
        return service.registerShrinkage(request.gradeId(), request.kilograms(), request.reason());
    }

    @Operation(summary = "List manual shrinkage records, newest first")
    @GetMapping("/shrinkage")
    List<ShrinkageDto> shrinkages(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate to) {
        return service.shrinkages(new DateRange(from, to));
    }

    @Operation(summary = "Cancel a manual shrinkage record")
    @PostMapping("/shrinkage/{id}/cancel")
    ShrinkageDto cancel(@PathVariable UUID id) {
        return service.cancel(id);
    }
}
