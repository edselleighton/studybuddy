package com.studyapp.security;

import java.util.Objects;

/** A MySQL username and password as kept in memory after loading. */
public record SavedLogin(String username, String password) {

    public SavedLogin {
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    /** Never includes the password, so a login cannot leak through logging. */
    @Override
    public String toString() {
        return "SavedLogin[username=" + username + ", password=<hidden>]";
    }
}
