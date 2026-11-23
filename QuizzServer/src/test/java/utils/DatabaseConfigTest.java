package utils;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseConfigTest {
    @TempDir Path temp;

    @Test void externalFileAndSystemOverridesWithoutExposingSecrets() throws Exception {
        Path file = temp.resolve("database.properties");
        Files.writeString(file, "db.url=jdbc:mysql://127.0.0.1:3306/QuizzTest_config\ndb.user=fixture\ndb.password=unit-only\n");
        String oldConfig = System.getProperty("quizz.config");
        String oldUser = System.getProperty("quizz.db.user");
        String oldUrl = System.getProperty("quizz.db.url");
        String oldPassword = System.getProperty("quizz.db.password");
        try {
            System.setProperty("quizz.config", file.toString());
            System.setProperty("quizz.db.user", "override");
            System.setProperty("quizz.db.url", "jdbc:mysql://127.0.0.1:3306/QuizzTest_override");
            System.setProperty("quizz.db.password", "test-override");
            DatabaseConfig config = DatabaseConfig.load();
            assertTrue(config.url().endsWith("QuizzTest_override"));
            assertEquals("override", config.username());
            assertFalse(config.toString().contains(config.password()));
        } finally {
            restore("quizz.config", oldConfig); restore("quizz.db.user", oldUser);
            restore("quizz.db.url", oldUrl); restore("quizz.db.password", oldPassword);
        }
    }

    private static void restore(String key, String value) {
        if (value == null) System.clearProperty(key); else System.setProperty(key, value);
    }
}
