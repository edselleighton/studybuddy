package com.studyapp.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class DifficultyTest {

    @Test
    void labelsAreTheTextStoredInTheDatabaseAndInFiles() {
        assertEquals("Easy", Difficulty.EASY.label());
        assertEquals("Medium", Difficulty.MEDIUM.label());
        assertEquals("Hard", Difficulty.HARD.label());
        assertEquals("Hard", Difficulty.HARD.toString());
    }

    @Test
    void parseIgnoresCaseAndSurroundingSpaces() {
        assertEquals(Difficulty.EASY, Difficulty.parse("easy"));
        assertEquals(Difficulty.MEDIUM, Difficulty.parse("MEDIUM"));
        assertEquals(Difficulty.HARD, Difficulty.parse("  Hard "));
    }

    @Test
    void parseGivesNullForMissingOrUnknownText() {
        assertNull(Difficulty.parse(null));
        assertNull(Difficulty.parse(""));
        assertNull(Difficulty.parse("   "));
        assertNull(Difficulty.parse("impossible"));
    }

    @Test
    void normalizeGivesTheLabelOrNull() {
        assertEquals("Easy", Difficulty.normalize("EASY"));
        assertNull(Difficulty.normalize("bogus"));
        assertNull(Difficulty.normalize(null));
        assertNull(Difficulty.labelOf(null));
    }
}
