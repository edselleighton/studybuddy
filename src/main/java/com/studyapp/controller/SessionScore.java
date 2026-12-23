package com.studyapp.controller;

import java.util.ArrayList;
import java.util.List;

/**
 * The score of one study session. Only the first try on each card counts:
 * the right answer is shown after it, so later tries are practice.
 */
public final class SessionScore {
    private final boolean[] answered;
    private int answeredCount;
    private int correctCount;
    private int streak;
    private int bestStreak;
    private final List<Integer> missed = new ArrayList<>();

    public SessionScore(int totalCards) {
        answered = new boolean[totalCards];
    }

    /**
     * Records an answer to the card at {@code index}. An index past the scored
     * cards is a missed card coming back for practice.
     *
     * @return {@code true} when this was the first try, so it counts and should be saved
     */
    public boolean record(int index, boolean correct) {
        if (index >= answered.length || answered[index]) {
            return false;
        }
        answered[index] = true;
        answeredCount++;
        if (correct) {
            correctCount++;
            streak++;
            bestStreak = Math.max(bestStreak, streak);
        } else {
            streak = 0;
            missed.add(index);
        }
        return true;
    }

    /** How many cards were right on the first try. */
    public int correctCount() {
        return correctCount;
    }

    /** Cards right on the first try in a row, up to now. */
    public int streak() {
        return streak;
    }

    /** The longest {@link #streak()} of this session. */
    public int bestStreak() {
        return bestStreak;
    }

    /** The indexes of the cards that were not right on the first try, in the order they were answered. */
    public List<Integer> missedIndexes() {
        return List.copyOf(missed);
    }

    public boolean allAnswered() {
        return answeredCount == answered.length;
    }

    /** How many cards have been answered. */
    public int answeredCount() {
        return answeredCount;
    }

    public int totalCards() {
        return answered.length;
    }

    /** Cards right on the first try as a percentage of all cards in the session. */
    public int percentCorrect() {
        return answered.length == 0 ? 0 : correctCount * 100 / answered.length;
    }
}
