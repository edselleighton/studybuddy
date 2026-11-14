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

import com.studyapp.dao.CardReviewDAO;
import com.studyapp.db.DatabaseConnection;
import com.studyapp.model.CardReview;
import com.studyapp.model.ObjectFactory;
public class CardReviewDAOImpl implements CardReviewDAO{
    private static final Logger LOG = AppLog.get(CardReviewDAOImpl.class);
    @Override
    public void insert(CardReview cardReview) throws SQLException{
        try(Connection conn = DatabaseConnection.getConnection()) {
            insert(conn, cardReview);
        }
    }

    @Override
    public void insert(Connection conn, CardReview cardReview) throws SQLException{
        String sql = "INSERT INTO card_review (review_id, session_id, card_id, reviewed_at, is_correct) VALUES (?, ?, ?, ?, ?)";
        try(PreparedStatement ps = conn.prepareStatement(sql)){
            ps.setInt(1, cardReview.getReviewID());
            ps.setInt(2, cardReview.getStudySessionID());
            ps.setInt(3, cardReview.getFlashcardID());
            ps.setObject(4, cardReview.getReviewedAt());
            ps.setBoolean(5, cardReview.isCorrect());
            ps.executeUpdate();
        }
    }

    @Override
    public CardReview findByID(int reviewedID){
        String sql = "SELECT * FROM card_review WHERE review_id = ?";
        try(Connection conn = DatabaseConnection.getConnection();
                PreparedStatement ps = conn.prepareStatement(sql)){
            try(ResultSet rs = ps.executeQuery()){
                if(rs.next()) return new ObjectFactory().createNewReview(rs);
            }
        }catch(SQLException e){
            LOG.log(Level.SEVERE, "A card review query failed", e);
        }
        return null;
    }

    @Override
    public List<CardReview> getAllReviews(){
        List<CardReview> allReviews = new ArrayList<>();
        String sql = "SELECT * FROM card_review";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
            ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                allReviews.add(new ObjectFactory().createNewReview(rs));
            }
        }catch (SQLException e){
            LOG.log(Level.SEVERE, "A card review query failed", e);
        }
        return allReviews;
    }

    @Override
    public void delete(int reviewID) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            delete(conn, reviewID);
        }
    }

    @Override
    public void delete(Connection conn, int reviewID) throws SQLException {
        String sql = "DELETE FROM card_review WHERE review_id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reviewID);
            ps.executeUpdate();
        }
    }


    @Override
    public int getLastID(){
        String sql = "SELECT MAX(review_id) as max_id FROM card_review";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt("max_id");
        }
        catch (SQLException e) {
            LOG.log(Level.SEVERE, "A card review query failed", e);
        }
        return 999;
    }
}
