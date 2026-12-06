package pe.agropesa.sales.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.sales.application.SaleDtos.FactoryComparisonDto;
import pe.agropesa.sales.application.SaleService;
import pe.agropesa.sales.domain.DestinationType;

/** Sales of factory-grade fruit to factories, with lot settlement and shrinkage. */
@Tag(name = "Factory: sales and shrinkage")
@RestController
@RequestMapping("/api/v1/factory/sales")
class FactorySaleController extends SaleController {

    FactorySaleController(SaleService service) {
        super(service, DestinationType.FACTORY);
    }

    @Operation(summary = "Comparison before saving: kg stored vs sold, shrinkage, % and days since the first pickup")
    @PostMapping("/comparison")
    FactoryComparisonDto comparison(@Valid @RequestBody SaleRequest request) {
        return service.compare(request.toCommand());
    }
}
