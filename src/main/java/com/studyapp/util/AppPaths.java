package com.studyapp.util;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;

/**
 * Where the app keeps its per-user files (credential key, logs).
 * This folder is outside the install directory on purpose, so that
 * installing a newer version does not remove it.
 */
public final class AppPaths {

    static final String WINDOWS_DIR_NAME = "StudyAssistant";
    static final String OTHER_DIR_NAME = ".studyassistant";

    private AppPaths() {
    }

    /** {@code %APPDATA%\StudyAssistant} on Windows, {@code ~/.studyassistant} elsewhere. */
    public static Path dataDir() {
        return dataDir(System.getenv(), System.getProperty("user.home"), System.getProperty("os.name"));
    }

    static Path dataDir(Map<String, String> env, String userHome, String osName) {
        String home = (userHome == null || userHome.isBlank()) ? "." : userHome;
        boolean windows = osName != null && osName.toLowerCase(Locale.ROOT).contains("win");
        if (!windows) {
            return Paths.get(home, OTHER_DIR_NAME);
        }
        String appData = env == null ? null : env.get("APPDATA");
        if (appData != null && !appData.isBlank()) {
            try {
                Path base = Paths.get(appData);
                if (base.isAbsolute()) {
                    return base.resolve(WINDOWS_DIR_NAME);
                }
            } catch (RuntimeException e) {
                // Malformed APPDATA: fall back to the profile folder below.
            }
        }
        return Paths.get(home, "AppData", "Roaming", WINDOWS_DIR_NAME);
    }
}
