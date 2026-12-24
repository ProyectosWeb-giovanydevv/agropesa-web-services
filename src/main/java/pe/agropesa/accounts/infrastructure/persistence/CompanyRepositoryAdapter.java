package pe.agropesa.accounts.infrastructure.persistence;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.CompanyStatus;
import pe.agropesa.accounts.domain.Ruc;

/** Persistence adapter of {@link Company}. */
@Repository
class CompanyRepositoryAdapter implements CompanyRepository {

    private final SpringDataCompanies companies;

    CompanyRepositoryAdapter(SpringDataCompanies companies) {
        this.companies = companies;
    }

    @Override
    public Optional<Company> findById(UUID id) {
        return companies.findById(id).map(CompanyRepositoryAdapter::toDomain);
    }

    @Override
    public boolean existsByRuc(String ruc, UUID excludeCompanyId) {
        return excludeCompanyId == null
                ? companies.existsByRuc(ruc)
                : companies.existsByRucAndIdNot(ruc, excludeCompanyId);
    }

    @Override
    public Company save(Company company) {
        CompanyJpa row = companies.findById(company.id()).orElseGet(CompanyJpa::new);
        row.id = company.id();
        row.name = company.name();
        row.ruc = company.ruc() == null ? null : company.ruc().number();
        row.phone = company.phone();
        row.address = company.address();
        row.profileComplete = company.profileComplete();
        row.createdAt = company.createdAt();
        row.status = company.status();
        row.statusReason = company.statusReason();
        row.statusChangedAt = company.statusChangedAt();
        row.approvedAt = company.approvedAt();
        companies.save(row);
        return company;
    }

    @Override
    public CompanyPage search(CompanyStatus status, String text, int page, int size) {
        Page<CompanyJpa> found = companies.findAll(matches(status, text),
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))));
        return new CompanyPage(found.map(CompanyRepositoryAdapter::toDomain).getContent(), found.getTotalElements());
    }

    @Override
    public long countByStatus(CompanyStatus status) {
        return companies.count(matches(status, null));
    }

    private static Specification<CompanyJpa> matches(CompanyStatus status, String text) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                Predicate same = cb.equal(root.get("status"), status);
                predicates.add(status == CompanyStatus.ACTIVE ? cb.or(same, cb.isNull(root.get("status"))) : same);
            }
            if (text != null && !text.isBlank()) {
                String pattern = "%" + text.strip().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
                Subquery<UUID> users = query.subquery(UUID.class);
                Root<AccountJpa> user = users.from(AccountJpa.class);
                users.select(user.get("id")).where(cb.equal(user.get("companyId"), root.get("id")),
                        cb.or(cb.like(cb.lower(user.get("name")), pattern), cb.like(user.get("email"), pattern)));
                predicates.add(cb.or(cb.like(cb.lower(root.get("name")), pattern), cb.like(root.get("ruc"), pattern),
                        cb.like(root.get("phone"), pattern), cb.exists(users)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static Company toDomain(CompanyJpa row) {
        return Company.restore(row.id, row.name, row.ruc == null ? null : new Ruc(row.ruc), row.phone, row.address,
                row.profileComplete, row.createdAt, statusOf(row.status),
                row.statusReason, row.statusChangedAt, row.approvedAt);
    }

    /** Companies created before the status existed have {@code null} and are active. */
    static CompanyStatus statusOf(CompanyStatus stored) {
        return stored == null ? CompanyStatus.ACTIVE : stored;
    }
}
