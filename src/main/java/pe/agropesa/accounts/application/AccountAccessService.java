package pe.agropesa.accounts.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.shared.application.AccountAccess;

/** Implements the access check that the security filter runs on every request. */
@Service
class AccountAccessService implements AccountAccess {

    private final AccountRepository accounts;

    AccountAccessService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Grant> verify(UUID accountId) {
        return accounts.findAccessState(accountId).map(state -> {
            state.ensureAllowed();
            return new Grant(state.role().name(), state.mustChangePassword());
        });
    }
}
