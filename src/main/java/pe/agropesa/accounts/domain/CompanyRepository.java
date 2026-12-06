package pe.agropesa.accounts.domain;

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
     * @param ruc              RUC to look for
     * @param excludeCompanyId company to ignore (the one being edited), or {@code null}
     * @return {@code true} when another company already uses that RUC
     */
    boolean existsByRuc(String ruc, UUID excludeCompanyId);
}
