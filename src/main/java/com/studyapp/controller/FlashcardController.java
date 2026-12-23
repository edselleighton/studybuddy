package com.studyapp.controller;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.studyapp.dao.impl.FlashcardDAOImpl;
import com.studyapp.model.Deck;
import com.studyapp.model.Difficulty;
import com.studyapp.model.Flashcard;

public class FlashcardController {
    private MainController mc;
    private FlashcardDAOImpl flashcardDAOImpl = new FlashcardDAOImpl();
    private List<Flashcard> flashcards = new ArrayList<>();

    private List<Flashcard> addedFlashcards = new ArrayList<>();
    private Map<Integer, Flashcard> modifiedFlashcards = new HashMap<>();
    private List<Integer> deletedFlashcards  = new ArrayList<>();

    private int lastCardID = 999;

    static final String MSG_DIFFICULTY_EMPTY = "Difficulty field cannot be empty.";
    static final String MSG_DIFFICULTY_INVALID = "Difficulty must be either Easy, Medium, or Hard.";

    public FlashcardController(MainController mc){
        this.mc = mc;
    }

    public List<Flashcard> allFlashcards(){
        return new ArrayList<>(flashcards);
    }

    public Flashcard getFlashcard(int flashcardID){
        return flashcards.stream()
                .filter(i -> i.getCardID() == flashcardID)
                .findFirst().orElse(null);
    }

    public List<Flashcard> getHardFlashcards(){
        return getFlashcardsByDifficulty(Difficulty.HARD);
    }

    public List<Flashcard> getMediumFlashcards(){
        return getFlashcardsByDifficulty(Difficulty.MEDIUM);
    }

    public List<Flashcard> getEasyFlashcards(){
        return getFlashcardsByDifficulty(Difficulty.EASY);
    }

    private List<Flashcard> getFlashcardsByDifficulty(Difficulty difficulty){
        return flashcards.stream()
                .filter(i -> i.getDifficulty() == difficulty)
                .toList();
    }

    public List<Flashcard> getFlashcardsByDeck(int deckID){
        return flashcards.stream()
                .filter(card -> card.getDeckID() == deckID)
                .toList();
    }

    public Flashcard createFlashcard(int deckID, String question, String answer, String difficulty) throws CustomException{
        //CHECK IF DECK EXISTS
        Deck deck = mc.allDecks().stream()
                .filter(i -> i.getDeckID() == deckID)
                .findFirst().orElse(null);
        if (deck == null) {
            throw new CustomException("Deck does not exist.");
        }

        Flashcard flashcard = new Flashcard(lastCardID, deck.getDeckID(), question, answer,
                Difficulty.parse(difficulty), LocalDateTime.now());
        validateText(flashcard);
        requireDifficulty(difficulty);
        flashcards.add(flashcard);
        addedFlashcards.add(flashcard);
        lastCardID++;
        return flashcard;
    }

    public void updateFlashcard(Flashcard flashcard) throws CustomException {
        Flashcard existing = flashcards.stream()
                .filter(i -> i.getCardID() == flashcard.getCardID())
                .findFirst().orElse(null);
        if (existing == null) {
            throw new CustomException("Flashcard not found.");
        }

        validateConstraints(flashcard);

        flashcards.remove(existing);
        flashcards.add(flashcard);

        if (addedFlashcards.contains(existing)) {
            addedFlashcards.remove(existing);
            addedFlashcards.add(flashcard);
        } else {
            modifiedFlashcards.put(flashcard.getCardID(), flashcard);
        }
    }

    public void deleteFlashcard(int flashcardID) throws CustomException {
        Flashcard existing = flashcards.stream()
                .filter(i -> i.getCardID() == flashcardID)
                .findFirst().orElse(null);
        if (existing == null) {
            throw new CustomException("No record matched. No row was deleted.");
        }
        flashcards.remove(existing);

        if (addedFlashcards.contains(existing)) {
            addedFlashcards.remove(existing);
        } else {
            modifiedFlashcards.remove(flashcardID);
            deletedFlashcards.add(flashcardID);
        }
    }

    void loadFLashcard() throws CustomException{
        try{
            List<Flashcard> loaded = flashcardDAOImpl.getAllFlashcards();
            int nextID = flashcardDAOImpl.getLastID() + 1;
            flashcards = loaded;
            lastCardID = nextID;
        }catch(SQLException e){
            throw new CustomException("Failed to load cards.", e);
        }
    }

    void saveFlashcardToDB() throws CustomException{
        try{
            persistPendingChanges(null);
            markPendingChangesSaved();
        }catch(Exception e){
            throw new CustomException("Failed to Save Flashcards");
        }
    }

    void saveAddedFlashcards(List<Flashcard> flashcardsToSave) throws CustomException {
        try {
            for (Flashcard flashcard : flashcardsToSave) {
                if (addedFlashcards.contains(flashcard)) {
                    flashcardDAOImpl.insert(flashcard);
                }
            }
            addedFlashcards.removeAll(flashcardsToSave);
        } catch (Exception e) {
            throw new CustomException("Failed to Save Flashcards");
        }
    }

    public boolean hasPendingChanges() {
        return !addedFlashcards.isEmpty() || !modifiedFlashcards.isEmpty() || !deletedFlashcards.isEmpty();
    }

    public void persistPendingChanges(Connection conn) throws Exception {
        if (conn == null) {
            for (Flashcard flashcard : addedFlashcards) {
                flashcardDAOImpl.insert(flashcard);
            }
            for (Flashcard flashcard : modifiedFlashcards.values()) {
                flashcardDAOImpl.update(flashcard);
            }
            for (int flashcardID : deletedFlashcards) {
                flashcardDAOImpl.delete(flashcardID);
            }
            return;
        }

        for (Flashcard flashcard : addedFlashcards) {
            flashcardDAOImpl.insert(conn, flashcard);
        }
        for (Flashcard flashcard : modifiedFlashcards.values()) {
            flashcardDAOImpl.update(conn, flashcard);
        }
        for (int flashcardID : deletedFlashcards) {
            flashcardDAOImpl.delete(conn, flashcardID);
        }
    }

    public void markPendingChangesSaved() {
        addedFlashcards.clear();
        modifiedFlashcards.clear();
        deletedFlashcards.clear();
    }

    /**
     * Reads a difficulty from text typed or chosen by the user.
     *
     * @throws CustomException when the text is empty or not Easy, Medium or Hard
     */
    public static Difficulty requireDifficulty(String text) throws CustomException {
        if (text == null || text.trim().isEmpty()) {
            throw new CustomException(MSG_DIFFICULTY_EMPTY);
        }
        Difficulty difficulty = Difficulty.parse(text);
        if (difficulty == null) {
            throw new CustomException(MSG_DIFFICULTY_INVALID);
        }
        return difficulty;
    }

    void validateConstraints(Flashcard flashcard) throws CustomException{
        validateText(flashcard);

        //CHECK IF DIFFICULTY IS SET
        if (flashcard.getDifficulty() == null) {
            throw new CustomException(MSG_DIFFICULTY_EMPTY);
        }
    }

    /** Everything except the difficulty: ID, question, answer and duplicates. */
    private void validateText(Flashcard flashcard) throws CustomException{
        //VALIDATE ID UNIQUENESS
        if(flashcards.stream().anyMatch(i -> (i.getCardID() == flashcard.getCardID() && i != flashcard))) {
            throw new CustomException("Flashcard ID already exists.");
        }

        //CHECK IF QUESTIONS IS EMPTY
        if(flashcard.getQuestion() == null || flashcard.getQuestion().trim().isEmpty()) {
            throw new CustomException("Question field cannot be empty.");
        }

        //CHECK IF ANSWER IS EMPTY
        if(flashcard.getAnswer() == null || flashcard.getAnswer().trim().isEmpty()) {
            throw new CustomException("Answer field cannot be empty.");
        }

        // Prevent duplicate cards in the same deck. Difficulty is intentionally ignored:
        // the same question/answer pair should not be imported or created repeatedly.
        if (flashcards.stream().anyMatch(i -> i != flashcard
                && i.getCardID() != flashcard.getCardID()
                && i.getDeckID() == flashcard.getDeckID()
                && normalizedText(i.getQuestion()).equals(normalizedText(flashcard.getQuestion()))
                && normalizedText(i.getAnswer()).equals(normalizedText(flashcard.getAnswer())))) {
            throw new CustomException("A matching card already exists in this deck.");
        }
    }

    private String normalizedText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
