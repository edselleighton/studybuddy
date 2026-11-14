package com.studyapp.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyapp.security.LoadResult.Status;

/** Uses an in-memory store and a temporary folder; never the registry or the user profile. */
class CredentialStoreTest {

    private static final String USER = "studybuddy";
    private static final String PASS = "Secret-Value-123";

    /** In-memory stand-in for the Preferences node. */
    private static class MapStore implements KeyValueStore {
        final Map<String, String> values = new HashMap<>();
        boolean failOnPut;
        boolean failOnRemoveAll;

        @Override
        public String get(String key) {
            return values.get(key);
        }

        @Override
        public void put(String key, String value) {
            if (failOnPut) {
                throw new IllegalStateException("store is read-only");
            }
            values.put(key, value);
        }

        @Override
        public void remove(String key) {
            values.remove(key);
        }

        @Override
        public void removeAll() {
            if (failOnRemoveAll) {
                throw new IllegalStateException("cannot remove node");
            }
            values.clear();
        }
    }

    @TempDir
    Path temp;

    private MapStore map;
    private Path keyPath;
    private CredentialStore store;

    @BeforeEach
    void setUp() {
        map = new MapStore();
        keyPath = temp.resolve("credential.key");
        store = new CredentialStore(map, new KeyFile(temp));
    }

    private void assertNoPlainText() {
        for (Map.Entry<String, String> entry : map.values.entrySet()) {
            assertFalse(entry.getValue().contains(PASS), "password found under key " + entry.getKey());
            assertFalse(entry.getValue().contains(USER), "username found under key " + entry.getKey());
        }
        assertNull(map.values.get("username"));
        assertNull(map.values.get("password"));
    }

    @Test
    void nothingSavedGivesNone() {
        LoadResult result = store.load();
        assertEquals(Status.NONE, result.status());
        assertFalse(result.hasLogin());
        assertFalse(Files.exists(keyPath), "Loading must not create a key file");
    }

    @Test
    void savedLoginLoadsBack() {
        assertTrue(store.save(USER, PASS));

        LoadResult result = store.load();

        assertEquals(Status.OK, result.status());
        assertEquals(USER, result.login().username());
        assertEquals(PASS, result.login().password());
    }

    @Test
    void savedValueContainsNeitherUsernameNorPassword() throws Exception {
        store.save(USER, PASS);

        assertEquals(1, map.values.size());
        assertTrue(map.values.get("credentials").startsWith("v1:"));
        assertNoPlainText();
        String keyText = Files.readString(keyPath, StandardCharsets.US_ASCII);
        assertFalse(keyText.contains(PASS));
        assertFalse(keyText.contains(USER));
    }

    @Test
    void savingAgainKeepsTheSameKeyFile() throws Exception {
        store.save(USER, PASS);
        String keyBefore = Files.readString(keyPath, StandardCharsets.US_ASCII);
        String tokenBefore = map.values.get("credentials");

        store.save(USER, "another-password");

        assertEquals(keyBefore, Files.readString(keyPath, StandardCharsets.US_ASCII));
        assertNotEquals(tokenBefore, map.values.get("credentials"));
        assertEquals("another-password", store.load().login().password());
    }

    @Test
    void legacyPlainTextLoginIsMigrated() {
        map.values.put("username", USER);
        map.values.put("password", PASS);

        LoadResult result = store.load();

        assertEquals(Status.MIGRATED, result.status());
        assertEquals(USER, result.login().username());
        assertEquals(PASS, result.login().password());
        assertNoPlainText();
        assertTrue(Files.exists(keyPath));

        LoadResult second = store.load();
        assertEquals(Status.OK, second.status());
        assertEquals(PASS, second.login().password());
    }

    @Test
    void legacyLoginWinsOverAnOlderEncryptedOne() {
        store.save("old-user", "old-password");
        map.values.put("username", USER);
        map.values.put("password", PASS);

        LoadResult result = store.load();

        assertEquals(Status.MIGRATED, result.status());
        assertEquals(USER, result.login().username());
        assertEquals(USER, store.load().login().username());
        assertNoPlainText();
    }

    @Test
    void migrationThatCannotWriteTheKeyStillRemovesThePlainText() throws Exception {
        Path blocker = Files.writeString(temp.resolve("blocker"), "a file, not a folder");
        store = new CredentialStore(map, new KeyFile(blocker.resolve("StudyAssistant")));
        map.values.put("username", USER);
        map.values.put("password", PASS);

        LoadResult result = store.load();

        assertEquals(Status.MIGRATED, result.status(), "The login is still usable for this session");
        assertEquals(PASS, result.login().password());
        assertTrue(map.values.isEmpty(), "No plain text and no half-written login may remain");
        assertEquals(Status.NONE, store.load().status());
    }

    @Test
    void migrationThatCannotWriteTheStoreStillRemovesThePlainText() {
        map.values.put("username", USER);
        map.values.put("password", PASS);
        map.failOnPut = true;

        LoadResult result = store.load();

        assertEquals(Status.MIGRATED, result.status());
        assertTrue(map.values.isEmpty());
    }

    @Test
    void incompleteLegacyValuesAreRemovedAndIgnored() {
        map.values.put("username", USER);

        assertEquals(Status.NONE, store.load().status());
        assertTrue(map.values.isEmpty());

        map.values.put("username", USER);
        map.values.put("password", "");
        assertEquals(Status.NONE, store.load().status());
        assertTrue(map.values.isEmpty());
    }

    @Test
    void missingKeyFileMakesTheLoginUnreadableAndClearsIt() throws Exception {
        store.save(USER, PASS);
        Files.delete(keyPath);

        LoadResult result = store.load();

        assertEquals(Status.UNREADABLE, result.status());
        assertFalse(result.hasLogin());
        assertTrue(map.values.isEmpty());
        assertEquals(Status.NONE, store.load().status(), "The message is shown once, not on every start");
    }

    @Test
    void corruptKeyFileMakesTheLoginUnreadableAndIsDeleted() throws Exception {
        store.save(USER, PASS);
        Files.writeString(keyPath, "garbage", StandardCharsets.US_ASCII);

        assertEquals(Status.UNREADABLE, store.load().status());
        assertTrue(map.values.isEmpty());
        assertFalse(Files.exists(keyPath));
    }

    @Test
    void keyFromAnotherInstallMakesTheLoginUnreadable() throws Exception {
        store.save(USER, PASS);
        Files.delete(keyPath);
        new KeyFile(temp).create();

        assertEquals(Status.UNREADABLE, store.load().status());
        assertTrue(map.values.isEmpty());
        assertFalse(Files.exists(keyPath));
    }

    @Test
    void tamperedOrUnknownTokenIsUnreadable() {
        store.save(USER, PASS);
        String token = map.values.get("credentials");

        map.values.put("credentials", token.substring(0, token.length() - 4) + "AAAA");
        assertEquals(Status.UNREADABLE, store.load().status());
        assertTrue(map.values.isEmpty());

        store.save(USER, PASS);
        map.values.put("credentials", "v9:" + map.values.get("credentials").substring(3));
        assertEquals(Status.UNREADABLE, store.load().status());
        assertTrue(map.values.isEmpty());
    }

    @Test
    void saveThatCannotPersistReturnsFalseAndWritesNoPlainText() {
        map.failOnPut = true;

        assertFalse(store.save(USER, PASS));

        assertTrue(map.values.isEmpty());
        assertEquals(Status.NONE, store.load().status());
    }

    @Test
    void saveThatCannotCreateTheKeyReturnsFalse() throws Exception {
        Path blocker = Files.writeString(temp.resolve("blocker"), "a file, not a folder");
        store = new CredentialStore(map, new KeyFile(blocker.resolve("StudyAssistant")));

        assertFalse(store.save(USER, PASS));
        assertTrue(map.values.isEmpty());
    }

    @Test
    void clearRemovesTheLoginLegacyValuesAndTheKeyFile() {
        store.save(USER, PASS);
        map.values.put("username", USER);
        map.values.put("password", PASS);

        store.clear();

        assertTrue(map.values.isEmpty());
        assertFalse(Files.exists(keyPath));
        assertEquals(Status.NONE, store.load().status());
    }

    @Test
    void clearStillRemovesEverythingWhenTheNodeCannotBeRemoved() {
        store.save(USER, PASS);
        map.values.put("username", USER);
        map.values.put("password", PASS);
        map.failOnRemoveAll = true;

        store.clear();

        assertTrue(map.values.isEmpty());
        assertFalse(Files.exists(keyPath));
    }

    @Test
    void clearWithNothingSavedIsSafe() {
        store.clear();
        assertEquals(Status.NONE, store.load().status());
    }

    @Test
    void savedLoginToStringHidesThePassword() {
        String text = new SavedLogin(USER, PASS).toString();
        assertFalse(text.contains(PASS));
        assertTrue(text.contains(USER));
    }
}
