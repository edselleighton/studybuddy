package com.studyapp.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.stream.Stream;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KeyFileTest {

    @TempDir
    Path temp;

    private static String validLine() {
        return "SAK1:" + Base64.getEncoder().encodeToString(new byte[32]);
    }

    @Test
    void missingFileGivesNoKey() {
        assertTrue(new KeyFile(temp).load().isEmpty());
    }

    @Test
    void createMakesTheFolderAndA256BitKey() throws Exception {
        Path dir = temp.resolve("nested").resolve("StudyAssistant");
        KeyFile keyFile = new KeyFile(dir);

        SecretKey key = keyFile.create();

        assertEquals("AES", key.getAlgorithm());
        assertEquals(32, key.getEncoded().length);
        assertTrue(Files.isRegularFile(dir.resolve("credential.key")));
        String text = Files.readString(dir.resolve("credential.key"), StandardCharsets.US_ASCII);
        assertTrue(text.startsWith("SAK1:"));
        try (Stream<Path> files = Files.list(dir)) {
            assertEquals(1, files.count(), "No temporary file may be left behind");
        }
    }

    @Test
    void reloadGivesTheSameKey() throws Exception {
        SecretKey created = new KeyFile(temp).create();
        SecretKey loaded = new KeyFile(temp).load().orElseThrow();
        assertArrayEquals(created.getEncoded(), loaded.getEncoded());
    }

    @Test
    void createDoesNotOverwriteAValidKey() throws Exception {
        KeyFile keyFile = new KeyFile(temp);
        SecretKey first = keyFile.create();
        SecretKey second = keyFile.create();
        assertArrayEquals(first.getEncoded(), second.getEncoded());
    }

    @Test
    void twoKeyFilesGetDifferentKeys() throws Exception {
        SecretKey a = new KeyFile(temp.resolve("a")).create();
        SecretKey b = new KeyFile(temp.resolve("b")).create();
        assertFalse(java.util.Arrays.equals(a.getEncoded(), b.getEncoded()));
    }

    @Test
    void malformedFilesGiveNoKey() throws Exception {
        Path file = temp.resolve("credential.key");
        String[] contents = {
            "",
            "SAK1:",
            "SAK1:" + Base64.getEncoder().encodeToString(new byte[16]),
            "SAK1:" + Base64.getEncoder().encodeToString(new byte[33]),
            "SAK2:" + Base64.getEncoder().encodeToString(new byte[32]),
            Base64.getEncoder().encodeToString(new byte[32]),
            "SAK1:not base64!!",
            "x".repeat(5000),
        };
        for (String content : contents) {
            Files.writeString(file, content, StandardCharsets.US_ASCII);
            assertTrue(new KeyFile(temp).load().isEmpty(), "content: " + content.substring(0, Math.min(20, content.length())));
        }
    }

    @Test
    void validFileWithTrailingNewlineLoads() throws Exception {
        Files.writeString(temp.resolve("credential.key"), validLine() + "\r\n", StandardCharsets.US_ASCII);
        assertTrue(new KeyFile(temp).load().isPresent());
    }

    @Test
    void createReplacesAMalformedFile() throws Exception {
        Path file = temp.resolve("credential.key");
        Files.writeString(file, "garbage", StandardCharsets.US_ASCII);

        new KeyFile(temp).create();

        assertNotEquals("garbage", Files.readString(file, StandardCharsets.US_ASCII));
        assertTrue(new KeyFile(temp).load().isPresent());
    }

    @Test
    void createFailsWhenTheFolderCannotBeMade() throws Exception {
        Path blocker = Files.writeString(temp.resolve("blocker"), "a file, not a folder");
        KeyFile keyFile = new KeyFile(blocker.resolve("StudyAssistant"));
        assertThrows(IOException.class, keyFile::create);
    }

    @Test
    void deleteRemovesTheFileAndIsSafeToRepeat() throws Exception {
        KeyFile keyFile = new KeyFile(temp);
        keyFile.create();

        assertTrue(keyFile.delete());
        assertFalse(Files.exists(temp.resolve("credential.key")));
        assertTrue(keyFile.delete());
        assertTrue(keyFile.load().isEmpty());
    }
}
