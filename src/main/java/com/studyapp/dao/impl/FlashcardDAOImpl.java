package com.studyapp.dao.impl;

import java.util.logging.Level;
import java.util.logging.Logger;
import com.studyapp.util.AppLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.studyapp.dao.FlashcardDAO;
import com.studyapp.db.DatabaseConnection;
import com.studyapp.model.Flashcard;
import com.studyapp.model.ObjectFactory;

public class FlashcardDAOImpl implements FlashcardDAO{
    private static final Logger LOG = AppLog.get(FlashcardDAOImpl.class);
    @Override
    public void insert(Flashcard flashcard) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            insert(conn, flashcard);
        }
    }

    @Override
    public void insert(Connection conn, Flashcard flashcard) throws SQLException {
        String sql = "INSERT INTO card (card_id, deck_id, question, answer, difficulty, created_at) VALUES (?, ?, ?, ?,  ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, flashcard.getCardID());
            ps.setInt(2, flashcard.getDeckID());
            ps.setString(3, flashcard.getQuestion());
            ps.setObject(4, flashcard.getAnswer());
            ps.setObject(5, flashcard.getDifficulty());
            ps.setObject(6, flashcard.getCreatedAt());
            ps.executeUpdate();
        }
    }

    @Override
    public void update(Flashcard flashcard) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            update(conn, flashcard);
        }
    }

    @Override
    public void update(Connection conn, Flashcard flashcard) throws SQLException {
        String sql = "UPDATE card SET question = ?, answer = ?, difficulty = ? WHERE card_id = ?";
        try(PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, flashcard.getQuestion());
            ps.setString(2, flashcard.getAnswer());
            ps.setString(3, flashcard.getDifficulty());
            ps.setInt(4, flashcard.getCardID());
            ps.executeUpdate();
        }
    }

    @Override
    public void delete(int cardID) throws SQLException{
        try (Connection conn = DatabaseConnection.getConnection()) {
            delete(conn, cardID);
        }
    }

    @Override
    public void delete(Connection conn, int cardID) throws SQLException {
        String sql = "DELETE FROM card WHERE card_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cardID);
            ps.executeUpdate();
        }
    }

    @Override
    public Flashcard findByID(int cardID) {
        String sql = "SELECT * FROM card WHERE card_id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cardID);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return new ObjectFactory().createNewCard(rs);
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "A flashcard query failed", e);
        }
        return null;
    }

    @Override
    public List<Flashcard> getAllFlashcards() {
        List<Flashcard> allCards = new ArrayList<>();
        String sql = "SELECT * FROM card";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                allCards.add(new ObjectFactory().createNewCard(rs));
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "A flashcard query failed", e);
        }
        return allCards;
    }

    @Override
    public int getLastID(){
        String sql = "SELECT MAX(card_id) as max_id FROM card";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt("max_id");
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "A flashcard query failed", e);
        }
        return 999;
    }
}
