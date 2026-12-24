package pe.agropesa.accounts.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.application.AccountDtos.CompanyDto;
import pe.agropesa.accounts.application.AccountDtos.RegisterCommand;
import pe.agropesa.accounts.application.AccountDtos.SessionDto;
import pe.agropesa.accounts.application.AccountDtos.UserDto;
import pe.agropesa.accounts.domain.AccessState;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRegistered;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.ExternalIdentity;
import pe.agropesa.accounts.domain.ExternalIdentityVerifier;
import pe.agropesa.accounts.domain.InvalidCredentialsException;
import pe.agropesa.accounts.domain.LogoRepository;
import pe.agropesa.accounts.domain.PasswordHasher;
import pe.agropesa.accounts.domain.PasswordPolicy;
import pe.agropesa.accounts.domain.Ruc;
import pe.agropesa.accounts.domain.ServiceUnavailableException;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.ForbiddenException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.NotFoundException;

/** Use cases: sign up, sign in with email and password, sign in with Google, read the current session
 * and change the password. */
@Service
public class AuthenticationService {

    private final AccountRepository accounts;
    private final CompanyRepository companies;
    private final LogoRepository logos;
    private final PasswordHasher passwordHasher;
    private final ExternalIdentityVerifier google;
    private final TokenIssuer tokenIssuer;
    private final LegalProperties legal;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Creates the service with its ports. */
    public AuthenticationService(AccountRepository accounts, CompanyRepository companies, LogoRepository logos,
                                 PasswordHasher passwordHasher, ExternalIdentityVerifier google,
                                 TokenIssuer tokenIssuer, LegalProperties legal, ApplicationEventPublisher events,
                                 Clock clock) {
        this.accounts = accounts;
        this.companies = companies;
        this.logos = logos;
        this.passwordHasher = passwordHasher;
        this.google = google;
        this.tokenIssuer = tokenIssuer;
        this.legal = legal;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Creates the administrator account and its company, then publishes {@link CompanyRegistered}.
     *
     * @param command sign-up data
     * @return the new account and company, without token: the company waits for approval
     */
    @Transactional
    public SessionDto register(RegisterCommand command) {
        requireTerms(command.acceptTerms());
        Email email = new Email(command.email());
        if (accounts.findByEmail(email).isPresent()) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "Ya existe una cuenta con ese correo");
        }
        PasswordPolicy.check(command.password());
        Ruc ruc = Ruc.optional(command.ruc());
        if (ruc != null && companies.existsByRuc(ruc.number(), null)) {
            throw new ConflictException("RUC_ALREADY_REGISTERED", "Ya hay una empresa registrada con ese RUC");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        Company company = companies.save(Company.register(command.companyName(), ruc, command.phone(),
                command.address(), now));
        Account account = Account.withPassword(company.id(), command.name(), email,
                passwordHasher.hash(command.password()), now);
        account.acceptTerms(legal.termsVersion(), now);
        accounts.save(account);
        events.publishEvent(new CompanyRegistered(company.id(), clock.instant()));
        return withoutToken(account, company);
    }

    /**
     * Signs in with email and password.
     *
     * @param emailText typed email
     * @param password  typed password
     * @return a new session
     * @throws InvalidCredentialsException when the email or the password are wrong
     * @throws ForbiddenException          when the user is deactivated or the company is not active
     */
    @Transactional
    public SessionDto login(String emailText, String password) {
        Email email;
        try {
            email = new Email(emailText);
        } catch (RuntimeException e) {
            throw new InvalidCredentialsException();
        }
        Account account = accounts.findByEmail(email).orElseThrow(InvalidCredentialsException::new);
        if (!account.hasPassword()) {
            throw new InvalidCredentialsException("Esta cuenta se creó con Google: inicia sesión con Google");
        }
        if (password == null || !passwordHasher.matches(password, account.passwordHash())) {
            throw new InvalidCredentialsException();
        }
        return signIn(account, LocalDateTime.now(clock));
    }

    /**
     * Signs in with Google. A known subject signs in; a verified email that already has an account gets Google
     * linked; otherwise a new account is created with a provisional company ({@code profileComplete=false})
     * that the client must complete, and it waits for approval like any other sign-up.
     *
     * @param idToken     ID token from Google Identity Services
     * @param acceptTerms whether the user accepted the terms; only needed to create an account
     * @return a session, without token when the account was just created
     * @throws ForbiddenException when the user is deactivated or the company is not active
     */
    @Transactional
    public SessionDto loginWithGoogle(String idToken, boolean acceptTerms) {
        if (!google.isConfigured()) {
            throw new ServiceUnavailableException("GOOGLE_NOT_CONFIGURED",
                    "El inicio de sesión con Google no está configurado en el servidor");
        }
        ExternalIdentity identity = google.verify(idToken);
        LocalDateTime now = LocalDateTime.now(clock);

        Optional<Account> bySubject = accounts.findByGoogleSubject(identity.subject());
        if (bySubject.isPresent()) {
            return signIn(bySubject.get(), now);
        }
        if (!identity.emailVerified()) {
            throw new InvalidCredentialsException("Tu correo de Google no está verificado");
        }
        Optional<Account> byEmail = accounts.findByEmail(identity.email());
        if (byEmail.isPresent()) {
            Account account = byEmail.get();
            account.linkGoogle(identity.subject());
            return signIn(account, now);
        }
        requireTerms(acceptTerms);
        String name = identity.name() == null || identity.name().isBlank() ? identity.email().value() : identity.name();
        Company company = companies.save(Company.provisional(name, now));
        Account account = Account.withGoogle(company.id(), name, identity.email(), identity.subject(), now);
        account.acceptTerms(legal.termsVersion(), now);
        accounts.save(account);
        events.publishEvent(new CompanyRegistered(company.id(), clock.instant()));
        return withoutToken(account, company);
    }

    /**
     * @param accountId authenticated account
     * @return the current session with a renewed token
     */
    @Transactional(readOnly = true)
    public SessionDto currentSession(UUID accountId) {
        Account account = load(accountId);
        return session(account, account.isPlatformAdmin() ? null : companyOf(account));
    }

    /**
     * Changes the password of the signed-in user. A temporary password stops being temporary.
     *
     * @param accountId       authenticated account
     * @param currentPassword password in use
     * @param newPassword     new password, with the same rules as in the sign-up
     */
    @Transactional
    public void changePassword(UUID accountId, String currentPassword, String newPassword) {
        Account account = load(accountId);
        Guard.check(account.hasPassword(), "PASSWORD_NOT_SET",
                "Esta cuenta inicia sesión con Google y no tiene contraseña");
        Guard.check(passwordHasher.matches(currentPassword, account.passwordHash()), "CURRENT_PASSWORD_INCORRECT",
                "La contraseña actual no es correcta");
        PasswordPolicy.check(newPassword);
        Guard.check(!newPassword.equals(currentPassword), "PASSWORD_UNCHANGED",
                "La nueva contraseña debe ser distinta de la actual");
        account.changePassword(passwordHasher.hash(newPassword));
        accounts.save(account);
    }

    private SessionDto signIn(Account account, LocalDateTime now) {
        Company company = account.isPlatformAdmin() ? null : companyOf(account);
        AccessState.of(account, company).ensureAllowed();
        account.recordLogin(now);
        accounts.save(account);
        return session(account, company);
    }

    private Company companyOf(Account account) {
        return companies.findById(account.companyId())
                .orElseThrow(() -> new NotFoundException("COMPANY", "la empresa", account.companyId()));
    }

    private static SessionDto withoutToken(Account account, Company company) {
        return new SessionDto(null, "Bearer", null, UserDto.from(account), CompanyDto.from(company, false));
    }

    private SessionDto session(Account account, Company company) {
        TokenIssuer.IssuedToken token = tokenIssuer.issue(account.id(), account.companyId(), account.email().value(),
                account.role());
        return new SessionDto(token.token(), "Bearer", token.expiresAt(), UserDto.from(account),
                company == null ? null : CompanyDto.from(company, logos.findByCompany(company.id()).isPresent()));
    }

    private static void requireTerms(boolean accepted) {
        Guard.check(accepted, "TERMS_NOT_ACCEPTED",
                "Debes aceptar los Términos y Condiciones y la Política de Privacidad");
    }

    private Account load(UUID accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> new NotFoundException("ACCOUNT", "la cuenta", accountId));
    }
}
