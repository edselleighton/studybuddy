package com.studyapp.controller;

import com.studyapp.db.ConnectionStatus;
import com.studyapp.db.DatabaseConnection;
import java.util.prefs.Preferences;

public class CredentialHandler {
    private static final Preferences prefs = Preferences.userRoot().node("com/studyapp");

    public static void save(String username, String password) {
        prefs.put("username", username);
        prefs.put("password", password);
    }

    public static String getUsername() {
        return prefs.get("username", "");
    }

    public static String getPassword() {
        return prefs.get("password", "");
    }

    public static void clear() {
        prefs.remove("username");
        prefs.remove("password");
    }

    public static boolean hasSavedCredentials() {
        return !getUsername().isEmpty() && !getPassword().isEmpty();
    }

    /**
     * Checks the saved credentials against the server. They are cleared only
     * when the server rejects them; if the server cannot be reached they are
     * kept, so auto-login works again once the server is back.
     * Call only when {@link #hasSavedCredentials()} is true.
     */
    public static ConnectionStatus validateCredentials() {
        ConnectionStatus status = DatabaseConnection.checkConnection(getUsername(), getPassword());
        applyValidationResult(status, getUsername(), getPassword());
        return status;
    }

    private static void applyValidationResult(ConnectionStatus status, String username, String password) {
        if (status == ConnectionStatus.OK) {
            DatabaseConnection.setCredentials(username, password);
        } else if (shouldClearSavedCredentials(status)) {
            clear();
        }
    }

    static boolean shouldClearSavedCredentials(ConnectionStatus status) {
        return status == ConnectionStatus.BAD_CREDENTIALS;
    }
}