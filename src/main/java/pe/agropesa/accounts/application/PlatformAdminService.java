package pe.agropesa.accounts.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.PasswordHasher;
import pe.agropesa.accounts.domain.PasswordPolicy;
import pe.agropesa.shared.domain.BusinessRuleException;

/** Keeps the platform administrator in line with the server configuration, which is its only source. */
@Service
public class PlatformAdminService {

    private static final Logger log = LoggerFactory.getLogger(PlatformAdminService.class);
    private static final String NAME = "Superadministrador";

    private final AccountRepository accounts;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    /** Creates the service with its ports. */
    public PlatformAdminService(AccountRepository accounts, PasswordHasher passwordHasher, Clock clock) {
        this.accounts = accounts;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    /**
     * Creates the administrator, or enables it again. The password is only replaced when the configured one is not the
     * last one applied. Any other platform administrator (an earlier email) is deactivated.
     *
     * @param emailText configured email
     * @param password  configured password
     * @throws BusinessRuleException when the email or the password are not valid, or when the email already belongs to
     *                               a user of a company: converting it would leave that company without its user
     */
    @Transactional
    public void ensure(String emailText, String password) {
        Email email = new Email(emailText);
        PasswordPolicy.check(password);
        Optional<Account> existing = accounts.findByEmail(email);
        if (existing.isPresent() && !existing.get().isPlatformAdmin()) {
            throw new BusinessRuleException("PLATFORM_ADMIN_EMAIL_IN_USE",
                    "PLATFORM_ADMIN_EMAIL already belongs to a user of a company. Use another email");
        }
        for (Account other : accounts.findPlatformAdmins()) {
            if (!other.email().equals(email) && other.active()) {
                other.deactivate();
                accounts.save(other);
                log.info("Earlier platform administrator deactivated");
            }
        }
        if (existing.isEmpty()) {
            accounts.save(Account.platformAdmin(NAME, email, passwordHasher.hash(password), LocalDateTime.now(clock)));
            log.info("Platform administrator created");
            return;
        }
        Account admin = existing.get();
        admin.activate();
        if (!passwordHasher.matches(password, admin.platformPasswordHash())) {
            admin.applyPlatformPassword(passwordHasher.hash(password));
            log.info("Platform administrator password updated from the configuration");
        }
        accounts.save(admin);
    }
}
