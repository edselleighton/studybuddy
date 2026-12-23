package com.studyapp.controller;

import com.studyapp.model.CardReview;
import com.studyapp.model.Flashcard;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Works out card order, best scores and the daily streak from the saved
 * reviews. Older versions also saved retries, so only the first answer to a
 * card in each session is used.
 */
final class StudyStats {

    /** A card is weak while one of this many latest answers was wrong. */
    static final int RECENT_ANSWERS = 3;

    private static final Comparator<CardReview> OLDEST_FIRST =
            Comparator.comparing(CardReview::getReviewedAt).thenComparingInt(CardReview::getReviewID);

    private StudyStats() {
    }

    /** The first answer to each card in each session, oldest first. */
    static List<CardReview> firstTries(Collection<CardReview> reviews) {
        Set<List<Integer>> seen = new HashSet<>();
        return reviews.stream()
                .sorted(OLDEST_FIRST)
                .filter(review -> seen.add(List.of(review.getStudySessionID(), review.getFlashcardID())))
                .toList();
    }

    /** Cards in study order: never answered, then weak, then the rest, each group shuffled. */
    static List<Flashcard> orderForStudy(List<Flashcard> cards, Collection<CardReview> reviews, Random random) {
        Map<Integer, List<CardReview>> byCard = firstTries(reviews).stream()
                .collect(Collectors.groupingBy(CardReview::getFlashcardID));

        List<Flashcard> unanswered = new ArrayList<>();
        List<Flashcard> weak = new ArrayList<>();
        List<Flashcard> rest = new ArrayList<>();
        for (Flashcard card : cards) {
            List<CardReview> answers = byCard.getOrDefault(card.getCardID(), List.of());
            if (answers.isEmpty()) {
                unanswered.add(card);
            } else if (isWeak(answers)) {
                weak.add(card);
            } else {
                rest.add(card);
            }
        }

        List<Flashcard> ordered = new ArrayList<>();
        for (List<Flashcard> group : List.of(unanswered, weak, rest)) {
            Collections.shuffle(group, random);
            ordered.addAll(group);
        }
        return ordered;
    }

    private static boolean isWeak(List<CardReview> answersOldestFirst) {
        int from = Math.max(0, answersOldestFirst.size() - RECENT_ANSWERS);
        return answersOldestFirst.subList(from, answersOldestFirst.size()).stream()
                .anyMatch(review -> !review.isCorrect());
    }

    /**
     * The best share of the deck answered right on the first try in one
     * session, in percent. Cards that were not reached count as not right, so
     * leaving early cannot give a high score.
     */
    static int bestScorePercent(List<Flashcard> deckCards, Collection<CardReview> reviews) {
        if (deckCards.isEmpty()) {
            return 0;
        }
        Set<Integer> cardIds = deckCards.stream().map(Flashcard::getCardID).collect(Collectors.toSet());
        Map<Integer, Integer> correctBySession = new HashMap<>();
        for (CardReview review : firstTries(reviews)) {
            if (review.isCorrect() && cardIds.contains(review.getFlashcardID())) {
                correctBySession.merge(review.getStudySessionID(), 1, Integer::sum);
            }
        }
        int best = correctBySession.values().stream().max(Integer::compare).orElse(0);
        return best * 100 / deckCards.size();
    }

    /**
     * Days in a row with at least one answered card. A streak that reached
     * yesterday still counts, because today is not over yet.
     */
    static int dayStreak(Collection<CardReview> reviews, LocalDate today) {
        Set<LocalDate> days = reviews.stream()
                .map(review -> review.getReviewedAt().toLocalDate())
                .collect(Collectors.toSet());
        LocalDate day = days.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (days.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }
        return streak;
    }
}
