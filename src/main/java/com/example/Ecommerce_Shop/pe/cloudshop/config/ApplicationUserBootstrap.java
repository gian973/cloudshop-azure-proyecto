package com.example.Ecommerce_Shop.pe.cloudshop.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.migration-only", havingValue = "true")
public class ApplicationUserBootstrap implements CommandLineRunner {

    private final JdbcTemplate jdbc;
    private final Environment environment;

    public ApplicationUserBootstrap(JdbcTemplate jdbc, Environment environment) {
        this.jdbc = jdbc;
        this.environment = environment;
    }

    @Override
    public void run(String... args) {
        String password = environment.getProperty("APP_DB_PASSWORD");
        if (password == null) {
            return;
        }
        String database = environment.getRequiredProperty("DB_NAME");
        if (!database.matches("[A-Za-z0-9_]+") || !password.matches("[A-Za-z0-9]{24,128}")) {
            throw new IllegalArgumentException("Nombre de base o contraseña de aplicación inválidos");
        }
        String user = "'cloudshop_app'@'%'";
        jdbc.execute("CREATE USER IF NOT EXISTS " + user + " IDENTIFIED BY '" + password + "'");
        jdbc.execute("ALTER USER " + user + " IDENTIFIED BY '" + password + "'");
        jdbc.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON `" + database + "`.* TO " + user);
    }
}
