package com.studyapp.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Rows are read from a stand-in result set, so no database is needed.
 */
class ObjectFactoryTest {

    private static final LocalDateTime WHEN = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

    private final ObjectFactory factory = new ObjectFactory();

    /** A result set positioned on one row with the given column values. */
    private static ResultSet row(Map<String, Object> values) {
        return (ResultSet) Proxy.newProxyInstance(
                ObjectFactoryTest.class.getClassLoader(),
                new Class<?>[] {ResultSet.class},
                (proxy, method, args) -> {
                    Object value = values.get((String) args[0]);
                    return switch (method.getName()) {
                        case "getInt" -> value == null ? 0 : value;
                        case "getBoolean" -> value != null && (Boolean) value;
                        case "getString", "getObject" -> value;
                        default -> throw new UnsupportedOperationException(method.getName());
                    };
                });
    }

    /** A result set whose every read fails. */
    private static ResultSet brokenRow(SQLException error) {
        return (ResultSet) Proxy.newProxyInstance(
                ObjectFactoryTest.class.getClassLoader(),
                new Class<?>[] {ResultSet.class},
                (proxy, method, args) -> {
                    throw error;
                });
    }

    @Test
    void cardIsReadWithItsDifficultyAsAnEnum() throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("card_id", 7);
        values.put("deck_id", 3);
        values.put("question", "Q");
        values.put("answer", "A");
        values.put("difficulty", "Hard");
        values.put("created_at", WHEN);

        Flashcard card = factory.createNewCard(row(values));

        assertEquals(7, card.getCardID());
        assertEquals(3, card.getDeckID());
        assertEquals("Q", card.getQuestion());
        assertEquals("A", card.getAnswer());
        assertEquals(Difficulty.HARD, card.getDifficulty());
        assertEquals(WHEN, card.getCreatedAt());
    }

    @Test
    void cardWithoutDifficultyHasNone() throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("card_id", 7);
        values.put("deck_id", 3);
        values.put("question", "Q");
        values.put("answer", "A");
        values.put("created_at", WHEN);

        assertNull(factory.createNewCard(row(values)).getDifficulty());
    }

    @Test
    void timestampColumnsAreConvertedAndNullEndStaysNull() throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("session_id", 5);
        values.put("deck_id", 3);
        values.put("started_at", Timestamp.valueOf(WHEN));

        StudySession session = factory.createStudySession(row(values));

        assertEquals(5, session.getSessionID());
        assertEquals(WHEN, session.getStartedAt());
        assertNull(session.getEndedAt());
    }

    @Test
    void deckAndReviewAreRead() throws Exception {
        Map<String, Object> deckValues = new HashMap<>();
        deckValues.put("deck_id", 2);
        deckValues.put("name", "Biology");
        deckValues.put("description", "cells");
        deckValues.put("created_at", WHEN);
        Deck deck = factory.createNewDeck(row(deckValues));
        assertEquals(2, deck.getDeckID());
        assertEquals("Biology", deck.getName());
        assertEquals("cells", deck.getDescription());
        assertEquals(WHEN, deck.getCreatedAt());

        Map<String, Object> reviewValues = new HashMap<>();
        reviewValues.put("review_id", 9);
        reviewValues.put("session_id", 5);
        reviewValues.put("card_id", 7);
        reviewValues.put("reviewed_at", WHEN);
        reviewValues.put("is_correct", true);
        CardReview review = factory.createNewReview(row(reviewValues));
        assertEquals(9, review.getReviewID());
        assertEquals(5, review.getStudySessionID());
        assertEquals(7, review.getFlashcardID());
        assertEquals(WHEN, review.getReviewedAt());
        assertEquals(true, review.isCorrect());
    }

    @Test
    void unreadableRowThrowsInsteadOfGivingNull() {
        // Audit #6: a failed read used to be logged and turned into a null row.
        SQLException error = new SQLException("Column 'name' not found.", "S0022");

        assertSame(error, assertThrows(SQLException.class, () -> factory.createNewDeck(brokenRow(error))));
        assertSame(error, assertThrows(SQLException.class, () -> factory.createNewCard(brokenRow(error))));
        assertSame(error, assertThrows(SQLException.class, () -> factory.createStudySession(brokenRow(error))));
        assertSame(error, assertThrows(SQLException.class, () -> factory.createNewReview(brokenRow(error))));
    }
}
