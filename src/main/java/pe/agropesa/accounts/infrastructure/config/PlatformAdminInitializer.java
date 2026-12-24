package pe.agropesa.accounts.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import pe.agropesa.accounts.application.PlatformAdminService;
import pe.agropesa.shared.domain.DomainException;

/**
 * Applies the configured platform administrator on every start. A mistake in its settings is logged but does not stop
 * the API: the companies must be able to keep working.
 */
@Component
class PlatformAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlatformAdminInitializer.class);

    private final PlatformAdminProperties properties;
    private final PlatformAdminService service;

    PlatformAdminInitializer(PlatformAdminProperties properties, PlatformAdminService service) {
        this.properties = properties;
        this.service = service;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            log.warn("PLATFORM_ADMIN_EMAIL and PLATFORM_ADMIN_PASSWORD are not set: nobody can approve new companies");
            return;
        }
        try {
            service.ensure(properties.email(), properties.password());
        } catch (DomainException e) {
            log.error("Platform administrator NOT configured ({}): {}", e.code(), e.getMessage());
        }
    }
}
