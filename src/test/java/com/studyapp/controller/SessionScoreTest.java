package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SessionScoreTest {

    @Test
    void retryAfterAWrongAnswerDoesNotEarnThePoint() {
        SessionScore score = new SessionScore(2);
        assertTrue(score.record(0, false));
        assertFalse(score.record(0, true));
        assertEquals(0, score.correctCount());
        assertEquals(1, score.answeredCount());
    }

    @Test
    void wrongRetryDoesNotLoseThePoint() {
        SessionScore score = new SessionScore(2);
        assertTrue(score.record(0, true));
        assertFalse(score.record(0, false));
        assertEquals(1, score.correctCount());
        assertEquals(50, score.percentCorrect());
    }

    @Test
    void percentCountsAllCardsInTheSession() {
        SessionScore score = new SessionScore(3);
        score.record(0, true);
        score.record(1, false);
        assertEquals(33, score.percentCorrect());
        assertEquals(0, new SessionScore(0).percentCorrect());
    }

    @Test
    void streakCountsFirstTriesInARow() {
        SessionScore score = new SessionScore(4);
        score.record(0, true);
        score.record(1, true);
        score.record(2, false);
        score.record(2, true);
        assertEquals(0, score.streak());
        score.record(3, true);
        assertEquals(1, score.streak());
        assertEquals(2, score.bestStreak());
    }

    @Test
    void missedCardsComeBackWithoutChangingTheScore() {
        SessionScore score = new SessionScore(2);
        score.record(0, false);
        assertFalse(score.allAnswered());
        score.record(1, true);
        assertTrue(score.allAnswered());
        assertEquals(java.util.List.of(0), score.missedIndexes());
        assertFalse(score.record(2, true));
        assertFalse(score.record(2, false));
        assertEquals(1, score.correctCount());
        assertEquals(2, score.answeredCount());
        assertEquals(1, score.streak());
        assertEquals(java.util.List.of(0), score.missedIndexes());
    }
}
