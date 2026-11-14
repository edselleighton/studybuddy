package com.studyapp.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AppPathsTest {

    @TempDir
    Path temp;

    @Test
    void windowsUsesAppData() {
        String appData = temp.resolve("Roaming").toString();
        Path dir = AppPaths.dataDir(Map.of("APPDATA", appData), temp.toString(), "Windows 11");
        assertEquals(Paths.get(appData, "StudyAssistant"), dir);
    }

    @Test
    void windowsFallsBackToTheProfileWhenAppDataIsMissingOrBlank() {
        Path expected = temp.resolve("AppData").resolve("Roaming").resolve("StudyAssistant");
        assertEquals(expected, AppPaths.dataDir(Map.of(), temp.toString(), "Windows 10"));
        assertEquals(expected, AppPaths.dataDir(Map.of("APPDATA", "  "), temp.toString(), "Windows 10"));
        assertEquals(expected, AppPaths.dataDir(null, temp.toString(), "Windows 10"));
    }

    @Test
    void windowsIgnoresARelativeAppData() {
        Path expected = temp.resolve("AppData").resolve("Roaming").resolve("StudyAssistant");
        assertEquals(expected, AppPaths.dataDir(Map.of("APPDATA", "relative\\folder"), temp.toString(), "Windows 11"));
    }

    @Test
    void otherSystemsUseAHiddenFolderInTheHomeDirectory() {
        Path expected = temp.resolve(".studyassistant");
        assertEquals(expected, AppPaths.dataDir(Map.of("APPDATA", "ignored"), temp.toString(), "Linux"));
        assertEquals(expected, AppPaths.dataDir(Map.of(), temp.toString(), "Mac OS X"));
        assertEquals(expected, AppPaths.dataDir(Map.of(), temp.toString(), null));
    }

    @Test
    void missingHomeFallsBackToTheWorkingDirectory() {
        assertEquals(Paths.get(".", ".studyassistant"), AppPaths.dataDir(Map.of(), null, "Linux"));
    }

    @Test
    void realDataDirEndsWithTheAppFolder() {
        String name = AppPaths.dataDir().getFileName().toString();
        assertTrue(name.equals("StudyAssistant") || name.equals(".studyassistant"));
    }
}
