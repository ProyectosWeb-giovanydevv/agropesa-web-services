package pe.agropesa.partners.infrastructure.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.domain.PartnerType;

/** Buyers of first-grade fruit. */
@Tag(name = "Buyers")
@RestController
@RequestMapping("/api/v1/buyers")
class BuyerController extends PartnerController {

    BuyerController(PartnerService service) {
        super(service, PartnerType.BUYER);
    }
}
