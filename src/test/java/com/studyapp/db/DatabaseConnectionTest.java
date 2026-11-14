package com.studyapp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.ConnectException;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;

import org.junit.jupiter.api.Test;

/**
 * How a failed sign-in is classified. No database is needed: the
 * exceptions are built by hand with the SQLState and vendor codes that
 * MySQL Connector/J reports.
 */
class DatabaseConnectionTest {

    @Test
    void accessDeniedIsBadCredentials() {
        SQLException e = new SQLException("Access denied for user 'x'@'localhost' (using password: YES)",
                "28000", 1045);
        assertEquals(ConnectionStatus.BAD_CREDENTIALS, DatabaseConnection.classify(e));
    }

    @Test
    void accessDeniedWithoutPasswordIsBadCredentials() {
        SQLException e = new SQLException("Access denied for user 'x'@'localhost'", "28000", 1698);
        assertEquals(ConnectionStatus.BAD_CREDENTIALS, DatabaseConnection.classify(e));
    }

    @Test
    void accessDeniedWrappedInAnotherSqlExceptionIsBadCredentials() {
        SQLException cause = new SQLException("Access denied", "28000", 1045);
        SQLException wrapper = new SQLException("Could not create connection to database server.",
                "08001", cause);
        assertEquals(ConnectionStatus.BAD_CREDENTIALS, DatabaseConnection.classify(wrapper));
    }

    @Test
    void communicationsFailureIsUnreachable() {
        SQLException e = new SQLNonTransientConnectionException("Communications link failure", "08S01",
                new ConnectException("Connection refused"));
        assertEquals(ConnectionStatus.UNREACHABLE, DatabaseConnection.classify(e));
    }

    @Test
    void unableToConnectIsUnreachable() {
        SQLException e = new SQLException("Unable to connect", "08001");
        assertEquals(ConnectionStatus.UNREACHABLE, DatabaseConnection.classify(e));
    }

    @Test
    void missingSqlStateIsUnreachable() {
        assertEquals(ConnectionStatus.UNREACHABLE, DatabaseConnection.classify(new SQLException("boom")));
    }

    @Test
    void otherServerErrorsAreNotReportedAsBadCredentials() {
        // 1040 "Too many connections" (08004) and 1044 "Access denied to database" (42000)
        // do not mean the password is wrong.
        assertEquals(ConnectionStatus.UNREACHABLE,
                DatabaseConnection.classify(new SQLException("Too many connections", "08004", 1040)));
        assertEquals(ConnectionStatus.UNREACHABLE,
                DatabaseConnection.classify(new SQLException("Access denied to database", "42000", 1044)));
    }

    @Test
    void urlsPointAtTheLocalServerWithAConnectTimeout() {
        assertEquals("localhost:3306", DatabaseConnection.serverAddress());
        for (String url : new String[] {DatabaseConnection.BASE_URL, DatabaseConnection.DB_URL}) {
            assertTrue(url.startsWith("jdbc:mysql://localhost:3306/"), url);
            assertTrue(url.contains("connectTimeout=5000"), url);
        }
        assertTrue(DatabaseConnection.DB_URL.contains("/study_assistant?"));
    }

    @Test
    void urlsDoNotEnableRiskyOptions() {
        for (String url : new String[] {DatabaseConnection.BASE_URL, DatabaseConnection.DB_URL}) {
            assertFalse(url.contains("allowMultiQueries"), url);
            assertFalse(url.contains("allowPublicKeyRetrieval"), url);
            assertFalse(url.contains("useSSL=false"), url);
            assertFalse(url.contains("sslMode=DISABLED"), url);
        }
    }

    @Test
    void clearCredentialsForgetsTheSessionUser() {
        DatabaseConnection.setCredentials("someone", "secret");
        assertEquals("someone", DatabaseConnection.currentUser());

        DatabaseConnection.clearCredentials();

        assertNull(DatabaseConnection.currentUser());
    }
}
