package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.studyapp.db.ConnectionStatus;

/**
 * A stopped server and a wrong password must lead to different messages,
 * and only a wrong password may clear the saved sign-in details.
 * These tests touch neither the database nor the saved preferences.
 */
class LoginMessagesTest {

    @Test
    void signInMessagesAreDistinct() {
        assertEquals(MainController.MSG_BAD_CREDENTIALS,
                MainController.loginFailureMessage(ConnectionStatus.BAD_CREDENTIALS));
        assertEquals(MainController.MSG_UNREACHABLE,
                MainController.loginFailureMessage(ConnectionStatus.UNREACHABLE));
        assertNotEquals(MainController.MSG_BAD_CREDENTIALS, MainController.MSG_UNREACHABLE);
    }

    @Test
    void autoLoginMessagesAreDistinct() {
        assertEquals(MainController.MSG_SAVED_CREDENTIALS_REJECTED,
                MainController.autoLoginFailureMessage(ConnectionStatus.BAD_CREDENTIALS));
        assertEquals(MainController.MSG_UNREACHABLE_AT_STARTUP,
                MainController.autoLoginFailureMessage(ConnectionStatus.UNREACHABLE));
    }

    @Test
    void unreachableMessageDoesNotBlameTheCredentials() {
        String message = MainController.MSG_UNREACHABLE.toLowerCase();
        assertFalse(message.contains("incorrect"));
        assertFalse(message.contains("invalid"));
        assertTrue(message.contains("cannot reach"));
    }

    @Test
    void unreachableMessageNamesTheServerAddress() {
        assertTrue(MainController.MSG_UNREACHABLE.contains(
                com.studyapp.db.DatabaseConnection.serverAddress()));
        assertTrue(MainController.MSG_UNREACHABLE_AT_STARTUP.contains(
                com.studyapp.db.DatabaseConnection.serverAddress()));
    }

    @Test
    void rootIsRecognisedWhateverTheCaseOrSpacing() {
        assertTrue(MainController.isRootUser("root"));
        assertTrue(MainController.isRootUser("ROOT"));
        assertTrue(MainController.isRootUser("  Root "));
        assertFalse(MainController.isRootUser("studybuddy"));
        assertFalse(MainController.isRootUser("root2"));
        assertFalse(MainController.isRootUser("notroot"));
        assertFalse(MainController.isRootUser(""));
        assertFalse(MainController.isRootUser(null));
    }

    @Test
    void unreadableSavedLoginHasItsOwnMessage() {
        String message = MainController.MSG_SAVED_LOGIN_UNREADABLE;
        assertNotEquals(MainController.MSG_SAVED_CREDENTIALS_REJECTED, message);
        assertNotEquals(MainController.MSG_UNREACHABLE_AT_STARTUP, message);
        assertTrue(message.toLowerCase().contains("sign in again"));
    }

    @Test
    void savedCredentialsAreClearedOnlyWhenRejected() {
        assertTrue(CredentialHandler.shouldClearSavedCredentials(ConnectionStatus.BAD_CREDENTIALS));
        assertFalse(CredentialHandler.shouldClearSavedCredentials(ConnectionStatus.UNREACHABLE));
        assertFalse(CredentialHandler.shouldClearSavedCredentials(ConnectionStatus.OK));
    }
}
