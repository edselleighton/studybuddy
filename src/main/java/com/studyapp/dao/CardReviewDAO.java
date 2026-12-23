package com.studyapp.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import com.studyapp.model.CardReview;

public interface CardReviewDAO {
    public void insert(CardReview cardReview) throws SQLException;
    public void insert(Connection conn, CardReview cardReview) throws SQLException;
    public CardReview findByID(int reviewID) throws SQLException;
    public List<CardReview> getAllReviews() throws SQLException;
    public int getLastID() throws SQLException;
    public void delete(int reviewID) throws SQLException;
    public void delete(Connection conn, int reviewID) throws SQLException;
}
