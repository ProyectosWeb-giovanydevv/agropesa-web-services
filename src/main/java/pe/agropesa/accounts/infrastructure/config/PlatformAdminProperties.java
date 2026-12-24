package pe.agropesa.accounts.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credentials of the platform administrator (prefix {@code app.platform-admin}). Both empty = disabled.
 *
 * @param email    login email ({@code PLATFORM_ADMIN_EMAIL})
 * @param password password ({@code PLATFORM_ADMIN_PASSWORD})
 */
@ConfigurationProperties(prefix = "app.platform-admin")
record PlatformAdminProperties(String email, String password) {

    boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }

    /** Never prints the password. */
    @Override
    public String toString() {
        return "PlatformAdminProperties[configured=" + isConfigured() + "]";
    }
}
