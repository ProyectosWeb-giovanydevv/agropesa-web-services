package pe.agropesa.accounts.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.accounts.application.AccountDtos.RegisterCommand;
import pe.agropesa.accounts.application.AccountDtos.SessionDto;
import pe.agropesa.accounts.application.AuthenticationService;
import pe.agropesa.shared.application.CurrentUser;

/** Sign-up and sign-in endpoints. */
@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthenticationService service;
    private final CurrentUser currentUser;

    AuthController(AuthenticationService service, CurrentUser currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** Sign-up form. */
    record RegisterRequest(@NotBlank @Size(max = 120) String name,
                           @NotBlank @Email @Size(max = 160) String email,
                           @NotBlank @Size(min = 8, max = 100) String password,
                           @NotBlank @Size(max = 150) String companyName,
                           @Size(max = 11) String ruc,
                           @Size(max = 30) String phone,
                           @Size(max = 200) String address,
                           Boolean acceptTerms) {
    }

    /** Email and password sign-in. */
    record LoginRequest(@NotBlank String email, @NotBlank String password) {
    }

    /** Password change. */
    record ChangePasswordRequest(@NotBlank String currentPassword,
                                 @NotBlank @Size(min = 8, max = 100) String newPassword) {
    }

    /** Google sign-in. {@code acceptTerms} is only needed the first time, when the account is created. */
    record GoogleLoginRequest(@NotBlank String idToken, Boolean acceptTerms) {
    }

    @Operation(summary = "Create the administrator account and its company. The company waits for approval, so there is no token yet")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    SessionDto register(@Valid @RequestBody RegisterRequest request) {
        return service.register(new RegisterCommand(request.name(), request.email(), request.password(),
                request.companyName(), request.ruc(), request.phone(), request.address(),
                Boolean.TRUE.equals(request.acceptTerms())));
    }

    @Operation(summary = "Sign in with email and password")
    @PostMapping("/login")
    SessionDto login(@Valid @RequestBody LoginRequest request) {
        return service.login(request.email(), request.password());
    }

    @Operation(summary = "Sign in with Google (send the ID token from Google Identity Services)")
    @PostMapping("/google")
    SessionDto google(@Valid @RequestBody GoogleLoginRequest request) {
        return service.loginWithGoogle(request.idToken(), Boolean.TRUE.equals(request.acceptTerms()));
    }

    @Operation(summary = "Current session data with a renewed token")
    @GetMapping("/me")
    SessionDto me() {
        return service.currentSession(currentUser.accountId());
    }

    @Operation(summary = "Change the own password. Required after signing in with a temporary password")
    @PatchMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        service.changePassword(currentUser.accountId(), request.currentPassword(), request.newPassword());
    }
}
