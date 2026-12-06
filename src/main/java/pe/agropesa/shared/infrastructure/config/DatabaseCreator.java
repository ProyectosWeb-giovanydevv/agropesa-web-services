package pe.agropesa.shared.infrastructure.config;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Creates the PostgreSQL database when it does not exist yet, before Hibernate connects.
 *
 * <p>Hibernate creates the tables ({@code ddl-auto=update}) but not the database itself; this step makes a
 * first start on an empty server work. Enabled with {@code app.database.create-if-missing=true}.
 * If the user has no permission to create databases (some hosting plans), it only logs a warning.</p>
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.database.create-if-missing", havingValue = "true")
public class DatabaseCreator {

    private static final Logger log = LoggerFactory.getLogger(DatabaseCreator.class);
    /** {@code jdbc:postgresql://host[:port]/database[?params]} */
    private static final Pattern POSTGRES_URL = Pattern.compile("^(jdbc:postgresql://[^/]+/)([^?;/]+)(.*)$");
    private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z0-9_]{1,63}");
    private static final String MAINTENANCE_DATABASE = "postgres";

    @Bean
    static BeanPostProcessor createDatabaseIfMissing() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof HikariDataSource dataSource && dataSource.getJdbcUrl() != null) {
                    createIfMissing(dataSource.getJdbcUrl(), dataSource.getUsername(), dataSource.getPassword());
                }
                return bean;
            }
        };
    }

    /**
     * Connects to the maintenance database of the same server and creates the target database if missing.
     *
     * @param url      JDBC URL of the target database
     * @param username database user
     * @param password database password
     */
    static void createIfMissing(String url, String username, String password) {
        Matcher matcher = POSTGRES_URL.matcher(url);
        if (!matcher.matches()) {
            return; // not PostgreSQL, for example H2 in tests
        }
        String database = matcher.group(2);
        if (!VALID_NAME.matcher(database).matches()) {
            log.warn("Database '{}' not created: use only letters, digits and underscores", database);
            return;
        }
        String serverUrl = matcher.group(1) + MAINTENANCE_DATABASE + matcher.group(3);
        try (Connection connection = DriverManager.getConnection(serverUrl, username, password);
             PreparedStatement exists = connection.prepareStatement("select 1 from pg_database where datname = ?")) {
            exists.setString(1, database);
            try (ResultSet result = exists.executeQuery()) {
                if (result.next()) {
                    return;
                }
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE DATABASE \"" + database + "\"");
            }
            log.info("Database '{}' created. Hibernate will create the tables now.", database);
        } catch (SQLException e) {
            log.warn("Could not check or create database '{}': {}", database, e.getMessage());
        }
    }
}
