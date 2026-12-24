package pe.agropesa.shared.application;

import java.util.UUID;

/**
 * Port that exposes the authenticated user. Every query is filtered by its company (multi-tenant).
 */
public interface CurrentUser {

    /** @return id of the authenticated account */
    UUID accountId();

    /** @return id of the company (tenant) the account belongs to; fails with 403 for the platform administrator */
    UUID companyId();
}
