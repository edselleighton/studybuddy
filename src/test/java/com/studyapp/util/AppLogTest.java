package com.studyapp.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** File logging into a temporary folder; never the real profile folder. */
class AppLogTest {

    @TempDir
    Path temp;

    @AfterEach
    void stopFileLogging() {
        AppLog.shutdown();
    }

    @Test
    void writesMessagesAndStackTracesToTheLogFile() throws Exception {
        Path logDir = temp.resolve("logs");
        AppLog.init(logDir);

        Logger log = AppLog.get(AppLogTest.class);
        log.info("hello from the test");
        log.log(Level.SEVERE, "something failed", new IllegalStateException("the cause"));
        log.fine("too detailed for the file");
        AppLog.shutdown();

        Path file = logDir.resolve("study-assistant-0.log");
        assertTrue(Files.isRegularFile(file));
        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(text.contains("hello from the test"));
        assertTrue(text.contains("something failed"));
        assertTrue(text.contains("IllegalStateException: the cause"));
        assertFalse(text.contains("too detailed for the file"));
    }

    @Test
    void initTwiceAddsOnlyOneFileHandler() {
        int before = Logger.getLogger("").getHandlers().length;

        AppLog.init(temp.resolve("logs"));
        AppLog.init(temp.resolve("other"));

        assertEquals(before + 1, Logger.getLogger("").getHandlers().length);
        assertFalse(Files.exists(temp.resolve("other")), "The second call must do nothing");
    }

    @Test
    void folderNameWithPercentSignWorks() throws Exception {
        Path logDir = temp.resolve("100% mine").resolve("logs");
        AppLog.init(logDir);
        AppLog.get(AppLogTest.class).info("percent sign folder");
        AppLog.shutdown();

        assertTrue(Files.isRegularFile(logDir.resolve("study-assistant-0.log")));
    }

    @Test
    void unusableFolderDoesNotThrow() throws Exception {
        Path blocker = Files.writeString(temp.resolve("blocker"), "a file, not a folder");

        assertDoesNotThrow(() -> AppLog.init(blocker.resolve("logs")));
        assertDoesNotThrow(() -> AppLog.get(AppLogTest.class).info("console only"));
    }

    @Test
    void loggerIsNamedAfterTheClass() {
        assertEquals("com.studyapp.util.AppLogTest", AppLog.get(AppLogTest.class).getName());
    }
}
