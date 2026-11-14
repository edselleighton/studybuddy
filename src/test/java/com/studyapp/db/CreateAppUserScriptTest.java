package com.studyapp.db;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Guards the dedicated-user script: it must be on the classpath and must
 * never contain a literal password.
 */
class CreateAppUserScriptTest {

    private static final String RESOURCE = "/db/create_app_user.sql";

    /** IDENTIFIED BY followed by a quoted literal. */
    private static final Pattern LITERAL_PASSWORD =
            Pattern.compile("IDENTIFIED\\s+BY\\s+['\"]", Pattern.CASE_INSENSITIVE);

    private static String sqlWithoutComments;

    @BeforeAll
    static void loadScript() throws IOException {
        try (InputStream in = CreateAppUserScriptTest.class.getResourceAsStream(RESOURCE)) {
            assertNotNull(in, RESOURCE + " must be on the classpath");
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            StringBuilder sql = new StringBuilder();
            for (String line : script.split("\\R")) {
                if (!line.trim().startsWith("--")) {
                    sql.append(line).append('\n');
                }
            }
            sqlWithoutComments = sql.toString();
        }
    }

    @Test
    void usesServerGeneratedPassword() {
        assertTrue(sqlWithoutComments.contains("IDENTIFIED BY RANDOM PASSWORD"));
    }

    @Test
    void containsNoLiteralPassword() {
        assertFalse(LITERAL_PASSWORD.matcher(sqlWithoutComments).find(),
                "The script must not contain a password literal");
    }

    @Test
    void createsLocalOnlyUserLimitedToTheAppSchema() {
        assertTrue(sqlWithoutComments.contains("'studybuddy'@'localhost'"));
        assertTrue(sqlWithoutComments.contains("ON `study_assistant`.*"));
        assertFalse(sqlWithoutComments.contains("ON *.*"), "No global privileges");
        assertFalse(sqlWithoutComments.toUpperCase().contains("GRANT OPTION"));
    }
}
