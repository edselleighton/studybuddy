package com.studyapp.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import com.studyapp.model.StudySession;

public interface StudySessionDAO {
    public void insert(StudySession studySession) throws SQLException;
    public void insert(Connection conn, StudySession studySession) throws SQLException;
    public void updateEnd(int sessionID, LocalDateTime endedAt) throws SQLException;
    public void updateEnd(Connection conn, int sessionID, LocalDateTime endedAt) throws SQLException;
    public StudySession findByID(int sessionID) throws SQLException;
    public List<StudySession> getAllSessions() throws SQLException;
    public int getLastID() throws SQLException;
    public void delete(int sessionID) throws SQLException;
    public void delete(Connection conn, int sessionID) throws SQLException;
}
