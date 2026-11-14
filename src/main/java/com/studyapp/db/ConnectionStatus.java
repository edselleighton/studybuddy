package com.studyapp.db;

/** Outcome of trying to sign in to the MySQL server. */
public enum ConnectionStatus {
    /** The server accepted the username and password. */
    OK,
    /** The server answered and rejected the username or password. */
    BAD_CREDENTIALS,
    /** The server could not be reached, or failed for a reason other than the credentials. */
    UNREACHABLE
}
