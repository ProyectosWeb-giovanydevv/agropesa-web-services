package pe.agropesa.purchases.domain;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

/**
 * Port: which lots (purchase lines) were already settled by a factory sale? Implemented by an anti-corruption
 * layer towards the sales context, so the purchases domain does not depend on sales.
 */
public interface SettledLots {

    /**
     * @param companyId company
     * @param lineIds   lines to check
     * @return the subset already settled
     */
    Set<UUID> settledAmong(UUID companyId, Collection<UUID> lineIds);
}
