package pe.agropesa.sales.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.sales.application.SaleDtos.PendingFactoryFruitDto;
import pe.agropesa.sales.application.SaleService;

/** Factory-grade fruit stored and not sold yet. */
@Tag(name = "Factory: sales and shrinkage")
@RestController
@RequestMapping("/api/v1/factory")
class PendingFactoryFruitController {

    private final SaleService service;

    PendingFactoryFruitController(SaleService service) {
        this.service = service;
    }

    @Operation(summary = "Pending factory fruit: stored lots not sold yet, total kg and days since the first pickup")
    @GetMapping("/pending")
    PendingFactoryFruitDto pending(@RequestParam(required = false) UUID productId,
                                   @RequestParam(required = false) UUID gradeId) {
        return service.pendingFactoryFruit(productId, gradeId);
    }
}
