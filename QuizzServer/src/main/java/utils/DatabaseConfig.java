package utils;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** External JDBC configuration; never logs credentials. */
public record DatabaseConfig(String url, String username, String password) {
    public static DatabaseConfig load() {
        Properties properties = new Properties();
        String configuredPath = System.getProperty("quizz.config", System.getenv("QUIZZ_CONFIG"));
        Path path = Path.of(configuredPath == null ? "config/database.properties" : configuredPath);
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read database configuration file.");
            }
        } else if (configuredPath != null) {
            throw new IllegalStateException("Database configuration file does not exist.");
        }
        return new DatabaseConfig(
                value(properties, "url", "jdbc:mysql://127.0.0.1:3306/QuizzDB"),
                value(properties, "user", "quizz_app"),
                value(properties, "password", ""));
    }

    private static String value(Properties properties, String key, String fallback) {
        String property = System.getProperty("quizz.db." + key);
        if (property != null) return property;
        String environment = System.getenv("QUIZZ_DB_" + key.toUpperCase(java.util.Locale.ROOT));
        return environment != null ? environment : properties.getProperty("db." + key, fallback);
    }

    @Override
    public String toString() {
        return "DatabaseConfig[credentials redacted]";
    }
}
