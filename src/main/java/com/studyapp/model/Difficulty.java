package com.studyapp.model;

/**
 * How hard a card is. The label is the text shown to the user and the value
 * stored in the database and in exported files.
 */
public enum Difficulty {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    private final String label;

    Difficulty(String label) {
        this.label = label;
    }

    /** The display text: {@code Easy}, {@code Medium} or {@code Hard}. */
    public String label() {
        return label;
    }

    /**
     * Reads a difficulty from text, ignoring case and surrounding spaces.
     *
     * @return the difficulty, or {@code null} when the text is null, blank or not a difficulty
     */
    public static Difficulty parse(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        for (Difficulty difficulty : values()) {
            if (difficulty.label.equalsIgnoreCase(text)) {
                return difficulty;
            }
        }
        return null;
    }

    /** The label of a difficulty, or {@code null} when there is none. */
    public static String labelOf(Difficulty difficulty) {
        return difficulty == null ? null : difficulty.label;
    }

    /**
     * Text as it is written in files and the database: the label when the
     * text is a difficulty, otherwise {@code null}.
     */
    public static String normalize(String raw) {
        return labelOf(parse(raw));
    }

    @Override
    public String toString() {
        return label;
    }
}
