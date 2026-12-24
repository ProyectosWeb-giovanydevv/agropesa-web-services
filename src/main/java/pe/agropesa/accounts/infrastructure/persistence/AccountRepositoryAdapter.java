package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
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

    /**
     * Stored as the company of the platform administrator. The column is NOT NULL in the databases that already exist
     * and Hibernate does not relax constraints, so the domain {@code null} is translated here.
     */
    static final UUID NO_COMPANY = new UUID(0, 0);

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
    public List<Account> findByCompanies(Collection<UUID> companyIds) {
        return companyIds.isEmpty() ? List.of() : accounts.findByCompanyIdInOrderByCreatedAt(companyIds).stream()
                .map(AccountRepositoryAdapter::toDomain).toList();
    }

    @Override
    public long countCompanyUsers() {
        return accounts.countByCompanyIdNot(NO_COMPANY);
    }

    @Override
    public List<Account> findPlatformAdmins() {
        return accounts.findByRole(AccountRole.PLATFORM_ADMIN).stream().map(AccountRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Account save(Account account) {
        AccountJpa row = accounts.findById(account.id()).orElseGet(AccountJpa::new);
        row.id = account.id();
        row.companyId = account.isPlatformAdmin() ? NO_COMPANY : account.companyId();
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
        row.platformPasswordHash = account.platformPasswordHash();
        accounts.save(row);
        return account;
    }

    private static Account toDomain(AccountJpa row) {
        return Account.restore(row.id, NO_COMPANY.equals(row.companyId) ? null : row.companyId, row.name, new Email(row.email), row.passwordHash,
                row.googleSubject, row.createdAt, row.lastLoginAt,
                roleOf(row.role), isActive(row.active), Boolean.TRUE.equals(row.mustChangePassword),
                row.termsAcceptedAt, row.termsVersion, row.platformPasswordHash);
    }

    private static AccountRole roleOf(AccountRole stored) {
        return stored == null ? AccountRole.ADMIN : stored;
    }

    private static boolean isActive(Boolean stored) {
        return !Boolean.FALSE.equals(stored);
    }
}
