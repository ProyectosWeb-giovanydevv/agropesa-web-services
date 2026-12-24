package pe.agropesa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pe.agropesa.accounts.domain.PasswordHasher;

/** Starts on a database created by version 1.0, as in production: Hibernate adds the columns and nobody is blocked. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:upgrade;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;"
                + "DB_CLOSE_DELAY=-1;INIT=RUNSCRIPT FROM 'classpath:schema-v1.0.sql'",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.jpa.hibernate.ddl-auto=update"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UpgradeFromVersion1Test {

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PasswordHasher hasher;
    @Value("${app.platform-admin.email}")
    String adminEmail;
    @Value("${app.platform-admin.password}")
    String adminPassword;

    ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    @Test
    void theExistingCompanyKeepsWorkingAndTheAdministratorIsCreated() throws Exception {
        jdbc.update("""
                insert into account (id, company_id, name, email, password_hash, created_at, version) values
                ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'Juan',
                 'juan@correo.pe', ?, timestamp '2026-12-22 08:00:00', 0)""", hasher.hash("maracuya2026"));
        assertThat(jdbc.queryForObject("select count(*) from company where status is null", Integer.class)).isEqualTo(1);

        String token = JsonPath.read(login("juan@correo.pe", "maracuya2026").andExpect(status().isOk())
                .andExpect(jsonPath("$.company.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString(), "$.token");
        mvc.perform(get("/api/v1/suppliers").header("Authorization", "Bearer " + token)).andExpect(status().isOk());

        // The administrator has no company although account.company_id is NOT NULL in this database
        login(adminEmail, adminPassword).andExpect(status().isOk()).andExpect(jsonPath("$.company").isEmpty());
    }
}
