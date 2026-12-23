package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.studyapp.model.CardReview;
import com.studyapp.model.Flashcard;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StudyStatsTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 1, 1, 12, 0);
    private final List<CardReview> reviews = new ArrayList<>();

    private static Flashcard card(int id) {
        Flashcard card = new Flashcard();
        card.setCardID(id);
        return card;
    }

    private void review(int session, int card, boolean correct) {
        int id = reviews.size() + 1;
        reviews.add(new CardReview(id, session, card, START.plusDays(session), correct));
    }

    private List<Integer> order(Integer... cards) {
        List<Flashcard> deck = List.of(cards).stream().map(StudyStatsTest::card).toList();
        return StudyStats.orderForStudy(deck, reviews, new Random(1)).stream().map(Flashcard::getCardID).toList();
    }

    @Test
    void newCardsComeFirstThenWeakThenTheRest() {
        review(1, 1, true);
        review(1, 2, false);
        assertEquals(List.of(3, 2, 1), order(1, 2, 3));
    }

    @Test
    void cardStopsBeingWeakAfterThreeRightAnswers() {
        review(1, 1, false);
        for (int session = 2; session <= 4; session++) {
            review(session, 1, true);
        }
        review(4, 2, false);
        assertEquals(List.of(2, 1), order(1, 2));
        review(5, 1, false);
        review(5, 2, true);
        review(6, 2, true);
        review(7, 2, true);
        assertEquals(List.of(1, 2), order(1, 2));
    }

    @Test
    void savedRetriesOfOlderVersionsAreIgnored() {
        review(1, 1, false);
        review(1, 1, true);
        review(1, 1, true);
        review(1, 1, true);
        review(1, 2, true);
        assertEquals(List.of(1, 2), order(2, 1));
        assertEquals(50, StudyStats.bestScorePercent(List.of(card(1), card(2)), reviews));
    }

    @Test
    void bestScoreIsTheBestSessionOutOfTheWholeDeck() {
        review(1, 1, true);
        review(2, 1, true);
        review(2, 2, true);
        review(2, 3, false);
        review(2, 99, true); // a card of another deck
        List<Flashcard> deck = List.of(card(1), card(2), card(3), card(4));
        assertEquals(50, StudyStats.bestScorePercent(deck, reviews));
        assertEquals(0, StudyStats.bestScorePercent(deck, List.of()));
        assertEquals(0, StudyStats.bestScorePercent(List.of(), reviews));
    }

    @Test
    void dayStreakCountsBackFromTodayOrYesterday() {
        for (int day : new int[] {1, 3, 4, 5}) {
            review(day, 1, true);
        }
        LocalDate lastDay = START.plusDays(5).toLocalDate();
        assertEquals(3, StudyStats.dayStreak(reviews, lastDay));
        assertEquals(3, StudyStats.dayStreak(reviews, lastDay.plusDays(1)));
        assertEquals(0, StudyStats.dayStreak(reviews, lastDay.plusDays(2)));
        assertEquals(0, StudyStats.dayStreak(List.of(), lastDay));
    }
}
