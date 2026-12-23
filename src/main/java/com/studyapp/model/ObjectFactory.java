package com.studyapp.model;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;

/**
 * Builds model objects from the current row of a result set. A row that
 * cannot be read throws, so that a half-read row never reaches the app.
 */
public class ObjectFactory {

    //HELPER METHOD FOR CREATING A NEW DECK OBJECT
    public Deck createNewDeck(ResultSet rs) throws SQLException {
        Deck deck = new Deck();
        deck.setDeckID(rs.getInt("deck_id"));
        deck.setName(rs.getString("name"));
        deck.setDescription(rs.getString("description"));
        deck.setCreatedAt(readDateTime(rs, "created_at"));
        return deck;
    }

    //HELPER METHOD FOR CREATING A NEW FLASHCARD OBJECT
    public Flashcard createNewCard(ResultSet rs) throws SQLException {
        Flashcard card = new Flashcard();
        card.setCardID(rs.getInt("card_id"));
        card.setQuestion(rs.getString("question"));
        card.setAnswer(rs.getString("answer"));
        card.setDifficulty(Difficulty.parse(rs.getString("difficulty")));
        card.setDeckID(rs.getInt("deck_id"));
        card.setCreatedAt(readDateTime(rs, "created_at"));
        return card;
    }

    //HELPER METHOD FOR CREATING A NEW STUDYSESSION OBJECT
    public StudySession createStudySession(ResultSet rs) throws SQLException {
        StudySession studySession = new StudySession();
        studySession.setSessionID(rs.getInt("session_id"));
        studySession.setDeckID(rs.getInt("deck_id"));
        studySession.setStartedAt(readDateTime(rs, "started_at"));
        studySession.setEndedAt(readDateTime(rs, "ended_at"));
        return studySession;
    }

    //HELPER METHOD FOR CREATING A NEW CARD REVIEW OBJECT
    public CardReview createNewReview(ResultSet rs) throws SQLException {
        CardReview cardReview = new CardReview();
        cardReview.setReviewID(rs.getInt("review_id"));
        cardReview.setStudySessionID(rs.getInt("session_id"));
        cardReview.setFlashcardID(rs.getInt("card_id"));
        cardReview.setReviewedAt(readDateTime(rs, "reviewed_at"));
        cardReview.setCorrect(rs.getBoolean("is_correct"));
        return cardReview;
    }

    /** Reads a DATETIME column; {@code null} when the column is NULL. */
    private static LocalDateTime readDateTime(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return null;
    }
}
