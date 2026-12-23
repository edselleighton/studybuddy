package com.studyapp.controller;

/**
 * The data could not be read from the database. Signing in worked, so the
 * UI can offer to try again instead of asking for the login once more.
 */
public class DataLoadException extends CustomException {
    public DataLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
