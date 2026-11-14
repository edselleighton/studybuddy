package com.studyapp.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Application logging on java.util.logging. Besides the console, messages
 * go to a small rotating file, because the installed app has no console:
 * {@code %APPDATA%\StudyAssistant\logs\study-assistant-0.log}.
 *
 * <p>Never log passwords or the encrypted saved login.
 */
public final class AppLog {

    /** Shown to users in error messages so they can find the log. */
    public static final String LOG_FOLDER_HINT = "%APPDATA%\\StudyAssistant\\logs";

    static final String FILE_PATTERN = "study-assistant-%g.log";
    private static final int MAX_FILE_BYTES = 1_000_000;
    private static final int FILE_COUNT = 3;

    private static FileHandler fileHandler;

    private AppLog() {
    }

    public static Logger get(Class<?> type) {
        return Logger.getLogger(type.getName());
    }

    /** Starts file logging. Safe to call more than once; never throws. */
    public static synchronized void init() {
        init(AppPaths.dataDir().resolve("logs"));
    }

    static synchronized void init(Path logDir) {
        if (fileHandler != null) {
            return;
        }
        Logger root = Logger.getLogger("");
        try {
            Files.createDirectories(logDir);
            // '%' has a special meaning in the pattern, so escape any in the folder name.
            String folder = logDir.toAbsolutePath().toString().replace("%", "%%");
            FileHandler handler = new FileHandler(folder + "/" + FILE_PATTERN, MAX_FILE_BYTES, FILE_COUNT, true);
            handler.setFormatter(new SimpleFormatter());
            handler.setLevel(Level.INFO);
            handler.setEncoding("UTF-8");
            root.addHandler(handler);
            fileHandler = handler;
        } catch (IOException | RuntimeException e) {
            root.log(Level.WARNING, "File logging could not be started; logging to the console only: "
                    + e.getClass().getName());
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                get(AppLog.class).log(Level.SEVERE, "Unexpected error on thread " + thread.getName(), error));
    }

    /** Stops file logging and releases the log file. For tests. */
    static synchronized void shutdown() {
        if (fileHandler != null) {
            Logger.getLogger("").removeHandler(fileHandler);
            fileHandler.close();
            fileHandler = null;
        }
        Thread.setDefaultUncaughtExceptionHandler(null);
    }
}
