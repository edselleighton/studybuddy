package com.studyapp.controller;

import com.studyapp.db.ConnectionStatus;
import com.studyapp.db.DatabaseConnection;
import com.studyapp.security.CredentialStore;
import com.studyapp.security.KeyFile;
import com.studyapp.security.LoadResult;
import com.studyapp.security.PreferencesKeyValueStore;
import com.studyapp.security.SavedLogin;
import com.studyapp.util.AppPaths;

/**
 * The saved MySQL login of this Windows user. The login is stored
 * encrypted; see {@link CredentialStore} for what that does and does not
 * protect against.
 */
public class CredentialHandler {

    /** Created on first use, so that loading this class touches neither the registry nor the disk. */
    private static CredentialStore store;

    private static synchronized CredentialStore store() {
        if (store == null) {
            store = new CredentialStore(new PreferencesKeyValueStore(), new KeyFile(AppPaths.dataDir()));
        }
        return store;
    }

    /** Replaces the store. For tests only. */
    static synchronized void useStore(CredentialStore replacement) {
        store = replacement;
    }

    /** Saves the login encrypted. Returns false if it could not be saved. */
    public static boolean save(String username, String password) {
        return store().save(username, password);
    }

    /** Reads the saved login, converting a plain-text one from version 1. */
    public static LoadResult load() {
        return store().load();
    }

    /** Removes the saved login and its key. */
    public static void clear() {
        store().clear();
    }

    /**
     * Checks a saved login against the server. It is cleared only when the
     * server rejects it; if the server cannot be reached it is kept, so
     * auto-login works again once the server is back.
     */
    public static ConnectionStatus validate(SavedLogin login) {
        ConnectionStatus status = DatabaseConnection.checkConnection(login.username(), login.password());
        if (status == ConnectionStatus.OK) {
            DatabaseConnection.setCredentials(login.username(), login.password());
        } else if (shouldClearSavedCredentials(status)) {
            clear();
        }
        return status;
    }

    static boolean shouldClearSavedCredentials(ConnectionStatus status) {
        return status == ConnectionStatus.BAD_CREDENTIALS;
    }
}
