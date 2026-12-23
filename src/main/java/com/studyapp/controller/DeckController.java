package com.studyapp.controller;

import com.studyapp.dao.DeckDAO;
import com.studyapp.dao.impl.DeckDAOImpl;
import com.studyapp.model.Deck;
import com.studyapp.model.Flashcard;
import com.studyapp.model.StudySession;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DeckController {
    MainController mc;

    private DeckDAO deckDaoImpl = new DeckDAOImpl();
    private List<Deck> decks = new ArrayList<>();

    private List<Deck> addedDecks    = new ArrayList<>();
    private Map<Integer, Deck> modifiedDecks = new HashMap<>();
    private List<Integer> deletedDecks  = new ArrayList<>();

    private int lastDeckID = 999;

    static final String MSG_NAME_EXISTS = "Deck name already exists.";
    /** Shown when the database refuses a deck name that the check in memory let through. */
    public static final String MSG_NAME_EXISTS_IN_DATABASE =
            "A deck with the same name already exists. Deck names ignore upper and lower case "
                    + "and accents. Rename the new or renamed deck, then save again.";

    /** MySQL error number for a duplicate value in a unique key. */
    private static final int MYSQL_DUPLICATE_ENTRY = 1062;
    private static final String DECK_NAME_KEY = "uq_deck_name";

    public DeckController(MainController mc){
        this.mc = mc;
    }

    /** For tests: uses the given DAO instead of the database. */
    DeckController(MainController mc, DeckDAO deckDao){
        this.mc = mc;
        this.deckDaoImpl = deckDao;
    }

    /**
     * True when a save failed because MySQL found the deck name already in
     * use (error 1062 on the unique key of the deck name).
     */
    public static boolean isDuplicateDeckName(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql
                    && sql.getErrorCode() == MYSQL_DUPLICATE_ENTRY
                    && sql.getMessage() != null
                    && sql.getMessage().contains(DECK_NAME_KEY)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    /** Deck names are compared the way the user reads them: without outer spaces or case. */
    static String normalizedName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public Deck createDeck(String deckName, String description) throws CustomException{
        Deck deck = new Deck(lastDeckID, deckName, description, LocalDateTime.now());

        validateConstraints(deck);
        decks.add(deck);
        addedDecks.add(deck);
        lastDeckID++;
        return deck;
    }

    public void deleteDeck(int deckID) throws CustomException{
        Deck existing = decks.stream()
                .filter(i -> i.getDeckID() == deckID)
                .findFirst().orElse(null);
        if (existing == null) {
            throw new CustomException("No record matched. No row was deleted.");
        }
        decks.remove(existing);

        if (addedDecks.contains(existing)) {
            addedDecks.remove(existing);
        } else {
            modifiedDecks.remove(deckID);
            deletedDecks.add(deckID);
        }

        //DELETE ALL CARDS IN THIS DECK
        for(Flashcard flashcard: mc.getFlashcardsByDeck(deckID)){
            mc.deleteFlashcard(flashcard.getCardID());
        }
        //DELETE ALL SESSIONS ASSOCIATED IN THIS DECK
        for(StudySession session: mc.getAllSessions()){
            if(session.getDeckID() == deckID){
                mc.deleteSession(session.getSessionID());
            }
        }
    }

    public Deck findDeck(int deckID) throws CustomException{
        Deck deck = decks.stream()
                .filter(i -> i.getDeckID() == deckID)
                .findFirst().orElse(null);
        if (deck == null) {
            throw new CustomException("Deck not found.");
        }
        return deck;
    }

    public List<Deck> allDecks(){
        return new ArrayList<>(decks);
    }

    public void updateDeck(Deck deck) throws CustomException {
        Deck existing = decks.stream()
                .filter(i -> i.getDeckID() == deck.getDeckID())
                .findFirst().orElse(null);
        if (existing == null) {
            throw new CustomException("Deck not found.");
        }

        validateConstraints(deck);

        decks.remove(existing);
        decks.add(deck);

        if (addedDecks.contains(existing)) {
            addedDecks.remove(existing);
            addedDecks.add(deck);
        } else {
            modifiedDecks.put(deck.getDeckID(), deck);
        }
    }

    public void loadDecks() throws CustomException{
        try{
            List<Deck> loaded = deckDaoImpl.getAllDecks();
            int nextID = deckDaoImpl.getLastID() + 1;
            decks = loaded;
            lastDeckID = nextID;
        }catch(SQLException e){
            throw new CustomException("Failed to Load Decks", e);
        }
    }

    public void saveDeckToDB() throws CustomException{
        try{
            persistPendingChanges(null);
            markPendingChangesSaved();
        }catch(Exception e){
            throw new CustomException("Failed to Save Decks");
        }
    }

    public void saveAddedDecks(List<Deck> decksToSave) throws CustomException {
        try {
            for (Deck deck : decksToSave) {
                if (addedDecks.contains(deck)) {
                    deckDaoImpl.insert(deck);
                }
            }
            addedDecks.removeAll(decksToSave);
        } catch (Exception e) {
            throw new CustomException("Failed to Save Decks");
        }
    }

    public boolean hasPendingChanges() {
        return !addedDecks.isEmpty() || !modifiedDecks.isEmpty() || !deletedDecks.isEmpty();
    }

    public void persistPendingChanges(Connection conn) throws SQLException {
        if (conn == null) {
            for (int deckID : deletedDecks) {
                deckDaoImpl.delete(deckID);
            }
            for (Deck deck : addedDecks) {
                deckDaoImpl.insert(deck);
            }
            for (Deck deck : modifiedDecks.values()) {
                deckDaoImpl.update(deck);
            }
            return;
        }

        for (int deckID : deletedDecks) {
            deckDaoImpl.delete(conn, deckID);
        }
        for (Deck deck : addedDecks) {
            deckDaoImpl.insert(conn, deck);
        }
        for (Deck deck : modifiedDecks.values()) {
            deckDaoImpl.update(conn, deck);
        }
    }

    public void markPendingChangesSaved() {
        addedDecks.clear();
        modifiedDecks.clear();
        deletedDecks.clear();
    }

    void validateConstraints(Deck deck) throws CustomException{
        //VALIDATE ID UNIQUENESS
        if(decks.stream().anyMatch(i -> (i.getDeckID() == deck.getDeckID()) && i != deck)){
            throw new CustomException("Deck ID already exists.");
        }
        //VALIDATE NAME NOT NULL
        if(deck.getName() == null || deck.getName().trim().isEmpty()){
            throw new CustomException("Name cannot be empty.");
        }
        //VALIDATE NAME < 100
        if(deck.getName().length() > 100){
            throw new CustomException("Name cannot exceed 100 characters.");
        }
        //VALIDATE NAME UNIQUENESS: MySQL ignores case and trailing spaces in the unique key
        String name = normalizedName(deck.getName());
        if(decks.stream().anyMatch(i -> i != deck
                && i.getDeckID() != deck.getDeckID()
                && i.getName() != null
                && normalizedName(i.getName()).equals(name))){
            throw new CustomException(MSG_NAME_EXISTS);
        }
        //VALIDATE DATE IF NOT NULL
        if(deck.getCreatedAt() == null){
            throw new CustomException("Date cannot be null.");
        }
    }
}
