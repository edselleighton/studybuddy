package com.studyapp.security;

/**
 * Outcome of reading the saved login.
 *
 * @param status what was found
 * @param login  the login for {@link Status#OK} and {@link Status#MIGRATED}, otherwise {@code null}
 */
public record LoadResult(Status status, SavedLogin login) {

    public enum Status {
        /** Nothing is saved. */
        NONE,
        /** An encrypted login was read. */
        OK,
        /** A plain-text login from version 1 was found and converted. */
        MIGRATED,
        /** Something was saved but could not be decrypted; it has been removed. */
        UNREADABLE
    }

    static LoadResult none() {
        return new LoadResult(Status.NONE, null);
    }

    static LoadResult unreadable() {
        return new LoadResult(Status.UNREADABLE, null);
    }

    public boolean hasLogin() {
        return login != null;
    }
}
