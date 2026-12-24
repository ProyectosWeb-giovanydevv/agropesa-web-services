package pe.agropesa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** The platform administrator manages companies and users through the API, as the administration panel does. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminApiTest {

    private static final String ADMIN = "/api/v1/admin";
    private static final String PASSWORD = "maracuya2026";

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Value("${app.platform-admin.email}")
    String adminEmail;
    @Value("${app.platform-admin.password}")
    String adminPassword;

    String admin;
    String email;
    String companyId;

    @BeforeEach
    void signUp() throws Exception {
        admin = JsonPath.read(login(adminEmail, adminPassword, 200), "$.token");
        email = "client+" + UUID.randomUUID() + "@correo.pe";
        companyId = JsonPath.read(send(null, post("/api/v1/auth/register").content("""
                {"name":"Rosa Quispe","email":"%s","password":"%s","companyName":"Acopio %s","phone":"987654321",
                 "acceptTerms":true}""".formatted(email, PASSWORD, email.substring(7, 15))), 201), "$.company.id");
    }

    String send(String token, MockHttpServletRequestBuilder request, int expected) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andExpect(status().is(expected)).andReturn()
                .getResponse().getContentAsString();
    }

    String login(String email, String password, int expected) throws Exception {
        return send(null, post("/api/v1/auth/login")
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"), expected);
    }

    /** Calls {@code POST /admin/companies/{id}/{action}}. */
    String company(String action, String body, int expected) throws Exception {
        return send(admin, post(ADMIN + "/companies/" + companyId + "/" + action).content(body), expected);
    }

    static String code(String json) {
        return JsonPath.read(json, "$.code");
    }

    static String text(String json, String path) {
        return JsonPath.read(json, path);
    }

    @Test
    void approveSuspendAndReactivateACompany() throws Exception {
        assertThat(code(login(email, PASSWORD, 403))).isEqualTo("COMPANY_PENDING");

        String approved = company("approve", "", 200);
        assertThat(text(approved, "$.status")).isEqualTo("ACTIVE");
        assertThat(text(approved, "$.approvedAt")).isNotNull();
        String token = JsonPath.read(login(email, PASSWORD, 200), "$.token");
        send(token, get("/api/v1/suppliers"), 200);

        String suspended = company("suspend", "{\"reason\":\"Falta de pago\"}", 200);
        assertThat(text(suspended, "$.statusReason")).isEqualTo("Falta de pago");
        assertThat(code(send(token, get("/api/v1/suppliers"), 403))).isEqualTo("COMPANY_SUSPENDED");

        assertThat(text(company("reactivate", "", 200), "$.statusReason")).isNull();
        send(token, get("/api/v1/suppliers"), 200);
    }

    @Test
    void rejectAndValidateTransitions() throws Exception {
        assertThat(code(company("suspend", "{\"reason\":\"x\"}", 422))).isEqualTo("INVALID_STATUS_TRANSITION");
        assertThat(code(company("reject", "{}", 400))).isEqualTo("INVALID_DATA");
        assertThat(text(company("reject", "{\"reason\":\"RUC equivocado\"}", 200), "$.status")).isEqualTo("REJECTED");
        String blocked = login(email, PASSWORD, 403);
        assertThat(code(blocked)).isEqualTo("COMPANY_REJECTED");
        assertThat(text(blocked, "$.detail")).contains("RUC equivocado");
        assertThat(code(company("reactivate", "", 422))).isEqualTo("INVALID_STATUS_TRANSITION");
        assertThat(text(company("approve", "", 200), "$.status")).isEqualTo("ACTIVE");
        assertThat(code(send(admin, post(ADMIN + "/companies/" + UUID.randomUUID() + "/approve"), 404)))
                .isEqualTo("COMPANY_NOT_FOUND");
    }

    @Test
    void listSearchAndSummary() throws Exception {
        String byEmail = send(admin, get(ADMIN + "/companies").param("q", email.toUpperCase()), 200);
        assertThat(JsonPath.<Integer>read(byEmail, "$.totalElements")).isEqualTo(1);
        assertThat(text(byEmail, "$.content[0].id")).isEqualTo(companyId);
        assertThat(text(byEmail, "$.content[0].contactName")).isEqualTo("Rosa Quispe");
        assertThat(text(byEmail, "$.content[0].contactEmail")).isEqualTo(email);
        assertThat(JsonPath.<Integer>read(byEmail, "$.content[0].usersCount")).isEqualTo(1);
        assertThat(text(byEmail, "$.content[0].lastLoginAt")).isNull();

        assertThat(JsonPath.<List<String>>read(send(admin, get(ADMIN + "/companies?status=PENDING&size=200"), 200),
                "$.content[*].id")).contains(companyId);
        // A company older than the status counts as active
        jdbc.update("update company set status = null where id = ?", UUID.fromString(companyId));
        login(email, PASSWORD, 200);
        String active = send(admin, get(ADMIN + "/companies").param("status", "ACTIVE").param("q", email), 200);
        assertThat(text(active, "$.content[0].status")).isEqualTo("ACTIVE");
        assertThat(text(active, "$.content[0].lastLoginAt")).isNotNull();
        assertThat(text(send(admin, get(ADMIN + "/companies/" + companyId), 200), "$.phone")).isEqualTo("987654321");

        String page = send(admin, get(ADMIN + "/companies?size=1"), 200);
        assertThat(JsonPath.<List<?>>read(page, "$.content")).hasSize(1);
        assertThat(JsonPath.<Integer>read(page, "$.totalPages")).isEqualTo(JsonPath.<Integer>read(page, "$.totalElements"));
        assertThat(code(send(admin, get(ADMIN + "/companies?size=0"), 422))).isEqualTo("INVALID_PAGINATION");
        send(admin, get(ADMIN + "/companies?status=OTHER"), 400);

        String summary = send(admin, get(ADMIN + "/summary"), 200);
        assertThat(JsonPath.<Integer>read(summary, "$.activeCompanies")).isEqualTo(
                JsonPath.<Integer>read(send(admin, get(ADMIN + "/companies?status=ACTIVE"), 200), "$.totalElements"));
        assertThat(JsonPath.<Integer>read(summary, "$.users")).isEqualTo(
                jdbc.queryForObject("select count(*) from account where role is null or role = 'ADMIN'", Integer.class));
    }

    @Test
    void onlyThePlatformAdministratorEnters() throws Exception {
        company("approve", "", 200);
        String token = JsonPath.read(login(email, PASSWORD, 200), "$.token");
        for (String path : List.of("/summary", "/companies", "/companies/" + companyId)) {
            assertThat(code(send(token, get(ADMIN + path), 403))).isEqualTo("ACCESS_DENIED");
            assertThat(code(send(null, get(ADMIN + path), 401))).isEqualTo("UNAUTHENTICATED");
        }
        assertThat(code(send(token, post(ADMIN + "/companies/" + companyId + "/suspend")
                .content("{\"reason\":\"x\"}"), 403))).isEqualTo("ACCESS_DENIED");
    }

    String user(String userId, String action, int expected) throws Exception {
        return send(admin, post(ADMIN + "/users/" + userId + "/" + action), expected);
    }

    @Test
    void createUserAndForceThePasswordChange() throws Exception {
        company("approve", "", 200);
        String newEmail = "helper+" + email;
        String body = "{\"name\":\"Luis Ramos\",\"email\":\"" + newEmail + "\"}";
        String created = company("users", body, 201);
        String password = text(created, "$.temporaryPassword");
        assertThat(JsonPath.<Boolean>read(created, "$.user.mustChangePassword")).isTrue();
        assertThat(code(company("users", body, 409))).isEqualTo("EMAIL_ALREADY_REGISTERED");

        String token = JsonPath.read(login(newEmail, password, 200), "$.token");
        assertThat(code(send(token, get("/api/v1/suppliers"), 403))).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        send(token, patch("/api/v1/auth/me/password").content("{\"currentPassword\":\"" + password
                + "\",\"newPassword\":\"nueva-clave1\"}"), 204);
        send(token, get("/api/v1/suppliers"), 200);

        String users = send(admin, get(ADMIN + "/companies/" + companyId + "/users"), 200);
        assertThat(JsonPath.<List<String>>read(users, "$[*].email")).containsExactly(email, newEmail);
        assertThat(users).doesNotContain("assword\":\"");
        // The first user is still the contact of the company
        String detail = send(admin, get(ADMIN + "/companies/" + companyId), 200);
        assertThat(text(detail, "$.contactEmail")).isEqualTo(email);
        assertThat(JsonPath.<Integer>read(detail, "$.usersCount")).isEqualTo(2);
    }

    @Test
    void resetPasswordAndDeactivateAUser() throws Exception {
        company("approve", "", 200);
        String session = login(email, PASSWORD, 200);
        String token = text(session, "$.token");
        String userId = text(session, "$.user.id");

        String password = text(user(userId, "reset-password", 200), "$.temporaryPassword");
        assertThat(code(send(token, get("/api/v1/suppliers"), 403))).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        login(email, PASSWORD, 401);
        login(email, password, 200);

        assertThat(JsonPath.<Boolean>read(user(userId, "deactivate", 200), "$.active")).isFalse();
        assertThat(code(send(token, get("/api/v1/auth/me"), 403))).isEqualTo("USER_INACTIVE");
        assertThat(JsonPath.<Boolean>read(user(userId, "activate", 200), "$.active")).isTrue();
        send(token, get("/api/v1/auth/me"), 200);
    }

    @Test
    void thePlatformAdministratorIsNotManagedHere() throws Exception {
        String adminId = text(login(adminEmail, adminPassword, 200), "$.user.id");
        assertThat(code(user(adminId, "deactivate", 422))).isEqualTo("CANNOT_DEACTIVATE_SELF");
        assertThat(code(user(adminId, "reset-password", 404))).isEqualTo("USER_NOT_FOUND");
        assertThat(code(user(UUID.randomUUID().toString(), "activate", 404))).isEqualTo("USER_NOT_FOUND");
        send(admin, get(ADMIN + "/summary"), 200);
    }
}
