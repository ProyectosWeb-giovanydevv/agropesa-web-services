package pe.agropesa.catalog.infrastructure.web;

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
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.catalog.application.CatalogDtos.CurrentPriceDto;
import pe.agropesa.catalog.application.CatalogDtos.GradeDto;
import pe.agropesa.catalog.application.CatalogDtos.PriceDto;
import pe.agropesa.catalog.application.CatalogDtos.ProductDto;
import pe.agropesa.catalog.application.CatalogService;

/** Products, grades and purchase prices. */
@Tag(name = "Catalog and prices")
@RestController
@RequestMapping("/api/v1")
class CatalogController {

    private final CatalogService service;

    CatalogController(CatalogService service) {
        this.service = service;
    }

    /** Product form; {@code active} defaults to {@code true}. */
    record ProductRequest(@NotBlank @Size(max = 80) String name, Boolean active) {
    }

    /** Grade form; {@code active} defaults to {@code true}. */
    record GradeRequest(@NotBlank @Size(max = 60) String name, boolean factoryDestination, Integer sortOrder, Boolean active) {
    }

    /** Price form; {@code effectiveFrom} defaults to today. */
    record PriceRequest(@NotNull @DecimalMin(value = "0.0001") BigDecimal pricePerKg, LocalDate effectiveFrom,
                        @Size(max = 200) String note) {
    }

    @Operation(summary = "List products")
    @GetMapping("/products")
    List<ProductDto> products() {
        return service.products();
    }

    @Operation(summary = "Create a product")
    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    ProductDto createProduct(@Valid @RequestBody ProductRequest request) {
        return service.createProduct(request.name());
    }

    @Operation(summary = "Rename, enable or disable a product")
    @PutMapping("/products/{id}")
    ProductDto updateProduct(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return service.updateProduct(id, request.name(), request.active() == null || request.active());
    }

    @Operation(summary = "List the grades of a product")
    @GetMapping("/products/{productId}/grades")
    List<GradeDto> grades(@PathVariable UUID productId) {
        return service.grades(productId);
    }

    @Operation(summary = "Create a grade (for example 'Especial mercado X')")
    @PostMapping("/products/{productId}/grades")
    @ResponseStatus(HttpStatus.CREATED)
    GradeDto createGrade(@PathVariable UUID productId, @Valid @RequestBody GradeRequest request) {
        return service.createGrade(productId, request.name(), request.factoryDestination(), request.sortOrder());
    }

    @Operation(summary = "Update a grade")
    @PutMapping("/grades/{id}")
    GradeDto updateGrade(@PathVariable UUID id, @Valid @RequestBody GradeRequest request) {
        return service.updateGrade(id, request.name(), request.factoryDestination(),
                request.sortOrder() == null ? 0 : request.sortOrder(), request.active() == null || request.active());
    }

    @Operation(summary = "Prices screen: purchase price in force today for each grade")
    @GetMapping("/products/{productId}/prices")
    List<CurrentPriceDto> currentPrices(@PathVariable UUID productId) {
        return service.currentPrices(productId);
    }

    @Operation(summary = "Register a new price (the previous one stays in the history)")
    @PostMapping("/grades/{gradeId}/prices")
    @ResponseStatus(HttpStatus.CREATED)
    PriceDto registerPrice(@PathVariable UUID gradeId, @Valid @RequestBody PriceRequest request) {
        return service.registerPrice(gradeId, request.pricePerKg(), request.effectiveFrom(), request.note());
    }

    @Operation(summary = "Fix a mistyped price")
    @PutMapping("/prices/{priceId}")
    PriceDto correctPrice(@PathVariable UUID priceId, @Valid @RequestBody PriceRequest request) {
        return service.correctPrice(priceId, request.pricePerKg(), request.effectiveFrom(), request.note());
    }

    @Operation(summary = "Price history of a grade (for the chart), newest first")
    @GetMapping("/grades/{gradeId}/prices")
    List<PriceDto> priceHistory(@PathVariable UUID gradeId) {
        return service.priceHistory(gradeId);
    }
}
