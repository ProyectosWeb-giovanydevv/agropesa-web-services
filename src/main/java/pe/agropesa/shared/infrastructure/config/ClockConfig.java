package pe.agropesa.shared.infrastructure.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Single application clock in the business time zone (Lima). Injectable so tests can control time. */
@Configuration(proxyBeanMethods = false)
class ClockConfig {

    @Bean
    Clock clock(@Value("${app.time-zone:America/Lima}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
