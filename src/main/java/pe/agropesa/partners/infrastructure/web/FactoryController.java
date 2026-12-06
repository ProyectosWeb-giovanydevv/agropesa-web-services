package pe.agropesa.partners.infrastructure.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.domain.PartnerType;

/** Factories that buy the factory-grade fruit. */
@Tag(name = "Factories")
@RestController
@RequestMapping("/api/v1/factories")
class FactoryController extends PartnerController {

    FactoryController(PartnerService service) {
        super(service, PartnerType.FACTORY);
    }
}
