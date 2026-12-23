package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.studyapp.model.Deck;
import com.studyapp.model.Difficulty;
import com.studyapp.model.Flashcard;

/**
 * Card difficulty, exercised through the in-memory paths of the
 * controllers (no database access).
 */
class FlashcardDifficultyTest {

    private MainController controller;
    private int deckID;

    @BeforeEach
    void setUp() throws Exception {
        controller = new MainController();
        Deck deck = controller.createDeck("Biology", "cells");
        deckID = deck.getDeckID();
    }

    private String messageOf(String question, String answer, String difficulty) {
        return assertThrows(CustomException.class,
                () -> controller.createFlashcard(deckID, question, answer, difficulty)).getMessage();
    }

    @Test
    void difficultyTextIsReadIgnoringCase() throws Exception {
        assertEquals(Difficulty.EASY, controller.createFlashcard(deckID, "Q1", "A1", "easy").getDifficulty());
        assertEquals(Difficulty.MEDIUM, controller.createFlashcard(deckID, "Q2", "A2", "MEDIUM").getDifficulty());
        assertEquals(Difficulty.HARD, controller.createFlashcard(deckID, "Q3", "A3", " Hard ").getDifficulty());
    }

    @Test
    void missingAndUnknownDifficultyAreRejected() {
        assertEquals("Difficulty field cannot be empty.", messageOf("Q", "A", null));
        assertEquals("Difficulty field cannot be empty.", messageOf("Q", "A", "  "));
        assertEquals("Difficulty must be either Easy, Medium, or Hard.", messageOf("Q", "A", "impossible"));
        assertTrue(controller.allFlashcards().isEmpty());
    }

    @Test
    void emptyQuestionIsReportedBeforeABadDifficulty() {
        assertEquals("Question field cannot be empty.", messageOf(" ", "A", "impossible"));
        assertEquals("Answer field cannot be empty.", messageOf("Q", "", "impossible"));
    }

    @Test
    void cardsAreCountedByDifficulty() throws Exception {
        controller.createFlashcard(deckID, "Q1", "A1", "Easy");
        controller.createFlashcard(deckID, "Q2", "A2", "EASY");
        controller.createFlashcard(deckID, "Q3", "A3", "Hard");

        assertEquals(2, controller.getEasyFlashcards().size());
        assertEquals(0, controller.getMediumFlashcards().size());
        assertEquals(1, controller.getHardFlashcards().size());
    }

    @Test
    void updatingACardWithoutDifficultyIsRejected() throws Exception {
        Flashcard card = controller.createFlashcard(deckID, "Q", "A", "Easy");
        card.setDifficulty(null);

        assertEquals("Difficulty field cannot be empty.",
                assertThrows(CustomException.class, () -> controller.updateFlashcard(card)).getMessage());
    }

    @Test
    void parseDifficultyGivesTheMessagesShownInTheCardScreen() throws Exception {
        assertEquals(Difficulty.HARD, MainController.parseDifficulty("HARD"));
        assertEquals("Difficulty field cannot be empty.",
                assertThrows(CustomException.class, () -> MainController.parseDifficulty("")).getMessage());
        assertEquals("Difficulty must be either Easy, Medium, or Hard.",
                assertThrows(CustomException.class, () -> MainController.parseDifficulty("x")).getMessage());
    }
}
