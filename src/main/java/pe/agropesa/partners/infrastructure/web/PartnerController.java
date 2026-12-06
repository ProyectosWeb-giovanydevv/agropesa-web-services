package pe.agropesa.partners.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.application.PartnerService.PartnerCommand;
import pe.agropesa.partners.application.PartnerService.PartnerDto;
import pe.agropesa.partners.domain.PartnerType;

/**
 * Template Method: the same endpoints for the three resources (suppliers, buyers and factories);
 * each subclass only fixes the {@link PartnerType} and the route.
 */
abstract class PartnerController {

    private final PartnerService service;
    private final PartnerType type;

    PartnerController(PartnerService service, PartnerType type) {
        this.service = service;
        this.type = type;
    }

    /** Contact form. */
    record PartnerRequest(@NotBlank @Size(max = 120) String name, @Size(max = 12) String document,
                          @Size(max = 30) String phone, @Size(max = 200) String address,
                          @Size(max = 500) String notes) {

        PartnerCommand toCommand() {
            return new PartnerCommand(name, document, phone, address, notes);
        }
    }

    @Operation(summary = "List. active=true only active, false only deactivated, empty all; q searches name or document")
    @GetMapping
    List<PartnerDto> list(@RequestParam(required = false) Boolean active, @RequestParam(required = false) String q) {
        return service.list(type, active, q);
    }

    @Operation(summary = "Get one")
    @GetMapping("/{id}")
    PartnerDto get(@PathVariable UUID id) {
        return service.get(type, id);
    }

    @Operation(summary = "Create")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    PartnerDto register(@Valid @RequestBody PartnerRequest request) {
        return service.register(type, request.toCommand());
    }

    @Operation(summary = "Update")
    @PutMapping("/{id}")
    PartnerDto update(@PathVariable UUID id, @Valid @RequestBody PartnerRequest request) {
        return service.update(type, id, request.toCommand());
    }

    @Operation(summary = "Deactivate (never deleted: its history is kept)")
    @PatchMapping("/{id}/deactivate")
    PartnerDto deactivate(@PathVariable UUID id) {
        return service.deactivate(type, id);
    }

    @Operation(summary = "Reactivate")
    @PatchMapping("/{id}/reactivate")
    PartnerDto reactivate(@PathVariable UUID id) {
        return service.reactivate(type, id);
    }
}
