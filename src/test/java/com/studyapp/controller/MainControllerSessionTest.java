package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyapp.db.DatabaseConnection;
import com.studyapp.security.CredentialStore;
import com.studyapp.security.KeyFile;
import com.studyapp.security.KeyValueStore;
import com.studyapp.security.LoadResult;

/**
 * Signing out must leave nothing behind: no saved login, no session login
 * and no data or unsaved changes in memory. Uses an in-memory store and a
 * temporary folder, never the registry, the user profile or a database.
 */
class MainControllerSessionTest {

    private static class MapStore implements KeyValueStore {
        final Map<String, String> values = new HashMap<>();

        @Override
        public String get(String key) {
            return values.get(key);
        }

        @Override
        public void put(String key, String value) {
            values.put(key, value);
        }

        @Override
        public void remove(String key) {
            values.remove(key);
        }

        @Override
        public void removeAll() {
            values.clear();
        }
    }

    @TempDir
    Path temp;

    private MapStore map;
    private MainController controller;

    @BeforeEach
    void setUp() {
        map = new MapStore();
        CredentialHandler.useStore(new CredentialStore(map, new KeyFile(temp)));
        controller = new MainController();
    }

    @AfterEach
    void tearDown() {
        DatabaseConnection.clearCredentials();
        // Later tests must not reach the real store by accident either.
        CredentialHandler.useStore(new CredentialStore(new MapStore(), new KeyFile(temp)));
    }

    @Test
    void resetSessionDropsDataAndUnsavedChanges() throws Exception {
        controller.createDeck("Biology", "cells");
        assertTrue(controller.hasUnsavedChanges());
        assertEquals(1, controller.allDecks().size());

        controller.resetSession();

        assertFalse(controller.hasUnsavedChanges());
        assertTrue(controller.allDecks().isEmpty());
        assertNull(controller.getAutoLoginMessage());
    }

    @Test
    void signOutRemovesTheSavedLoginTheKeyAndTheSession() throws Exception {
        assertTrue(CredentialHandler.save("studybuddy", "Secret-Value-123"));
        DatabaseConnection.setCredentials("studybuddy", "Secret-Value-123");
        controller.createDeck("Biology", "cells");
        assertEquals("studybuddy", controller.getSignedInUsername());
        assertTrue(Files.exists(temp.resolve("credential.key")));

        controller.signOut();

        assertTrue(map.values.isEmpty());
        assertFalse(Files.exists(temp.resolve("credential.key")));
        assertEquals(LoadResult.Status.NONE, CredentialHandler.load().status());
        assertNull(controller.getSignedInUsername());
        assertFalse(controller.hasUnsavedChanges());
        assertTrue(controller.allDecks().isEmpty());
    }

    @Test
    void autoLoginAfterSignOutFindsNothingAndGivesNoMessage() {
        CredentialHandler.save("studybuddy", "Secret-Value-123");
        controller.signOut();

        assertFalse(controller.tryAutoLogin());
        assertNull(controller.getAutoLoginMessage());
    }

    @Test
    void unreadableSavedLoginGivesItsMessageOnceAndNoConnectionAttempt() throws Exception {
        CredentialHandler.save("studybuddy", "Secret-Value-123");
        Files.delete(temp.resolve("credential.key"));

        assertFalse(controller.tryAutoLogin());
        assertEquals(MainController.MSG_SAVED_LOGIN_UNREADABLE, controller.getAutoLoginMessage());

        assertFalse(controller.tryAutoLogin());
        assertNull(controller.getAutoLoginMessage(), "The message is shown once, not on every start");
    }
}
