package pe.agropesa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Email;

/** Who can sign in, and how a block takes effect on tokens that were already issued. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountAccessTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);

    @Autowired
    MockMvc mvc;
    @Autowired
    CompanyRepository companies;
    @Autowired
    AccountRepository accounts;
    @Autowired
    JdbcTemplate jdbc;

    String email;
    UUID companyId;

    @BeforeEach
    void signUp() throws Exception {
        email = "user+" + UUID.randomUUID() + "@correo.pe";
        String session = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Rosa","email":"%s","password":"maracuya2026","companyName":"Acopio Rosa","acceptTerms":true}"""
                        .formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isEmpty()).andExpect(jsonPath("$.expiresAt").isEmpty())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.company.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        companyId = UUID.fromString(JsonPath.read(session, "$.company.id"));
    }

    void company(Consumer<Company> change) {
        Company company = companies.findById(companyId).orElseThrow();
        change.accept(company);
        companies.save(company);
    }

    void account(Consumer<Account> change) {
        Account account = accounts.findByEmail(new Email(email)).orElseThrow();
        change.accept(account);
        accounts.save(account);
    }

    ResultActions login() throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"maracuya2026\"}"));
    }

    String token() throws Exception {
        return JsonPath.read(login().andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.token");
    }

    ResultActions suppliers(String token) throws Exception {
        return mvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + token));
    }

    static void forbidden(ResultActions result, String code) throws Exception {
        result.andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value(code));
    }

    @Test
    void pendingAndRejectedCompaniesCannotSignIn() throws Exception {
        forbidden(login().andExpect(jsonPath("$.detail").value(Matchers.startsWith("Tu cuenta está en revisión"))),
                "COMPANY_PENDING");
        assertThat(accounts.findByEmail(new Email(email)).orElseThrow().lastLoginAt()).isNull();
        // The status is only told to who knows the password
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"otra-clave1\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        company(company -> company.reject("RUC \"dudoso\"", NOW));
        forbidden(login().andExpect(jsonPath("$.detail").value(Matchers.containsString("RUC \"dudoso\""))),
                "COMPANY_REJECTED");
    }

    @Test
    void suspendingBlocksTheTokensAlreadyIssued() throws Exception {
        company(company -> company.approve(NOW));
        String token = token();
        assertThat(accounts.findByEmail(new Email(email)).orElseThrow().lastLoginAt()).isNotNull();
        suppliers(token).andExpect(status().isOk());

        company(company -> company.suspend("Falta de pago", NOW));
        forbidden(suppliers(token), "COMPANY_SUSPENDED");
        forbidden(mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)), "COMPANY_SUSPENDED");
        forbidden(login(), "COMPANY_SUSPENDED");

        company(company -> company.reactivate(NOW));
        suppliers(token).andExpect(status().isOk());
    }

    @Test
    void deactivatedUsersAreBlockedAtOnce() throws Exception {
        company(company -> company.approve(NOW));
        String token = token();
        account(Account::deactivate);
        forbidden(suppliers(token), "USER_INACTIVE");
        forbidden(login(), "USER_INACTIVE");
        // A blocked token does not prevent signing in with another account from the same browser
        mvc.perform(post("/api/v1/auth/login").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@correo.pe\",\"password\":\"maracuya2026\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        account(Account::activate);
        suppliers(token).andExpect(status().isOk());
    }

    @Test
    void tokensOfDeletedAccountsAnswer401() throws Exception {
        company(company -> company.approve(NOW));
        String token = token();
        jdbc.update("delete from account where email = ?", email);
        suppliers(token).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void signingUpRequiresAcceptingTheTerms() throws Exception {
        for (String terms : List.of("", ",\"acceptTerms\":false", ",\"acceptTerms\":null")) {
            mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                            {"name":"X","email":"terms+%s","password":"maracuya2026","companyName":"Y"%s}"""
                            .formatted(email, terms)))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("TERMS_NOT_ACCEPTED"))
                    .andExpect(jsonPath("$.detail")
                            .value("Debes aceptar los Términos y Condiciones y la Política de Privacidad"));
        }
        assertThat(accounts.findByEmail(new Email("terms+" + email))).isEmpty();
        Account account = accounts.findByEmail(new Email(email)).orElseThrow();
        assertThat(account.termsVersion()).isEqualTo("2026-12-24");
        assertThat(account.termsAcceptedAt()).isNotNull();
        company(company -> company.approve(NOW));
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token()))
                .andExpect(jsonPath("$.user.termsVersion").value("2026-12-24"));
    }

    ResultActions changePassword(String token, String current, String next) throws Exception {
        return mvc.perform(patch("/api/v1/auth/me/password").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}"));
    }

    @Test
    void aTemporaryPasswordOnlyAllowsChangingIt() throws Exception {
        company(company -> company.approve(NOW));
        account(account -> account.assignTemporaryPassword(account.passwordHash()));
        String token = JsonPath.read(login().andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true))
                .andReturn().getResponse().getContentAsString(), "$.token");
        forbidden(suppliers(token), "PASSWORD_CHANGE_REQUIRED");
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        changePassword(token, "otra-clave1", "nueva-clave1").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INCORRECT"));
        changePassword(token, "maracuya2026", "solamenteletras").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));
        changePassword(token, "maracuya2026", "maracuya2026").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PASSWORD_UNCHANGED"));
        changePassword(token, "maracuya2026", "nueva-clave1").andExpect(status().isNoContent());

        suppliers(token).andExpect(status().isOk());
        login().andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"nueva-clave1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.mustChangePassword").value(false));
    }

    /** Rows written by version 1.0 have null in the columns added later. */
    @Test
    void companiesOlderThanTheStatusKeepWorking() throws Exception {
        jdbc.update("update company set status = null, status_changed_at = null where id = ?", companyId);
        jdbc.update("""
                update account set role = null, active = null, must_change_password = null, terms_accepted_at = null,
                terms_version = null where email = ?""", email);
        String token = token();
        suppliers(token).andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.user.termsVersion").isEmpty())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false))
                .andExpect(jsonPath("$.company.status").value("ACTIVE"));
    }
}
