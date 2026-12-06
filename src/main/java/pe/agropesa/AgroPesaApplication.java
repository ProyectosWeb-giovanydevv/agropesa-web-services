package pe.agropesa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the AgroPesa API.
 *
 * <p>The application is a modular monolith: each top-level package below {@code pe.agropesa}
 * is a bounded context (accounts, partners, catalog, purchases, sales, inventory, reports)
 * plus a small shared kernel.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AgroPesaApplication {

    /**
     * Starts the Spring Boot application.
     *
     * @param args command line arguments
     */
    public static void main(String[] args) {
        SpringApplication.run(AgroPesaApplication.class, args);
    }
}
