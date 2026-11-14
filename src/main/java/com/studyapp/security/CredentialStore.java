package com.studyapp.security;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.crypto.SecretKey;

/**
 * Saves the MySQL login encrypted. The encrypted login goes into the
 * {@link KeyValueStore} and the key into the {@link KeyFile}, so the two
 * halves are in different places.
 *
 * <p>What this protects against: someone seeing the login in a registry
 * export, a screenshot of regedit, or a backup that holds only one of the
 * two places. What it does not protect against: any program running as the
 * same Windows user, or an administrator, because both halves are readable
 * by that account.
 *
 * <p>Log messages from this class never contain the username, the password
 * or the encrypted value.
 */
public final class CredentialStore {

    /** Encrypted login written by version 2. */
    static final String KEY_CREDENTIALS = "credentials";
    /** Plain-text values written by version 1. */
    static final String KEY_LEGACY_USERNAME = "username";
    static final String KEY_LEGACY_PASSWORD = "password";

    private static final Logger LOG = Logger.getLogger(CredentialStore.class.getName());

    private final KeyValueStore store;
    private final KeyFile keyFile;

    public CredentialStore(KeyValueStore store, KeyFile keyFile) {
        this.store = Objects.requireNonNull(store, "store");
        this.keyFile = Objects.requireNonNull(keyFile, "keyFile");
    }

    /**
     * Reads the saved login. A plain-text login from version 1 is converted
     * and its plain text is always removed, even when the encrypted copy
     * cannot be written. Never throws.
     */
    public LoadResult load() {
        try {
            LoadResult migrated = migrateLegacy();
            if (migrated != null) {
                return migrated;
            }
            return loadEncrypted();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "The saved sign-in could not be read: " + e.getClass().getName());
            return LoadResult.unreadable();
        }
    }

    private LoadResult migrateLegacy() {
        String username = store.get(KEY_LEGACY_USERNAME);
        String password = store.get(KEY_LEGACY_PASSWORD);
        if (username == null && password == null) {
            return null;
        }
        boolean complete = username != null && !username.isEmpty()
                && password != null && !password.isEmpty();
        try {
            if (!complete) {
                return null;
            }
            // The plain-text login wins over an older encrypted one: it is the
            // most recent thing the user typed (for example after running v1 again).
            if (!save(username, password)) {
                LOG.warning("A version 1 sign-in was found but could not be saved encrypted; "
                        + "it is used for this session only.");
            }
            return new LoadResult(LoadResult.Status.MIGRATED, new SavedLogin(username, password));
        } finally {
            removeLegacy();
        }
    }

    private LoadResult loadEncrypted() {
        String token = store.get(KEY_CREDENTIALS);
        if (token == null || token.isEmpty()) {
            return LoadResult.none();
        }
        Optional<SecretKey> key = keyFile.load();
        if (key.isEmpty()) {
            LOG.warning("A saved sign-in exists but its key file is missing or damaged; it was removed.");
            discardUnreadable();
            return LoadResult.unreadable();
        }
        try {
            return new LoadResult(LoadResult.Status.OK, CredentialCipher.decrypt(key.get(), token));
        } catch (GeneralSecurityException e) {
            LOG.warning("The saved sign-in could not be decrypted; it was removed.");
            discardUnreadable();
            return LoadResult.unreadable();
        }
    }

    /**
     * Saves the login encrypted. Returns false when it could not be saved;
     * nothing is ever written in plain text in that case.
     */
    public boolean save(String username, String password) {
        try {
            SecretKey key = keyFile.create();
            String token = CredentialCipher.encrypt(key, username, password);
            store.put(KEY_CREDENTIALS, token);
            return true;
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            LOG.log(Level.WARNING, "The sign-in could not be saved: " + e.getClass().getName());
            return false;
        }
    }

    /** Removes the saved login, any version 1 leftovers and the key file. */
    public void clear() {
        try {
            store.removeAll();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "The saved sign-in could not be removed completely: "
                    + e.getClass().getName());
            removeQuietly(KEY_CREDENTIALS);
            removeLegacy();
        }
        keyFile.delete();
    }

    private void discardUnreadable() {
        removeQuietly(KEY_CREDENTIALS);
        keyFile.delete();
    }

    private void removeLegacy() {
        removeQuietly(KEY_LEGACY_USERNAME);
        removeQuietly(KEY_LEGACY_PASSWORD);
    }

    private void removeQuietly(String key) {
        try {
            store.remove(key);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "A saved value could not be removed: " + e.getClass().getName());
        }
    }
}
