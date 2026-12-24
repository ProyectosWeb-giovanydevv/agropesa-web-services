package pe.agropesa.accounts.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.accounts.application.AdminDtos.AdminUserDto;
import pe.agropesa.accounts.application.AdminDtos.TemporaryPasswordDto;
import pe.agropesa.accounts.application.UserAdminService;

/** Users of the client companies, for the platform administrator. */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/v1/admin")
class AdminUserController {

    private final UserAdminService service;

    AdminUserController(UserAdminService service) {
        this.service = service;
    }

    /** New user form. */
    record NewUserRequest(@NotBlank @Size(max = 120) String name, @NotBlank @Email @Size(max = 160) String email) {
    }

    @Operation(summary = "Users of a company, oldest first")
    @GetMapping("/companies/{id}/users")
    List<AdminUserDto> list(@PathVariable UUID id) {
        return service.list(id);
    }

    @Operation(summary = "Create a user. The temporary password is returned only once")
    @PostMapping("/companies/{id}/users")
    @ResponseStatus(HttpStatus.CREATED)
    TemporaryPasswordDto create(@PathVariable UUID id, @Valid @RequestBody NewUserRequest request) {
        return service.create(id, request.name(), request.email());
    }

    @Operation(summary = "Deactivate a user. Its sessions stop working at once")
    @PostMapping("/users/{id}/deactivate")
    AdminUserDto deactivate(@PathVariable UUID id) {
        return service.deactivate(id);
    }

    @Operation(summary = "Activate a user again")
    @PostMapping("/users/{id}/activate")
    AdminUserDto activate(@PathVariable UUID id) {
        return service.activate(id);
    }

    @Operation(summary = "Reset the password. The temporary password is returned only once")
    @PostMapping("/users/{id}/reset-password")
    TemporaryPasswordDto resetPassword(@PathVariable UUID id) {
        return service.resetPassword(id);
    }
}
