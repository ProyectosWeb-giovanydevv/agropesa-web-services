package pe.agropesa.accounts.domain;

import java.util.Optional;
import java.util.UUID;

/** Port: the logo is stored apart from {@link Company} so the image is not loaded on every query. */
public interface LogoRepository {

    /** @return the logo of the company, if any */
    Optional<Logo> findByCompany(UUID companyId);

    /** Inserts or replaces the logo of the company. */
    void save(UUID companyId, Logo logo);

    /** Removes the logo of the company, if any. */
    void delete(UUID companyId);
}
