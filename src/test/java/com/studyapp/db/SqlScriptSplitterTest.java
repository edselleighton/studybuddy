package com.studyapp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class SqlScriptSplitterTest {

    private static List<String> split(String script) throws IOException {
        return SqlScriptSplitter.split(new StringReader(script));
    }

    private static List<String> splitResource(String resource) throws IOException {
        InputStream in = SqlScriptSplitterTest.class.getResourceAsStream(resource);
        assertNotNull(in, resource);
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return SqlScriptSplitter.split(reader);
        }
    }

    @Test
    void splitsOnTheTrailingSemicolon() throws Exception {
        assertEquals(List.of("CREATE TABLE a (id INT)", "INSERT INTO a VALUES (1)"),
                split("CREATE TABLE a (id INT);\nINSERT INTO a VALUES (1);\n"));
    }

    @Test
    void keepsMultiLineStatementsTogether() throws Exception {
        List<String> statements = split("CREATE TABLE a (\n    id INT,\n    name VARCHAR(10)\n);\n");
        assertEquals(1, statements.size());
        assertEquals("CREATE TABLE a (\n    id INT,\n    name VARCHAR(10)\n)", statements.get(0));
    }

    @Test
    void skipsCommentsAndBlankLines() throws Exception {
        List<String> statements = split("-- a comment\n\n# another\n   \nSELECT 1;\n  -- indented comment\nSELECT 2;\n");
        assertEquals(List.of("SELECT 1", "SELECT 2"), statements);
    }

    @Test
    void emptyOrCommentOnlyScriptGivesNoStatements() throws Exception {
        assertTrue(split("").isEmpty());
        assertTrue(split("-- nothing here\n\n").isEmpty());
        assertTrue(split(";\n").isEmpty());
    }

    @Test
    void semicolonInsideAStatementIsPreserved() throws Exception {
        // The old runner removed every ';' in the statement, which corrupted this value.
        List<String> statements = split("INSERT INTO card (answer) VALUES ('first; second');\n");
        assertEquals(List.of("INSERT INTO card (answer) VALUES ('first; second')"), statements);
    }

    @Test
    void delimiterBlockKeepsInnerSemicolons() throws Exception {
        String script = String.join("\n",
                "DROP TRIGGER IF EXISTS trg;",
                "DELIMITER $$",
                "CREATE TRIGGER trg BEFORE INSERT ON t",
                "FOR EACH ROW",
                "BEGIN",
                "    SET NEW.a = 1;",
                "    SET NEW.b = 2;",
                "END$$",
                "DELIMITER ;",
                "SELECT 1;",
                "");
        List<String> statements = split(script);

        assertEquals(3, statements.size());
        assertEquals("DROP TRIGGER IF EXISTS trg", statements.get(0));
        assertEquals("CREATE TRIGGER trg BEFORE INSERT ON t\nFOR EACH ROW\nBEGIN\n"
                + "    SET NEW.a = 1;\n    SET NEW.b = 2;\nEND", statements.get(1));
        assertEquals("SELECT 1", statements.get(2));
    }

    @Test
    void delimiterKeywordIsCaseInsensitiveButMustBeAWholeWord() throws Exception {
        assertEquals(List.of("SELECT 1"), split("delimiter //\nSELECT 1//\n"));
        // A column or table whose name merely starts with "delimiter" is ordinary SQL.
        assertEquals(List.of("delimiters_table SELECT 1"), split("delimiters_table SELECT 1;\n"));
    }

    @Test
    void windowsLineEndingsAreHandled() throws Exception {
        assertEquals(List.of("SELECT 1", "SELECT 2"), split("SELECT 1;\r\nSELECT 2;\r\n"));
    }

    @Test
    void unterminatedTrailingStatementIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> split("SELECT 1;\nSELECT 2\n"));
        assertThrows(IllegalArgumentException.class, () -> split("DELIMITER $$\nSELECT 1;\n"));
    }

    @Test
    void delimiterLineWithoutADelimiterIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> split("DELIMITER\nSELECT 1;\n"));
    }

    @Test
    void realSchemaScriptSplitsIntoItsStatements() throws Exception {
        List<String> statements = splitResource("/db/StudyAssistantSchema.sql");

        assertEquals(21, statements.size());
        assertTrue(statements.get(0).toUpperCase().startsWith("CREATE DATABASE IF NOT EXISTS"));
        String last = statements.get(statements.size() - 1);
        assertTrue(last.startsWith("CREATE TRIGGER trg_chk_session_active"), last);
        assertTrue(last.endsWith("END"), "The trigger body must be complete");
        assertTrue(last.contains(";"), "Statements inside the trigger body keep their semicolons");
        for (String statement : statements) {
            assertFalse(statement.toUpperCase().startsWith("DELIMITER"), statement);
            assertFalse(statement.endsWith("$$"), statement);
            assertFalse(statement.isBlank());
        }
    }

    @Test
    void realSampleDataScriptSplitsIntoItsStatements() throws Exception {
        List<String> statements = splitResource("/db/SampleData.sql");

        assertEquals(11, statements.size());
        for (String statement : statements) {
            assertFalse(statement.endsWith(";"), statement);
            assertFalse(statement.isBlank());
        }
    }

    @Test
    void appUserScriptSplitsCleanly() throws Exception {
        List<String> statements = splitResource("/db/create_app_user.sql");
        assertEquals(3, statements.size());
        assertTrue(statements.get(0).startsWith("CREATE USER IF NOT EXISTS"));
    }
}
