package pe.agropesa;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.agropesa.accounts.domain.AccountRepository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Email;
import pe.agropesa.accounts.domain.ExternalIdentity;
import pe.agropesa.accounts.domain.ExternalIdentityVerifier;

/** Google sign-in with a simulated Google: terms, approval and return of an existing user. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleSignInTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    AccountRepository accounts;
    @Autowired
    CompanyRepository companies;
    @MockitoBean
    ExternalIdentityVerifier google;

    Email email;

    @BeforeEach
    void simulateGoogle() {
        email = new Email("google+" + UUID.randomUUID() + "@gmail.com");
        when(google.isConfigured()).thenReturn(true);
        when(google.verify(anyString())).thenReturn(new ExternalIdentity(UUID.randomUUID().toString(), email, "Rosa", true));
    }

    ResultActions signIn(String extra) throws Exception {
        return mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                .content("{\"idToken\":\"token\"" + extra + "}"));
    }

    @Test
    void theFirstSignInCreatesAPendingCompanyAndTheNextOnesDoNotAskForTheTerms() throws Exception {
        signIn("").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("TERMS_NOT_ACCEPTED"));

        signIn(",\"acceptTerms\":true").andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isEmpty())
                .andExpect(jsonPath("$.user.termsVersion").value("2026-12-24"))
                .andExpect(jsonPath("$.company.status").value("PENDING"))
                .andExpect(jsonPath("$.company.profileComplete").value(false));
        signIn("").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("COMPANY_PENDING"));

        Company company = companies.findById(accounts.findByEmail(email).orElseThrow().companyId()).orElseThrow();
        company.approve(LocalDateTime.of(2026, 12, 24, 9, 0));
        companies.save(company);
        signIn("").andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
    }
}
