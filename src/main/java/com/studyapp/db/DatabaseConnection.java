package com.studyapp.db;

import java.util.logging.Level;
import java.util.logging.Logger;
import com.studyapp.util.AppLog;

import com.studyapp.controller.CustomException;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {

    static final String HOST = "localhost";
    static final int PORT = 3306;
    private static final String DB_NAME   = "study_assistant";
    /** Give up after 5 seconds when the server does not answer, so the app cannot hang. */
    private static final String URL_OPTIONS = "?connectTimeout=5000";
    static final String BASE_URL  = "jdbc:mysql://" + HOST + ":" + PORT + "/" + URL_OPTIONS;
    static final String DB_URL    = "jdbc:mysql://" + HOST + ":" + PORT + "/" + DB_NAME + URL_OPTIONS;
    private static final String SCHEMA_SCRIPT = "/db/StudyAssistantSchema.sql";
    private static final String SAMPLE_DATA_SCRIPT = "/db/SampleData.sql";

    /** Shown to the user; the technical cause goes to the log. */
    public static final String MSG_INIT_FAILED =
            "The database could not be set up. Check that your MySQL user may create and change the "
                    + DB_NAME + " database, then try again. Details are in the log folder "
                    + AppLog.LOG_FOLDER_HINT + ".";

    private static final Logger LOG = AppLog.get(DatabaseConnection.class);

    private static String USER;
    private static String PASS;

    /** The server the app connects to, as shown in messages: {@code localhost:3306}. */
    public static String serverAddress() {
        return HOST + ":" + PORT;
    }

    public static void setCredentials(String username, String password) {
        USER = username;
        PASS = password;
    }

    /** Forgets the login of the current session (sign-out). */
    public static void clearCredentials() {
        USER = null;
        PASS = null;
    }

    /** The MySQL user of the current session, or {@code null} when signed out. */
    public static String currentUser() {
        return USER;
    }

    /** SQLState class 28: invalid authorization (MySQL reports 28000 for a wrong username or password). */
    private static final String SQLSTATE_INVALID_AUTHORIZATION = "28000";

    /**
     * Tries to sign in to the MySQL server and says why it failed, so that a
     * stopped server is not reported as a wrong password.
     */
    public static ConnectionStatus checkConnection(String username, String password) {
        try (Connection conn = DriverManager.getConnection(BASE_URL, username, password)) {
            return ConnectionStatus.OK;
        } catch (SQLException e) {
            return classify(e);
        }
    }

    /**
     * Maps a connection failure to a status. Only SQLState 28000 anywhere in
     * the exception chain counts as bad credentials; everything else
     * (connection refused, timeout, unknown host) is treated as unreachable.
     */
    static ConnectionStatus classify(SQLException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql
                    && SQLSTATE_INVALID_AUTHORIZATION.equals(sql.getSQLState())) {
                return ConnectionStatus.BAD_CREDENTIALS;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return ConnectionStatus.UNREACHABLE;
    }

    public static void initializeDatabase() throws CustomException {
        LOG.info("Initialising the database");

        try (Connection conn = DriverManager.getConnection(BASE_URL, USER, PASS)) {
            boolean databaseExisted = databaseExists(conn, DB_NAME);

            executeSqlScript(conn, SCHEMA_SCRIPT);
            if (!databaseExisted) {
                executeSqlScript(conn, SAMPLE_DATA_SCRIPT);
            }
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "The database could not be initialised", e);
            throw new CustomException(MSG_INIT_FAILED, e);
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, USER, PASS);
    }

    private static boolean databaseExists(Connection conn, String dbName) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.schemata WHERE schema_name = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dbName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static void executeSqlScript(Connection conn, String resourcePath) throws Exception {
        InputStream is = DatabaseConnection.class.getResourceAsStream(resourcePath);
        if (is == null) {
            throw new IllegalStateException("SQL init script not found: " + resourcePath);
        }

        try (Statement stmt = conn.createStatement();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            for (String sql : SqlScriptSplitter.split(reader)) {
                stmt.execute(sql);
            }
        }
    }
}
