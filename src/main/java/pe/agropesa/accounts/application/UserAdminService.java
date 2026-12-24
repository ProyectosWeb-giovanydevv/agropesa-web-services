package pe.agropesa.accounts.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.application.AdminDtos.AdminUserDto;
import pe.agropesa.accounts.application.AdminDtos.TemporaryPasswordDto;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.PasswordHasher;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.NotFoundException;

/** Use cases of the platform administrator over the users of the client companies. */
@Service
public class UserAdminService {

    private final AccountRepository accounts;
    private final CompanyRepository companies;
    private final PasswordHasher passwordHasher;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service with its ports. */
    public UserAdminService(AccountRepository accounts, CompanyRepository companies, PasswordHasher passwordHasher,
                            CurrentUser currentUser, Clock clock) {
        this.accounts = accounts;
        this.companies = companies;
        this.passwordHasher = passwordHasher;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** @return the users of the company, oldest first */
    @Transactional(readOnly = true)
    public List<AdminUserDto> list(UUID companyId) {
        requireCompany(companyId);
        return accounts.findByCompanies(List.of(companyId)).stream().map(AdminUserDto::from).toList();
    }

    /**
     * Creates a user with a temporary password.
     *
     * @param companyId company of the new user
     * @param name      full name
     * @param emailText login email, not used by any other account
     * @return the user and its password, which cannot be read again
     */
    @Transactional
    public TemporaryPasswordDto create(UUID companyId, String name, String emailText) {
        requireCompany(companyId);
        Email email = new Email(emailText);
        if (accounts.findByEmail(email).isPresent()) {
            throw new ConflictException("EMAIL_ALREADY_REGISTERED", "Ya existe una cuenta con ese correo");
        }
        String password = TemporaryPassword.generate();
        Account account = accounts.save(Account.withTemporaryPassword(companyId, name, email,
                passwordHasher.hash(password), LocalDateTime.now(clock)));
        return new TemporaryPasswordDto(AdminUserDto.from(account), password);
    }

    /** Replaces the password of a user with a temporary one. */
    @Transactional
    public TemporaryPasswordDto resetPassword(UUID userId) {
        String password = TemporaryPassword.generate();
        AdminUserDto user = change(userId, account -> account.assignTemporaryPassword(passwordHasher.hash(password)));
        return new TemporaryPasswordDto(user, password);
    }

    /** Deactivates a user, who is blocked on the next request. */
    @Transactional
    public AdminUserDto deactivate(UUID userId) {
        Guard.check(!userId.equals(currentUser.accountId()), "CANNOT_DEACTIVATE_SELF",
                "No puedes desactivar tu propia cuenta");
        return change(userId, Account::deactivate);
    }

    /** Activates a user again. */
    @Transactional
    public AdminUserDto activate(UUID userId) {
        return change(userId, Account::activate);
    }

    /** The platform administrator is managed from the server configuration, so it is not found here. */
    private AdminUserDto change(UUID userId, Consumer<Account> action) {
        Account account = accounts.findById(userId).filter(found -> !found.isPlatformAdmin())
                .orElseThrow(() -> new NotFoundException("USER", "el usuario", userId));
        action.accept(account);
        accounts.save(account);
        return AdminUserDto.from(account);
    }

    private void requireCompany(UUID companyId) {
        if (companies.findById(companyId).isEmpty()) {
            throw new NotFoundException("COMPANY", "la empresa", companyId);
        }
    }
}
