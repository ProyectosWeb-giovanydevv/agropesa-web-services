package pe.agropesa.accounts.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.accounts.application.AdminDtos.AdminCompanyDto;
import pe.agropesa.accounts.application.AdminDtos.SummaryDto;
import pe.agropesa.accounts.application.CompanyAdminService;
import pe.agropesa.accounts.domain.CompanyStatus;
import pe.agropesa.shared.application.PageResult;

/** Client companies, for the platform administrator. The security configuration restricts the path to that role. */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/v1/admin")
class AdminCompanyController {

    private final CompanyAdminService service;

    AdminCompanyController(CompanyAdminService service) {
        this.service = service;
    }

    /** Reason of a rejection or suspension. */
    record ReasonRequest(@NotBlank @Size(max = 300) String reason) {
    }

    @Operation(summary = "Counters: pending, active and suspended companies, and users")
    @GetMapping("/summary")
    SummaryDto summary() {
        return service.summary();
    }

    @Operation(summary = "List companies, newest first. 'q' searches by name, RUC, phone, or user name or email")
    @GetMapping("/companies")
    PageResult<AdminCompanyDto> list(@RequestParam(required = false) CompanyStatus status,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return service.list(status, q, page, size);
    }

    @Operation(summary = "Get one company")
    @GetMapping("/companies/{id}")
    AdminCompanyDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @Operation(summary = "Approve a pending or rejected company")
    @PostMapping("/companies/{id}/approve")
    AdminCompanyDto approve(@PathVariable UUID id) {
        return service.approve(id);
    }

    @Operation(summary = "Reject a pending company. The user sees the reason when signing in")
    @PostMapping("/companies/{id}/reject")
    AdminCompanyDto reject(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return service.reject(id, request.reason());
    }

    @Operation(summary = "Suspend an active company. Its sessions stop working at once; the reason is internal")
    @PostMapping("/companies/{id}/suspend")
    AdminCompanyDto suspend(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return service.suspend(id, request.reason());
    }

    @Operation(summary = "Reactivate a suspended company")
    @PostMapping("/companies/{id}/reactivate")
    AdminCompanyDto reactivate(@PathVariable UUID id) {
        return service.reactivate(id);
    }
}
