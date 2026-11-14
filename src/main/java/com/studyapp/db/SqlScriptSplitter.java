package com.studyapp.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Splits a bundled SQL script into single statements.
 *
 * <p>Rules (line based, enough for the app's own scripts):
 * <ul>
 *   <li>Blank lines and lines starting with {@code --} or {@code #} are skipped.</li>
 *   <li>{@code DELIMITER xx} changes the statement delimiter (default {@code ;}).</li>
 *   <li>A statement ends at a line that ends with the delimiter. Only that
 *       trailing delimiter is removed, so a {@code ;} inside a string or
 *       inside a trigger body is kept.</li>
 * </ul>
 */
public final class SqlScriptSplitter {

    private static final String DEFAULT_DELIMITER = ";";
    private static final String DELIMITER_KEYWORD = "DELIMITER";

    private SqlScriptSplitter() {
    }

    /**
     * @throws IllegalArgumentException if the script ends in the middle of a
     *         statement or a DELIMITER line names no delimiter
     */
    public static List<String> split(Reader script) throws IOException {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String delimiter = DEFAULT_DELIMITER;

        BufferedReader reader = script instanceof BufferedReader buffered ? buffered : new BufferedReader(script);
        String line;
        while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--") || trimmed.startsWith("#")) {
                continue;
            }
            if (isDelimiterLine(trimmed)) {
                delimiter = trimmed.substring(DELIMITER_KEYWORD.length()).trim();
                if (delimiter.isEmpty()) {
                    throw new IllegalArgumentException("DELIMITER line without a delimiter");
                }
                continue;
            }

            current.append(line).append('\n');

            if (trimmed.endsWith(delimiter)) {
                String statement = current.toString().stripTrailing();
                statement = statement.substring(0, statement.length() - delimiter.length()).trim();
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
            }
        }

        if (!current.toString().isBlank()) {
            throw new IllegalArgumentException("SQL script ends with an unterminated statement");
        }
        return statements;
    }

    private static boolean isDelimiterLine(String trimmed) {
        if (!trimmed.toUpperCase(Locale.ROOT).startsWith(DELIMITER_KEYWORD)) {
            return false;
        }
        // "DELIMITER" must be a whole word, not the start of an identifier.
        return trimmed.length() == DELIMITER_KEYWORD.length()
                || Character.isWhitespace(trimmed.charAt(DELIMITER_KEYWORD.length()));
    }
}
