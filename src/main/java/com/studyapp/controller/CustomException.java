package com.studyapp.controller;

/** An error whose message is written for the user and shown in the UI. */
public class CustomException extends Exception{
    public CustomException(String message){
        super(message);
    }

    /** Keeps the technical cause for the log; only {@code message} is shown to the user. */
    public CustomException(String message, Throwable cause){
        super(message, cause);
    }
}
