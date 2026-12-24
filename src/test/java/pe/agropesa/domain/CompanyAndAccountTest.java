package pe.agropesa.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRole;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyStatus;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.shared.domain.BusinessRuleException;

/** Rules of the company status and of the accounts. */
class CompanyAndAccountTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);

    private static Company pending() {
        return Company.register("Acopio Pérez", null, null, null, NOW);
    }

    private static void assertInvalidTransition(ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(BusinessRuleException.class,
                e -> assertThat(e.code()).isEqualTo("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void newCompaniesWaitForApproval() {
        assertThat(pending().status()).isEqualTo(CompanyStatus.PENDING);
        assertThat(Company.provisional("Rosa", NOW).status()).isEqualTo(CompanyStatus.PENDING);
        assertThat(pending().approvedAt()).isNull();
    }

    @Test
    void approveSuspendAndReactivate() {
        Company company = pending();
        company.approve(NOW.plusHours(1));
        assertThat(company.status()).isEqualTo(CompanyStatus.ACTIVE);
        assertThat(company.approvedAt()).isEqualTo(NOW.plusHours(1));

        company.suspend(" No pagó diciembre ", NOW.plusDays(1));
        assertThat(company.status()).isEqualTo(CompanyStatus.SUSPENDED);
        assertThat(company.statusReason()).isEqualTo("No pagó diciembre");
        assertThat(company.statusChangedAt()).isEqualTo(NOW.plusDays(1));

        company.reactivate(NOW.plusDays(2));
        assertThat(company.status()).isEqualTo(CompanyStatus.ACTIVE);
        assertThat(company.statusReason()).isNull();
        assertThat(company.approvedAt()).isEqualTo(NOW.plusHours(1));
    }

    @Test
    void aRejectedRequestCanBeApprovedLater() {
        Company company = pending();
        company.reject("Datos incompletos", NOW);
        assertThat(company.status()).isEqualTo(CompanyStatus.REJECTED);
        assertThat(company.statusReason()).isEqualTo("Datos incompletos");
        company.approve(NOW);
        assertThat(company.status()).isEqualTo(CompanyStatus.ACTIVE);
        assertThat(company.statusReason()).isNull();
    }

    @Test
    void invalidTransitionsAreRejected() {
        Company company = pending();
        assertInvalidTransition(() -> company.suspend("x", NOW));
        assertInvalidTransition(() -> company.reactivate(NOW));
        company.approve(NOW);
        assertInvalidTransition(() -> company.approve(NOW));
        assertInvalidTransition(() -> company.reject("x", NOW));
        assertInvalidTransition(() -> company.reactivate(NOW));
        company.suspend("x", NOW);
        assertInvalidTransition(() -> company.approve(NOW));
        assertInvalidTransition(() -> company.suspend("x", NOW));
    }

    @Test
    void rejectingAndSuspendingNeedAReason() {
        assertThatThrownBy(() -> pending().reject(" ", NOW)).hasMessageContaining("motivo");
        Company company = pending();
        company.approve(NOW);
        assertThatThrownBy(() -> company.suspend(null, NOW)).hasMessageContaining("motivo");
        assertThat(company.status()).isEqualTo(CompanyStatus.ACTIVE);
    }

    @Test
    void temporaryPasswordsMustBeChanged() {
        Account account = Account.withTemporaryPassword(UUID.randomUUID(), "Rosa", new Email("rosa@correo.pe"), "hash", NOW);
        assertThat(account.role()).isEqualTo(AccountRole.ADMIN);
        assertThat(account.active()).isTrue();
        assertThat(account.lastLoginAt()).isNull();
        assertThat(account.mustChangePassword()).isTrue();
        account.changePassword("other");
        assertThat(account.mustChangePassword()).isFalse();
        account.assignTemporaryPassword("temporary");
        assertThat(account.mustChangePassword()).isTrue();
        assertThat(account.passwordHash()).isEqualTo("temporary");
        account.deactivate();
        assertThat(account.active()).isFalse();
        account.activate();
        assertThat(account.active()).isTrue();
    }
}
