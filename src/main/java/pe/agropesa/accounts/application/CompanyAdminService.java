package pe.agropesa.accounts.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.application.AdminDtos.AdminCompanyDto;
import pe.agropesa.accounts.application.AdminDtos.SummaryDto;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.CompanyRepository.CompanyPage;
import pe.agropesa.accounts.domain.CompanyStatus;
import pe.agropesa.accounts.domain.CompanyUsers;
import pe.agropesa.shared.application.PageResult;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.NotFoundException;

/** Use cases of the platform administrator over the client companies. */
@Service
public class CompanyAdminService {

    private static final int MAX_PAGE_SIZE = 200;

    private final CompanyRepository companies;
    private final AccountRepository accounts;
    private final Clock clock;

    /** Creates the service with its ports. */
    public CompanyAdminService(CompanyRepository companies, AccountRepository accounts, Clock clock) {
        this.companies = companies;
        this.accounts = accounts;
        this.clock = clock;
    }

    /** @return counters of the administration panel */
    @Transactional(readOnly = true)
    public SummaryDto summary() {
        return new SummaryDto(companies.countByStatus(CompanyStatus.PENDING),
                companies.countByStatus(CompanyStatus.ACTIVE), companies.countByStatus(CompanyStatus.SUSPENDED),
                accounts.countCompanyUsers());
    }

    /**
     * @param status only companies with this status, or {@code null} for all
     * @param text   text to find in the name, RUC, phone, or in the name or email of a user; or {@code null}
     * @param page   zero-based page
     * @param size   page size, from 1 to 200
     * @return the companies, newest first
     */
    @Transactional(readOnly = true)
    public PageResult<AdminCompanyDto> list(CompanyStatus status, String text, int page, int size) {
        Guard.check(page >= 0 && size >= 1 && size <= MAX_PAGE_SIZE, "INVALID_PAGINATION", "Paginación inválida");
        CompanyPage found = companies.search(status, text, page, size);
        Map<UUID, List<Account>> users = accounts.findByCompanies(found.content().stream().map(Company::id).toList())
                .stream().collect(Collectors.groupingBy(Account::companyId));
        return new PageResult<>(found.content().stream().map(company -> AdminCompanyDto.from(company,
                CompanyUsers.of(users.getOrDefault(company.id(), List.of())))).toList(),
                page, size, found.total(), (int) Math.ceil(found.total() / (double) size));
    }

    /** @return one company */
    @Transactional(readOnly = true)
    public AdminCompanyDto get(UUID id) {
        return toDto(load(id));
    }

    /** Approves a pending or rejected company. */
    @Transactional
    public AdminCompanyDto approve(UUID id) {
        return change(id, Company::approve);
    }

    /** Rejects a pending company. */
    @Transactional
    public AdminCompanyDto reject(UUID id, String reason) {
        return change(id, (company, now) -> company.reject(reason, now));
    }

    /** Suspends an active company. Its users are blocked on their next request. */
    @Transactional
    public AdminCompanyDto suspend(UUID id, String reason) {
        return change(id, (company, now) -> company.suspend(reason, now));
    }

    /** Reactivates a suspended company. */
    @Transactional
    public AdminCompanyDto reactivate(UUID id) {
        return change(id, Company::reactivate);
    }

    private AdminCompanyDto change(UUID id, BiConsumer<Company, LocalDateTime> action) {
        Company company = load(id);
        action.accept(company, LocalDateTime.now(clock));
        companies.save(company);
        return toDto(company);
    }

    private AdminCompanyDto toDto(Company company) {
        return AdminCompanyDto.from(company, CompanyUsers.of(accounts.findByCompanies(List.of(company.id()))));
    }

    private Company load(UUID id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("COMPANY", "la empresa", id));
    }
}
