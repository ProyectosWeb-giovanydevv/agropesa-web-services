package pe.agropesa.partners.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: persistence of {@link Partner}. Every method is scoped to one company. */
public interface PartnerRepository {

    /** @return the partner with that id and type, if any */
    Optional<Partner> findById(UUID companyId, PartnerType type, UUID id);

    /** @return the partner with that id, whatever its type */
    Optional<Partner> findByIdAnyType(UUID companyId, UUID id);

    /**
     * @param active {@code null} returns all; otherwise only active or only deactivated partners
     * @param text   optional text searched in the name or the document
     * @return matching partners, active first and then by name
     */
    List<Partner> search(UUID companyId, PartnerType type, Boolean active, String text);

    /** @return {@code true} when another partner of the same type already has that document */
    boolean existsDocument(UUID companyId, PartnerType type, String document, UUID excludeId);

    /** @return the partners with those ids */
    List<Partner> findByIds(UUID companyId, Collection<UUID> ids);

    /**
     * Inserts or updates the partner.
     *
     * @return the stored partner
     */
    Partner save(Partner partner);
}
