package com.studyapp.controller;

import java.util.logging.Level;

import java.io.File;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import com.studyapp.db.ConnectionStatus;
import com.studyapp.db.DatabaseConnection;
import com.studyapp.security.LoadResult;
import com.studyapp.model.CardReview;
import com.studyapp.model.Deck;
import com.studyapp.model.Difficulty;
import com.studyapp.model.Flashcard;
import com.studyapp.model.StudySession;
import com.studyapp.service.CardJson;
import com.studyapp.service.CsvImportExportService;
import com.studyapp.service.ImportPreview;
import com.studyapp.service.JsonImportExportService;
import com.studyapp.service.SaveService;
import com.studyapp.util.AppLog;

//HANDLES ALL OPERATIONS THAT CONNECTS BACKEND WITH FRONTEND
//INCLUDES:
//CRUD OPERATIONS
//DATA/FILE HANDLING
//AUTHENTICATION
//DATA VALIDATION

public class MainController {
    private DeckController deckController;
    private FlashcardController flashcardController;
    private StudyController studyController;
    private ReviewController reviewController;
    private AnswerChecker answerChecker;
    private SaveService saveService;

    public MainController(){
        deckController = new DeckController(this);
        flashcardController = new FlashcardController(this);
        studyController = new StudyController(this);
        reviewController = new ReviewController(this);
        answerChecker = new AnswerChecker();
        saveService = new SaveService();
    }

    // --------- AUTHENTICATION --------------
    static final String MSG_BAD_CREDENTIALS =
            "Incorrect MySQL username or password.";
    static final String MSG_UNREACHABLE =
            "Cannot reach the MySQL server on " + DatabaseConnection.serverAddress() + ". "
                    + "Check that MySQL is running, then try again.";
    static final String MSG_SAVED_CREDENTIALS_REJECTED =
            "The saved MySQL username or password is no longer accepted. Please sign in again.";
    static final String MSG_UNREACHABLE_AT_STARTUP =
            MSG_UNREACHABLE + " Your saved sign-in details were kept.";
    static final String MSG_SAVED_LOGIN_UNREADABLE =
            "Your saved sign-in could not be read. Please sign in again.";

    private static final Logger LOG = Logger.getLogger(MainController.class.getName());

    /** Shown to the user; the technical cause goes to the log. */
    public static final String MSG_LOAD_FAILED =
            "Your decks and cards could not be loaded. Check that MySQL is running, then try again. "
                    + "Details are in the log folder " + AppLog.LOG_FOLDER_HINT + ".";

    private String autoLoginMessage;
    private boolean autoLoginLoadFailed;

    public boolean tryAutoLogin() {
        autoLoginMessage = null;
        autoLoginLoadFailed = false;
        LoadResult saved = CredentialHandler.load();
        if (saved.status() == LoadResult.Status.UNREADABLE) {
            autoLoginMessage = MSG_SAVED_LOGIN_UNREADABLE;
            return false;
        }
        if (!saved.hasLogin()) return false;

        ConnectionStatus status = CredentialHandler.validate(saved.login());
        if (status != ConnectionStatus.OK) {
            autoLoginMessage = autoLoginFailureMessage(status);
            return false;
        }
        try {
            DatabaseConnection.initializeDatabase();
            loadData();
            return true;
        } catch (DataLoadException e) {
            autoLoginMessage = e.getMessage();
            autoLoginLoadFailed = true;
            return false;
        } catch (CustomException e) {
            autoLoginMessage = e.getMessage();
            return false;
        }
    }

    /**
     * True when the last {@link #tryAutoLogin()} signed in but could not
     * load the data, so that trying again may work.
     */
    public boolean isAutoLoginLoadFailure() {
        return autoLoginLoadFailed;
    }

    /**
     * Why the last {@link #tryAutoLogin()} failed, or {@code null} when it
     * succeeded or there were no saved credentials to try.
     */
    public String getAutoLoginMessage() {
        return autoLoginMessage;
    }

    public void login(String username, String password) throws CustomException {
        ConnectionStatus status = DatabaseConnection.checkConnection(username, password);
        if (status != ConnectionStatus.OK) {
            throw new CustomException(loginFailureMessage(status));
        }
        DatabaseConnection.setCredentials(username, password);
        DatabaseConnection.initializeDatabase();
        loadData();
        // Saved last, so a login that cannot open the app is never remembered.
        if (!CredentialHandler.save(username, password)) {
            LOG.warning("Signed in, but the sign-in could not be saved; it will be asked for again next time.");
        }
    }

    /**
     * Signs out: removes the saved login and its key, forgets the session
     * login and drops everything held in memory, including unsaved changes.
     * Save first if the changes should be kept.
     */
    public void signOut() {
        CredentialHandler.clear();
        DatabaseConnection.clearCredentials();
        resetSession();
    }

    /** Starts from empty controllers, so nothing leaks into the next sign-in. */
    void resetSession() {
        deckController = new DeckController(this);
        flashcardController = new FlashcardController(this);
        studyController = new StudyController(this);
        reviewController = new ReviewController(this);
        saveService = new SaveService();
        autoLoginMessage = null;
        autoLoginLoadFailed = false;
    }

    /** The MySQL user of the current session, or {@code null} when signed out. */
    public String getSignedInUsername() {
        return DatabaseConnection.currentUser();
    }

    /** True for the MySQL administrator account, which the app warns about but never blocks. */
    public static boolean isRootUser(String username) {
        return username != null && username.trim().equalsIgnoreCase("root");
    }

    static String loginFailureMessage(ConnectionStatus status) {
        return status == ConnectionStatus.BAD_CREDENTIALS ? MSG_BAD_CREDENTIALS : MSG_UNREACHABLE;
    }

    static String autoLoginFailureMessage(ConnectionStatus status) {
        return status == ConnectionStatus.BAD_CREDENTIALS
                ? MSG_SAVED_CREDENTIALS_REJECTED
                : MSG_UNREACHABLE_AT_STARTUP;
    }

    //------------- DMLs --------------------
    //-----DECK--------
    public Deck createDeck(String deckName, String description) throws CustomException{
        return deckController.createDeck(deckName, description);
    }

    public void deleteDeck(int deckID) throws CustomException{
        deckController.deleteDeck(deckID);
    }

    public Deck findDeck(int deckID) throws  CustomException{
        return deckController.findDeck(deckID);
    }

    public List<Deck> allDecks(){
        return deckController.allDecks();
    }

    public void updateDeck(Deck deck) throws CustomException {
        deckController.updateDeck(deck);
    }

    //-----FLASHCARDS------
    public List<Flashcard> allFlashcards(){
        return flashcardController.allFlashcards();
    }

    public Flashcard getFlashcard(int flashcardID){
        return flashcardController.getFlashcard(flashcardID);
    }

    public List<Flashcard> getFlashcardsByDeck(int deckID){
        return flashcardController.getFlashcardsByDeck(deckID);
    }

    public List<Flashcard> getHardFlashcards(){
        return flashcardController.getHardFlashcards();
    }

    public List<Flashcard> getMediumFlashcards(){
        return flashcardController.getMediumFlashcards();
    }

    public List<Flashcard> getEasyFlashcards(){
        return flashcardController.getEasyFlashcards();
    }

    public Flashcard createFlashcard(int deckID, String question, String answer, String difficulty) throws CustomException{
        return flashcardController.createFlashcard(deckID, question, answer, difficulty);
    }

    /**
     * Reads a difficulty typed or chosen by the user.
     *
     * @throws CustomException with a message for the user when the text is empty or not a difficulty
     */
    public static Difficulty parseDifficulty(String text) throws CustomException {
        return FlashcardController.requireDifficulty(text);
    }

    public void updateFlashcard(Flashcard flashcard) throws CustomException {
        flashcardController.updateFlashcard(flashcard);
    }

    public void deleteFlashcard(int flashcardID) throws CustomException {
        flashcardController.deleteFlashcard(flashcardID);
    }

    //---------- STUDY SESSIONS ----------------------//
    public StudySession createStudySession(int deckID, LocalDateTime startedAt) throws CustomException{
        return studyController.createStudySession(deckID, startedAt);
    }

    public void updateEndStudySession(StudySession studySession) throws CustomException{
        studyController.updateEndStudySession(studySession);
    }

    public List<StudySession> getAllSessions(){
        return studyController.getAllSessions();
    }

    public void deleteSession(int sessionID) throws CustomException{
        studyController.deleteSession(sessionID);
    }

    public String checkAnswer(String expected, String actual){
        return answerChecker.check(expected, actual);
    }

    //---------- CARD REVIEWS ----------------------//
    public void createCardReview(int sessionID, int cardID, LocalDateTime reviewedAt, boolean isCorrect) throws CustomException{
        reviewController.createCardReview(sessionID, cardID,reviewedAt, isCorrect);
    }

    public List<CardReview> getAllCardReviews(){
        return reviewController.getAllCardReviews();
    }

    public List<CardReview> getCardReviewsBySession(int sessionID){
        return reviewController.getCardReviewsBySession(sessionID);
    }

    public void deleteCardReview(int reviewID) throws CustomException {
        reviewController.deleteCardReview(reviewID);
    }

    //------------ STATISTICS  -------------------//
    public int getDeckProgress(int deckID){
        // Delegate filtering logic to the ReviewController
        List<CardReview> deckReviews = studyController.getSpecificDeckSession(deckID).stream()
                .flatMap(session -> getCardReviewsBySession(session.getSessionID()).stream())
                .toList();

        Set<Integer> correctCardIds = deckReviews.stream()
                .filter(CardReview::isCorrect)
                .map(CardReview::getFlashcardID)
                .collect(Collectors.toSet());

        long uniqueCorrectlyReviewed = correctCardIds.size();

        int total = getFlashcardsByDeck(deckID).size();

        if (total == 0) {
            return 0;
        }

        return (int) (uniqueCorrectlyReviewed * 100 / total);
    }

    public int getAccuracy(){
        int allCorrectReviews = reviewController.getCorrectReviews().size();
        int allReviews = getAllCardReviews().size();

        if (allReviews == 0) {
            return 0;
        }

        return (allCorrectReviews*100)/allReviews;
    }

    public String getCardsReviewedProgress() {
        // Coverage is just the count of unique cards that have been reviewed
        int uniqueReviewedCount = reviewController.getLatestUniqueReviews(getAllCardReviews()).size();
        return uniqueReviewedCount + "/" + allFlashcards().size();
    }

    /** The deck's cards in study order: never answered, then recently missed, then the rest. */
    public List<Flashcard> getCardsForStudy(int deckID) {
        return StudyStats.orderForStudy(getFlashcardsByDeck(deckID), getAllCardReviews(), new Random());
    }

    /** The best first-try score of one session, as a percentage of the deck's cards. */
    public int getBestScore(int deckID) {
        return StudyStats.bestScorePercent(getFlashcardsByDeck(deckID), getAllCardReviews());
    }

    /** How many days in a row the user has studied, up to today or yesterday. */
    public int getStudyStreakDays() {
        return StudyStats.dayStreak(getAllCardReviews(), LocalDate.now());
    }

    public List<Deck> getRecentDecks() {
        return studyController.getRecentSessions().stream()
                .map(session -> {
                    try {
                        return findDeck(session.getDeckID());
                    } catch (Exception e) {
                        LOG.fine("A recent session points at a deck that no longer exists");
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .distinct() // REMOVES DUPLICATE
                .limit(5)
                .toList();
    }

    public String getTotalStudyTime(){
        Duration studyTime = getAllSessions().stream()
                .filter(i -> i.getStartedAt() != null && i.getEndedAt() != null)
                .map(i -> Duration.between(i.getStartedAt(), i.getEndedAt()))
                .reduce(Duration.ZERO, Duration::plus);

        return studyTime.toHours() + "hr " + studyTime.toMinutesPart() + "m";
    }

    //----------------- DATA -----------------------
    /**
     * Loads everything from the database.
     *
     * @throws DataLoadException when any part could not be read; nothing is shown half-loaded,
     *                           and the caller can offer to try again
     */
    public void loadData() throws DataLoadException{
        try{
            deckController.loadDecks();
            flashcardController.loadFLashcard();
            studyController.loadStudySessions();
            reviewController.loadCardReviews();
        }catch(Exception e){
            LOG.log(Level.SEVERE, "Loading the data failed", e);
            throw new DataLoadException(MSG_LOAD_FAILED, e);
        }
    }

    public void saveChanges() throws CustomException{
        saveService.saveAll(deckController, flashcardController, studyController, reviewController);
        LOG.info("Changes saved to the database");
    }

    public boolean hasUnsavedChanges() {
        return deckController.hasPendingChanges()
                || flashcardController.hasPendingChanges()
                || studyController.hasPendingChanges()
                || reviewController.hasPendingChanges();
    }

    // --------- JSON IMPORT / EXPORT --------------
    public void exportDeckToJson(int deckID, File file) throws CustomException {
        Deck deck = findDeck(deckID);
        List<Flashcard> cards = getFlashcardsByDeck(deckID);
        new JsonImportExportService().exportDeckToFile(deck, cards, file);
    }

    public void exportDeckToCsv(int deckID, File file) throws CustomException {
        Deck deck = findDeck(deckID);
        List<Flashcard> cards = getFlashcardsByDeck(deckID);
        new CsvImportExportService().exportDeckToFile(deck, cards, file);
    }

        // --------- CARD PREVIEW (for ImportDialogPanel) ---------------

    /**
     * Parses a JSON file and returns all card data as a flat preview list.
     * No Deck or Flashcard objects are created; the list is for UI preview only.
     *
     * @param  file  the JSON file to parse
     * @return list of card DTOs (difficulty is {@code null} when not set or unrecognised)
     * @throws CustomException on read or parse errors
     */
    public List<CardJson> previewJsonCards(File file) throws CustomException {
        return new JsonImportExportService().previewCards(file);
    }

    /**
     * Parses a JSON file and returns cards plus optional deck metadata for import preview.
     *
     * @param file JSON file containing either a card array or a deck object with cards
     * @return preview data for the import dialog
     * @throws CustomException on read or parse errors
     */
    public ImportPreview previewJsonImport(File file) throws CustomException {
        return new JsonImportExportService().previewImport(file);
    }

    /**
     * Parses a CSV file and returns all card data as a flat preview list.
     * No Deck or Flashcard objects are created; the list is for UI preview only.
     *
     * @param  file  the CSV file to parse
     * @return list of card DTOs (difficulty is {@code null} when not set or unrecognised)
     * @throws CustomException on read or parse errors
     */
    public List<CardJson> previewCsvCards(File file) throws CustomException {
        return new CsvImportExportService().previewCards(file);
    }

    /**
     * Adds a list of cards to an existing deck.
     * Objects are created in memory only — call {@link #saveChanges()} to persist.
     *
     * @param deckID the ID of the target deck
     * @param cards  cards to import; each must have a non-null difficulty
     * @throws CustomException if the deck does not exist or a card cannot be created
     */
    public void importCardsToExistingDeck(int deckID, List<CardJson> cards) throws CustomException {
        validateNoImportDuplicates(deckID, cards);
        for (CardJson card : cards) {
            createFlashcard(deckID, card.getQuestion(), card.getAnswer(), card.getDifficulty());
        }
    }

    /**
     * Creates a new deck and imports a list of cards into it.
     * Objects are created in memory only — call {@link #saveChanges()} to persist.
     *
     * @param deckName    name for the new deck (must not be blank)
     * @param description optional description for the new deck (may be blank)
     * @param cards       cards to import; each must have a non-null difficulty
     * @throws CustomException if the deck or any card cannot be created
     */
    public void importCardsToNewDeck(String deckName, String description, List<CardJson> cards)
            throws CustomException {
        validateNoImportDuplicates(null, cards);
        Deck newDeck = createDeck(deckName, description);
        for (CardJson card : cards) {
            createFlashcard(newDeck.getDeckID(), card.getQuestion(), card.getAnswer(), card.getDifficulty());
        }
    }

    private void validateNoImportDuplicates(Integer targetDeckID, List<CardJson> cards) throws CustomException {
        Set<String> seen = new HashSet<>();
        for (CardJson card : cards) {
            String key = cardKey(card.getQuestion(), card.getAnswer());
            if (!seen.add(key)) {
                throw new CustomException("Import contains duplicate cards. Remove repeated question/answer pairs before importing.");
            }
        }

        if (targetDeckID == null) {
            return;
        }

        Set<String> existingKeys = getFlashcardsByDeck(targetDeckID).stream()
                .map(card -> cardKey(card.getQuestion(), card.getAnswer()))
                .collect(Collectors.toSet());

        for (CardJson card : cards) {
            if (existingKeys.contains(cardKey(card.getQuestion(), card.getAnswer()))) {
                throw new CustomException("One or more imported cards already exist in the database.");
            }
        }
    }

    private String cardKey(String question, String answer) {
        return normalizeCardText(question) + "\n" + normalizeCardText(answer);
    }

    private String normalizeCardText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase();
    }

}
