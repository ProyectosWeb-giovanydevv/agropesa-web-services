package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import pe.agropesa.accounts.domain.AccessState;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.AccountRole;
import pe.agropesa.accounts.domain.Email;

/** Persistence adapter (Repository + Data Mapper): translates between JPA and the domain. */
@Repository
class AccountRepositoryAdapter implements AccountRepository {

    private final SpringDataAccounts accounts;

    AccountRepositoryAdapter(SpringDataAccounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public Optional<Account> findById(UUID id) {
        return accounts.findById(id).map(AccountRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Account> findByEmail(Email email) {
        return accounts.findByEmail(email.value()).map(AccountRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Account> findByGoogleSubject(String subject) {
        return accounts.findByGoogleSubject(subject).map(AccountRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<AccessState> findAccessState(UUID id) {
        return accounts.findAccessRow(id).map(row -> new AccessState(roleOf(row.getRole()), isActive(row.getActive()),
                Boolean.TRUE.equals(row.getMustChangePassword()), CompanyRepositoryAdapter.statusOf(row.getStatus()), row.getStatusReason()));
    }

    @Override
    public Account save(Account account) {
        AccountJpa row = accounts.findById(account.id()).orElseGet(AccountJpa::new);
        row.id = account.id();
        row.companyId = account.companyId();
        row.name = account.name();
        row.email = account.email().value();
        row.passwordHash = account.passwordHash();
        row.googleSubject = account.googleSubject();
        row.createdAt = account.createdAt();
        row.lastLoginAt = account.lastLoginAt();
        row.role = account.role();
        row.active = account.active();
        row.mustChangePassword = account.mustChangePassword();
        row.termsAcceptedAt = account.termsAcceptedAt();
        row.termsVersion = account.termsVersion();
        accounts.save(row);
        return account;
    }

    private static Account toDomain(AccountJpa row) {
        return Account.restore(row.id, row.companyId, row.name, new Email(row.email), row.passwordHash,
                row.googleSubject, row.createdAt, row.lastLoginAt,
                roleOf(row.role), isActive(row.active), Boolean.TRUE.equals(row.mustChangePassword),
                row.termsAcceptedAt, row.termsVersion);
    }

    private static AccountRole roleOf(AccountRole stored) {
        return stored == null ? AccountRole.ADMIN : stored;
    }

    private static boolean isActive(Boolean stored) {
        return !Boolean.FALSE.equals(stored);
    }
}
