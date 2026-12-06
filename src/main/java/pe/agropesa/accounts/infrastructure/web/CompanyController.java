package pe.agropesa.accounts.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.agropesa.accounts.application.AccountDtos.CompanyDto;
import pe.agropesa.accounts.application.AccountDtos.CompanyProfileCommand;
import pe.agropesa.accounts.application.CompanyService;

/** Company profile and logo endpoints. */
@Tag(name = "Company")
@RestController
@RequestMapping("/api/v1/company")
class CompanyController {

    private final CompanyService service;

    CompanyController(CompanyService service) {
        this.service = service;
    }

    /** Business data form. */
    record CompanyProfileRequest(@NotBlank @Size(max = 150) String companyName, @Size(max = 11) String ruc,
                                 @Size(max = 30) String phone, @Size(max = 200) String address) {
    }

    @Operation(summary = "Company profile")
    @GetMapping
    CompanyDto get() {
        return service.get();
    }

    @Operation(summary = "Update name, RUC, phone and address (printed on the reports)")
    @PutMapping
    CompanyDto update(@Valid @RequestBody CompanyProfileRequest request) {
        return service.update(new CompanyProfileCommand(request.companyName(), request.ruc(), request.phone(),
                request.address()));
    }

    @Operation(summary = "Upload the logo (PNG or JPG, up to 1 MB). Multipart field: 'file'")
    @PutMapping(path = "/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void uploadLogo(@RequestParam("file") MultipartFile file) throws IOException {
        service.changeLogo(file.getBytes());
    }

    @Operation(summary = "Download the logo")
    @GetMapping("/logo")
    ResponseEntity<byte[]> logo() {
        return service.logo()
                .map(logo -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(logo.contentType()))
                        .cacheControl(CacheControl.noCache())
                        .body(logo.content()))
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "Remove the logo")
    @DeleteMapping("/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeLogo() {
        service.removeLogo();
    }
}
