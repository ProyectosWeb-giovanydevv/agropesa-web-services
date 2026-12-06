package pe.agropesa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Walks the real business flow through the whole API (in-memory H2, or PostgreSQL in CI). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FullApiFlowTest {
    @Autowired
    MockMvc mvc;

    String token;
    String today = LocalDate.now(ZoneId.of("America/Lima")).toString();

    @BeforeEach
    void registerAccount() throws Exception {
        token = register("papa+" + UUID.randomUUID() + "@correo.pe");
    }

    String register(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"Juan Pérez","email":"%s","password":"maracuya2026",
                         "companyName":"Acopio Pérez","phone":"987654321"}""".formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.company.profileComplete").value(true))
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    String json(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        return mvc.perform(auth(request)).andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
    }

    String partner(String path, String name) throws Exception {
        return JsonPath.read(json(post(path).content("{\"name\":\"" + name + "\"}"), 201), "$.id");
    }

    @Test
    void withoutTokenAnswers401WithProblemDetail() throws Exception {
        mvc.perform(get("/api/v1/purchases")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void loginAndRegistrationErrors() throws Exception {
        String email = "login+" + UUID.randomUUID() + "@correo.pe";
        register(email);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"maracuya2026\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.user.email").value(email));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"otra-clave1\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","email":"%s","password":"maracuya2026","companyName":"Y"}""".formatted(email)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name":"X","email":"other+%s","password":"maracuya2026","companyName":"Y","ruc":"20100070971"}"""
                        .formatted(UUID.randomUUID() + "@x.pe")))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("INVALID_RUC"));
        mvc.perform(post("/api/v1/auth/google").contentType(MediaType.APPLICATION_JSON).content("{\"idToken\":\"abc\"}"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("GOOGLE_NOT_CONFIGURED"));
    }

    @Test
    void profileAndLogo() throws Exception {
        json(put("/api/v1/company").content("""
                {"companyName":"Acopio Pérez e Hijos","ruc":"10467793549","phone":"987654321","address":"Chulucanas, Piura"}"""), 200);
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13};
        mvc.perform(multipart("/api/v1/company/logo").file(new MockMultipartFile("file", "logo.png", "image/png", png))
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/company").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.hasLogo").value(true)).andExpect(jsonPath("$.ruc").value("10467793549"));
    }

    @Test
    void purchaseSaleFactoryAndReportsFlow() throws Exception {
        // Initial catalog created by the CompanyRegistered event
        String products = json(get("/api/v1/products"), 200);
        String productId = JsonPath.read(products, "$[0].id");
        assertThat((String) JsonPath.read(products, "$[0].name")).isEqualTo("Maracuyá");
        String grades = json(get("/api/v1/products/" + productId + "/grades"), 200);
        String first = JsonPath.read(grades, "$[0].id");
        String factoryGrade = JsonPath.read(grades, "$[1].id");
        assertThat((Boolean) JsonPath.read(grades, "$[1].factoryDestination")).isTrue();

        // Prices: two records to see the change on the dashboard
        json(post("/api/v1/grades/" + first + "/prices").content("{\"pricePerKg\":1.20,\"effectiveFrom\":\""
                + LocalDate.parse(today).minusDays(3) + "\"}"), 201);
        json(post("/api/v1/grades/" + first + "/prices").content("{\"pricePerKg\":1.50}"), 201);
        json(post("/api/v1/grades/" + factoryGrade + "/prices").content("{\"pricePerKg\":0.60}"), 201);

        String farmer = partner("/api/v1/suppliers", "Rosa Quispe");
        String buyer = partner("/api/v1/buyers", "Mercado Mayorista");
        String factory = partner("/api/v1/factories", "Jugos del Norte SAC");

        // Purchase with a Primera block (current price filled in) and a factory block (typed price)
        String purchase = json(post("/api/v1/purchases").content("""
                {"supplierId":"%s","lines":[
                  {"gradeId":"%s","weighings":[
                     {"kilograms":100,"containerCount":5,"containerType":"CRATE"},
                     {"kilograms":98.5,"containerCount":5,"containerType":"CRATE"},
                     {"kilograms":61.5,"containerCount":3,"containerType":"BOX"}]},
                  {"gradeId":"%s","pricePerKg":0.65,"weighings":[{"kilograms":200,"containerCount":10,"containerType":"CRATE"}]}
                ]}""".formatted(farmer, first, factoryGrade)), 201);
        String purchaseId = JsonPath.read(purchase, "$.id");
        assertThat(num(purchase, "$.totalKilograms")).isEqualTo(460.0);
        assertThat(num(purchase, "$.totalAmount")).isEqualTo(260 * 1.5 + 200 * 0.65);
        assertThat(JsonPath.<Integer>read(purchase, "$.lines[0].weighings[2].number")).isEqualTo(3);

        // Purchase validations
        json(post("/api/v1/purchases").content("""
                {"supplierId":"%s","lines":[{"gradeId":"%s","weighings":[{"kilograms":-5,"containerType":"CRATE"}]}]}"""
                .formatted(farmer, first)), 400);
        json(post("/api/v1/purchases").content("""
                {"supplierId":"%s","lines":[{"gradeId":"%s","weighings":[{"kilograms":5,"containerType":"CRATE"}]}]}"""
                .formatted(buyer, first)), 404);

        // Filters: boxes only, by supplier
        assertThat(JsonPath.<Integer>read(json(get("/api/v1/purchases?containerType=BOX&supplierId=" + farmer), 200),
                "$.totalElements")).isEqualTo(1);

        // Inventory
        String stock = json(get("/api/v1/inventory"), 200);
        assertThat(num(stock, "$[0].available")).isEqualTo(260.0);

        // Sale to a buyer: never more than the stock
        json(post("/api/v1/sales").content("""
                {"customerId":"%s","gradeId":"%s","pricePerKg":2.1,"kilograms":300}""".formatted(buyer, first)), 422);
        String sale = json(post("/api/v1/sales").content("""
                {"customerId":"%s","gradeId":"%s","pricePerKg":2.1,
                 "weighings":[{"kilograms":150,"containerCount":7,"containerType":"CRATE"},{"kilograms":50,"containerCount":2,"containerType":"BOX"}]}"""
                .formatted(buyer, first)), 201);
        assertThat(num(sale, "$.totalAmount")).isEqualTo(420.0);
        // A factory is not a buyer
        json(post("/api/v1/sales").content("""
                {"customerId":"%s","gradeId":"%s","pricePerKg":2,"kilograms":1}""".formatted(factory, first)), 404);

        // Factory: pending fruit, comparison and sale with shrinkage
        String pending = json(get("/api/v1/factory/pending"), 200);
        assertThat(num(pending, "$.totalKilograms")).isEqualTo(200.0);
        String lot = JsonPath.read(pending, "$.lots[0].purchaseLineId");
        String order = """
                {"customerId":"%s","gradeId":"%s","pricePerKg":0.9,"kilograms":188,"lots":["%s"]}""".formatted(factory, factoryGrade, lot);
        String comparison = json(post("/api/v1/factory/sales/comparison").content(order), 200);
        assertThat(num(comparison, "$.shrinkageKilograms")).isEqualTo(12.0);
        assertThat(num(comparison, "$.shrinkagePercentage")).isEqualTo(6.0);
        String factorySale = json(post("/api/v1/factory/sales").content(order), 201);
        String factorySaleId = JsonPath.read(factorySale, "$.id");
        assertThat(num(factorySale, "$.shrinkageKilograms")).isEqualTo(12.0);
        json(post("/api/v1/factory/sales").content(order), 422); // the lot was already sold
        assertThat(num(json(get("/api/v1/factory/pending"), 200), "$.totalKilograms")).isEqualTo(0.0);

        // The purchase cannot be corrected or cancelled while its factory fruit is sold
        json(post("/api/v1/purchases/" + purchaseId + "/cancel").content("{\"reason\":\"prueba\"}"), 422);
        assertThat(JsonPath.<Boolean>read(json(get("/api/v1/purchases/" + purchaseId), 200), "$.editable")).isFalse();
        json(post("/api/v1/factory/sales/" + factorySaleId + "/cancel").content("{\"reason\":\"pesaje equivocado\"}"), 200);
        assertThat(num(json(get("/api/v1/factory/pending"), 200), "$.totalKilograms")).isEqualTo(200.0);
        json(post("/api/v1/factory/sales").content(order.replace("\"lots\":[\"" + lot + "\"]", "\"settleAllPending\":true")), 201);

        // Dashboard
        String dashboard = json(get("/api/v1/dashboard"), 200);
        assertThat(JsonPath.<String>read(dashboard, "$.dailyPrices[0].trend")).isEqualTo("UP");
        assertThat(num(dashboard, "$.dailyPrices[0].changePercentage")).isEqualTo(25.0);
        assertThat(num(dashboard, "$.today.purchasedKilograms")).isEqualTo(460.0);
        assertThat(JsonPath.<String>read(dashboard, "$.lastPurchase.id")).isEqualTo(purchaseId);
        assertThat(JsonPath.<List<?>>read(dashboard, "$.last30Days")).hasSize(30);

        // Reports in the three formats
        String range = "?from=" + LocalDate.parse(today).minusDays(7) + "&to=" + today;
        for (String type : List.of("PURCHASES", "SALES", "FACTORY_SHRINKAGE", "RANKING", "SUMMARY")) {
            json(get("/api/v1/reports/" + type + range), 200);
            pdf("/api/v1/reports/" + type + range + "&format=pdf");
            xlsx("/api/v1/reports/" + type + range + "&format=xlsx");
        }
        String settlement = json(get("/api/v1/reports/FARMER_SETTLEMENT" + range + "&supplierId=" + farmer), 200);
        assertThat(num(settlement, "$.indicators[0].value")).isEqualTo(520.0);
        pdf("/api/v1/reports/FARMER_SETTLEMENT" + range + "&supplierId=" + farmer + "&format=pdf");
        xlsx("/api/v1/reports/FARMER_SETTLEMENT" + range + "&supplierId=" + farmer + "&format=xlsx");
        pdf("/api/v1/purchases/" + purchaseId + "/receipt");
        json(get("/api/v1/reports/FARMER_SETTLEMENT" + range), 422);
        json(get("/api/v1/reports/PURCHASES" + range + "&format=docx"), 422);

        // Another company sees nothing of this one
        token = register("neighbor+" + UUID.randomUUID() + "@correo.pe");
        json(get("/api/v1/purchases/" + purchaseId), 404);
        assertThat(JsonPath.<Integer>read(json(get("/api/v1/purchases"), 200), "$.totalElements")).isZero();
    }

    @Test
    void deactivatedSupplierCannotSell() throws Exception {
        String grades = json(get("/api/v1/products/" + JsonPath.read(json(get("/api/v1/products"), 200), "$[0].id") + "/grades"), 200);
        String first = JsonPath.read(grades, "$[0].id");
        String farmer = partner("/api/v1/suppliers", "Pedro Ramos");
        json(patch("/api/v1/suppliers/" + farmer + "/deactivate"), 200);
        assertThat(JsonPath.<List<?>>read(json(get("/api/v1/suppliers?active=true"), 200), "$")).isEmpty();
        String response = json(post("/api/v1/purchases").content("""
                {"supplierId":"%s","lines":[{"gradeId":"%s","pricePerKg":1,"weighings":[{"kilograms":5,"containerType":"BOX"}]}]}"""
                .formatted(farmer, first)), 422);
        assertThat(JsonPath.<String>read(response, "$.code")).isEqualTo("INACTIVE_SUPPLIER");
        // No current price and none typed
        json(patch("/api/v1/suppliers/" + farmer + "/reactivate"), 200);
        response = json(post("/api/v1/purchases").content("""
                {"supplierId":"%s","lines":[{"gradeId":"%s","weighings":[{"kilograms":5,"containerType":"BOX"}]}]}"""
                .formatted(farmer, first)), 422);
        assertThat(JsonPath.<String>read(response, "$.code")).isEqualTo("PRICE_REQUIRED");
    }

    static double num(String json, String path) {
        return ((Number) JsonPath.read(json, path)).doubleValue();
    }

    /** Downloads a PDF and checks its signature. */
    void pdf(String url) throws Exception {
        MvcResult result = mvc.perform(auth(get(url))).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", Matchers.containsString("attachment"))).andReturn();
        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertThat(new String(bytes, 0, 5)).isEqualTo("%PDF-");
        saveSample(url, bytes, "pdf");
    }

    /** Downloads an Excel file and checks it opens with one filled sheet. */
    void xlsx(String url) throws Exception {
        byte[] bytes = mvc.perform(auth(get(url))).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        saveSample(url, bytes, "xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertThat(workbook.getNumberOfSheets()).isEqualTo(1);
            assertThat(workbook.getSheetAt(0).getLastRowNum()).isGreaterThan(5);
        }
    }

    /** Saves the file in the folder named by SAVE_SAMPLES, to look at the reports by eye. */
    static void saveSample(String url, byte[] bytes, String extension) throws Exception {
        String folder = System.getenv("SAVE_SAMPLES");
        if (folder == null) {
            return;
        }
        String name = url.replaceAll("[^A-Za-z_]", "");
        Files.write(Path.of(folder, name.substring(0, Math.min(40, name.length())) + "." + extension), bytes);
    }
}
