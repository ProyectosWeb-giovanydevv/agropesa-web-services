package pe.agropesa.partners.infrastructure.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.domain.PartnerType;

/** Suppliers (farmers). */
@Tag(name = "Suppliers")
@RestController
@RequestMapping("/api/v1/suppliers")
class SupplierController extends PartnerController {

    SupplierController(PartnerService service) {
        super(service, PartnerType.SUPPLIER);
    }
}
