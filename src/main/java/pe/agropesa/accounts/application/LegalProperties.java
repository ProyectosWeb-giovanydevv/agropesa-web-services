package pe.agropesa.accounts.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Legal settings (prefix {@code app.legal}).
 *
 * @param termsVersion version of the terms and the privacy policy accepted by the new users
 */
@ConfigurationProperties(prefix = "app.legal")
public record LegalProperties(@DefaultValue("2026-12-24") String termsVersion) {
}
