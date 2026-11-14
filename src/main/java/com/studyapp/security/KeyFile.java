package com.studyapp.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * The AES key that protects the saved login, kept in its own file in the
 * user's profile (away from the encrypted login, which is in Preferences).
 *
 * <p>File format (must stay readable by every later version): one ASCII
 * line, {@code "SAK1:" + Base64(32 random bytes)}.
 *
 * <p>The file relies on the access rules it inherits from the profile
 * folder. Any program running as the same Windows user can read it.
 */
public final class KeyFile {

    static final String FILE_NAME = "credential.key";
    static final String MARKER = "SAK1:";
    static final int KEY_BYTES = 32;
    /** A valid file is about 50 bytes; anything much larger is not ours. */
    private static final long MAX_FILE_BYTES = 1024;

    private static final Logger LOG = Logger.getLogger(KeyFile.class.getName());
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Path dir;
    private final Path file;

    public KeyFile(Path dir) {
        this.dir = Objects.requireNonNull(dir, "dir");
        this.file = dir.resolve(FILE_NAME);
    }

    Path path() {
        return file;
    }

    /** The key, or empty when the file is missing, unreadable or malformed. */
    public Optional<SecretKey> load() {
        try {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file) > MAX_FILE_BYTES) {
                return Optional.empty();
            }
            String text = Files.readString(file, StandardCharsets.US_ASCII).trim();
            if (!text.startsWith(MARKER)) {
                return Optional.empty();
            }
            byte[] raw = Base64.getDecoder().decode(text.substring(MARKER.length()));
            try {
                if (raw.length != KEY_BYTES) {
                    return Optional.empty();
                }
                return Optional.of(new SecretKeySpec(raw, "AES"));
            } finally {
                Arrays.fill(raw, (byte) 0);
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "The credential key file could not be read: " + e.getClass().getName());
            return Optional.empty();
        }
    }

    /**
     * Returns the existing key, or writes a new random one. A valid key file
     * is never overwritten; a malformed one is replaced.
     */
    public SecretKey create() throws IOException {
        Optional<SecretKey> existing = load();
        if (existing.isPresent()) {
            return existing.get();
        }

        Files.createDirectories(dir);
        byte[] raw = new byte[KEY_BYTES];
        RANDOM.nextBytes(raw);
        Path temp = Files.createTempFile(dir, "credential", ".tmp");
        try {
            restrictToOwner(temp);
            String line = MARKER + Base64.getEncoder().encodeToString(raw) + System.lineSeparator();
            Files.writeString(temp, line, StandardCharsets.US_ASCII);
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return new SecretKeySpec(raw, "AES");
        } finally {
            Arrays.fill(raw, (byte) 0);
            Files.deleteIfExists(temp);
        }
    }

    /** Removes the key file. Returns false if it is still there afterwards. */
    public boolean delete() {
        try {
            Files.deleteIfExists(file);
            return true;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "The credential key file could not be deleted: " + e.getClass().getName());
            return false;
        }
    }

    /** Owner-only permissions where the file system has them (not on Windows). */
    private static void restrictToOwner(Path path) {
        try {
            if (path.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.FINE, "Could not restrict the key file permissions", e);
        }
    }
}
