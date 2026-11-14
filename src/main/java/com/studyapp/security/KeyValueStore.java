package com.studyapp.security;

/** A small string store. The real one is the Java Preferences node of the app. */
public interface KeyValueStore {

    /** The value for {@code key}, or {@code null} when there is none. */
    String get(String key);

    void put(String key, String value);

    void remove(String key);

    /** Removes every value and the store itself where that applies. */
    void removeAll();
}
