package pe.agropesa.accounts.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: persistence of {@link Company}. */
public interface CompanyRepository {

    /** @return the company with that id, if any */
    Optional<Company> findById(UUID id);

    /**
     * Inserts or updates the company.
     *
     * @param company company to store
     * @return the stored company
     */
    Company save(Company company);

    /**
     * @param status only companies with this status, or {@code null} for all
     * @param text   text to find in the company or in its users, or {@code null}
     * @param page   zero-based page
     * @param size   page size
     * @return the companies, newest first
     */
    CompanyPage search(CompanyStatus status, String text, int page, int size);

    /** @return number of companies with that status */
    long countByStatus(CompanyStatus status);

    /**
     * @param ruc              RUC to look for
     * @param excludeCompanyId company to ignore (the one being edited), or {@code null}
     * @return {@code true} when another company already uses that RUC
     */
    boolean existsByRuc(String ruc, UUID excludeCompanyId);

    /**
     * One page of a search.
     *
     * @param content companies of the page
     * @param total   companies in every page
     */
    record CompanyPage(List<Company> content, long total) {
    }
}
