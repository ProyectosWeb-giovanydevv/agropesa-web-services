package pe.agropesa.sales.infrastructure.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.sales.application.SaleService;
import pe.agropesa.sales.domain.DestinationType;

/** Sales of first-grade fruit to buyers. */
@Tag(name = "Sales to buyers")
@RestController
@RequestMapping("/api/v1/sales")
class BuyerSaleController extends SaleController {

    BuyerSaleController(SaleService service) {
        super(service, DestinationType.BUYER);
    }
}
