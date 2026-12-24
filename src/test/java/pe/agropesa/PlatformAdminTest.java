package pe.agropesa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pe.agropesa.accounts.application.PlatformAdminService;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.shared.domain.BusinessRuleException;

/** The platform administrator: created from the configuration and kept away from the data of the companies. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlatformAdminTest {

    private static final String OTHER_PASSWORD = "another-owner-2027";

    @Autowired
    MockMvc mvc;
    @Autowired
    PlatformAdminService service;
    @Autowired
    AccountRepository accounts;
    @Value("${app.platform-admin.email}")
    String email;
    @Value("${app.platform-admin.password}")
    String password;

    /** Leaves the configured password in place for the next test. */
    @AfterEach
    void restore() {
        service.ensure(email, OTHER_PASSWORD);
        service.ensure(email, password);
    }

    ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    String token() throws Exception {
        return JsonPath.read(login(email, password).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(), "$.token");
    }

    Account admin() {
        return accounts.findByEmail(new Email(email)).orElseThrow();
    }

    @Test
    void signsInWithoutCompany() throws Exception {
        login(email, password).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("PLATFORM_ADMIN"))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false))
                .andExpect(jsonPath("$.company").isEmpty());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token())).andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty()).andExpect(jsonPath("$.company").isEmpty());
    }

    @Test
    void cannotUseTheEndpointsOfTheCompanies() throws Exception {
        String token = token();
        List<MockHttpServletRequestBuilder> requests = List.of(get("/api/v1/company"), put("/api/v1/company"),
                get("/api/v1/company/logo"), get("/api/v1/suppliers"), get("/api/v1/buyers"), get("/api/v1/factories"),
                get("/api/v1/products"), post("/api/v1/purchases"), get("/api/v1/purchases"), get("/api/v1/sales"),
                get("/api/v1/factory/pending"), get("/api/v1/factory/sales"), get("/api/v1/inventory"),
                get("/api/v1/dashboard"), get("/api/v1/reports/SUMMARY"));
        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
                    .content("{}")).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_ONLY_ADMIN"));
        }
    }

    @Test
    void aRestartKeepsThePasswordChosenByTheAdministrator() throws Exception {
        mvc.perform(patch("/api/v1/auth/me/password").header("Authorization", "Bearer " + token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + password + "\",\"newPassword\":\"chosen-by-me-1\"}"))
                .andExpect(status().isNoContent());
        service.ensure(email, password); // same configuration
        login(email, "chosen-by-me-1").andExpect(status().isOk());
        login(email, password).andExpect(status().isUnauthorized());

        service.ensure(email, OTHER_PASSWORD); // the configuration changed
        login(email, OTHER_PASSWORD).andExpect(status().isOk());
        login(email, "chosen-by-me-1").andExpect(status().isUnauthorized());
        assertThat(admin().platformPasswordHash()).startsWith("$2").doesNotContain(OTHER_PASSWORD);
    }

    @Test
    void changingTheEmailReplacesTheAdministrator() throws Exception {
        String oldToken = token();
        service.ensure("new-owner@agropesa.test", password);
        assertThat(admin().active()).isFalse();
        login("new-owner@agropesa.test", password).andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("USER_INACTIVE"));
        service.ensure(email, password);
        assertThat(admin().active()).isTrue();
    }

    @Test
    void neverTakesTheAccountOfACompany() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Rosa","email":"rosa@agropesa.test","password":"maracuya2026","companyName":"Acopio Rosa",
                 "acceptTerms":true}""")).andExpect(status().isCreated());
        assertThatThrownBy(() -> service.ensure("rosa@agropesa.test", password))
                .isInstanceOfSatisfying(BusinessRuleException.class,
                        e -> assertThat(e.code()).isEqualTo("PLATFORM_ADMIN_EMAIL_IN_USE"));
        assertThatThrownBy(() -> service.ensure(email, "weak")).isInstanceOf(BusinessRuleException.class);
        assertThat(accounts.findByEmail(new Email("rosa@agropesa.test")).orElseThrow().isPlatformAdmin()).isFalse();
        assertThat(admin().active()).isTrue();
    }
}
