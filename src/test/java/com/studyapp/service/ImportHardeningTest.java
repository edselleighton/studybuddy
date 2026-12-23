package com.studyapp.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.studyapp.controller.CustomException;
import com.studyapp.model.Deck;
import com.studyapp.model.Difficulty;
import com.studyapp.model.Flashcard;

/** Import size limit and UTF-8 handling for both import formats. */
class ImportHardeningTest {

    private static final String NON_ASCII = "café 日本語 Ωmega 🙂";

    private final JsonImportExportService json = new JsonImportExportService();
    private final CsvImportExportService csv = new CsvImportExportService();

    @TempDir
    Path tmp;

    /** A file one byte over the import limit, made of spaces. */
    private File oversized(String name) throws IOException {
        Path p = tmp.resolve(name);
        byte[] chunk = new byte[1024 * 1024];
        Arrays.fill(chunk, (byte) ' ');
        try (OutputStream out = Files.newOutputStream(p)) {
            for (int i = 0; i < 10; i++) {
                out.write(chunk);
            }
            out.write(' ');
        }
        return p.toFile();
    }

    // ---- Size limit ----

    @Test
    void limitIsTenMegabytes() {
        assertEquals(10L * 1024 * 1024, ImportLimits.MAX_IMPORT_BYTES);
    }

    @Test
    void fileAtTheLimitIsAcceptedAndOneByteOverIsRejected() throws Exception {
        File f = Files.write(tmp.resolve("small.txt"), new byte[100]).toFile();

        assertDoesNotThrow(() -> ImportLimits.requireWithinLimit(f, 100));
        CustomException e = assertThrows(CustomException.class, () -> ImportLimits.requireWithinLimit(f, 99));
        assertTrue(e.getMessage().toLowerCase().contains("too large"));
    }

    @Test
    void missingFileIsLeftForTheReaderToReport() {
        File missing = tmp.resolve("missing.json").toFile();
        assertDoesNotThrow(() -> ImportLimits.requireWithinLimit(missing));
        assertDoesNotThrow(() -> ImportLimits.requireWithinLimit(null));
    }

    @Test
    void oversizedJsonImportIsRejectedBeforeParsing() throws Exception {
        File f = oversized("big.json");
        CustomException e = assertThrows(CustomException.class, () -> json.previewImport(f));
        assertTrue(e.getMessage().contains("too large"), e.getMessage());
        assertTrue(e.getMessage().contains("10 MB"), e.getMessage());
    }

    @Test
    void oversizedCsvImportIsRejectedBeforeParsing() throws Exception {
        File f = oversized("big.csv");
        CustomException e = assertThrows(CustomException.class, () -> csv.previewCards(f));
        assertTrue(e.getMessage().contains("too large"), e.getMessage());
    }

    // ---- UTF-8 ----

    @Test
    void jsonExportIsWrittenAsUtf8() throws Exception {
        File out = tmp.resolve("export.json").toFile();
        json.exportDeckToFile(new Deck(1, "Deck", "desc", LocalDateTime.now()),
                List.of(new Flashcard(0, 1, "Question", NON_ASCII, Difficulty.EASY, LocalDateTime.now())), out);

        String text = Files.readString(out.toPath(), StandardCharsets.UTF_8);
        assertTrue(text.contains(NON_ASCII), "The file must hold the text as UTF-8, whatever the system default");
        assertFalse(text.startsWith("﻿"), "No byte order mark is written");
    }

    @Test
    void jsonImportReadsUtf8() throws Exception {
        Path p = tmp.resolve("utf8.json");
        Files.writeString(p, "[{\"question\":\"Q\",\"answer\":\"" + NON_ASCII + "\",\"difficulty\":\"Easy\"}]",
                StandardCharsets.UTF_8);

        List<CardJson> cards = json.previewCards(p.toFile());

        assertEquals(1, cards.size());
        assertEquals(NON_ASCII, cards.get(0).getAnswer());
    }

    @Test
    void jsonImportAcceptsAByteOrderMark() throws Exception {
        Path p = tmp.resolve("bom.json");
        Files.writeString(p, "﻿[{\"question\":\"Q\",\"answer\":\"A\",\"difficulty\":\"Hard\"}]",
                StandardCharsets.UTF_8);

        List<CardJson> cards = json.previewCards(p.toFile());

        assertEquals(1, cards.size());
        assertEquals("Q", cards.get(0).getQuestion());
    }

    @Test
    void emptyJsonFileStillFailsCleanly() throws Exception {
        File f = Files.writeString(tmp.resolve("empty.json"), "").toFile();
        assertThrows(CustomException.class, () -> json.previewImport(f));
    }
}
