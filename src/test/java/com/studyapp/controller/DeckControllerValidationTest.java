package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.studyapp.dao.impl.DeckDAOImpl;
import com.studyapp.model.Deck;

/**
 * Deck-name validation, exercised through the in-memory paths of
 * {@link DeckController} (no database access, no MainController needed).
 */
class DeckControllerValidationTest {

    private final DeckController controller = new DeckController(null);

    private String messageOf(String name) {
        return assertThrows(CustomException.class, () -> controller.createDeck(name, "d")).getMessage();
    }

    @Test
    void validDeckIsCreated() throws Exception {
        Deck d = controller.createDeck("Biology", "desc");
        assertEquals("Biology", d.getName());
        assertEquals(1, controller.allDecks().size());
    }

    @Test
    void nullNameIsRejected() {
        assertEquals("Name cannot be empty.", messageOf(null));
    }

    @Test
    void emptyAndBlankNamesAreRejected() {
        assertEquals("Name cannot be empty.", messageOf(""));
        assertEquals("Name cannot be empty.", messageOf("   "));
    }

    @Test
    void nameOfExactly100CharactersIsAccepted() throws Exception {
        controller.createDeck("x".repeat(100), "d");
        assertEquals(1, controller.allDecks().size());
    }

    @Test
    void nameOver100CharactersIsRejected() {
        assertEquals("Name cannot exceed 100 characters.", messageOf("x".repeat(101)));
    }

    @Test
    void exactDuplicateNameIsRejected() throws Exception {
        controller.createDeck("Biology", "d");
        assertEquals("Deck name already exists.", messageOf("Biology"));
    }

    @Test
    void renamingADeckToItsOwnNameIsAllowed() throws Exception {
        Deck d = controller.createDeck("Biology", "d");
        d.setDescription("changed");
        controller.updateDeck(d);
        assertEquals("changed", controller.findDeck(d.getDeckID()).getDescription());
    }

    @Test
    void updateToAnotherDecksNameIsRejected() throws Exception {
        controller.createDeck("Biology", "d");
        Deck other = controller.createDeck("Chemistry", "d");
        Deck renamed = new Deck(other.getDeckID(), "Biology", "d", LocalDateTime.now());
        assertThrows(CustomException.class, () -> controller.updateDeck(renamed));
    }

    @Test
    void updatingUnknownDeckIsRejected() {
        Deck ghost = new Deck(12345, "Ghost", "d", LocalDateTime.now());
        assertEquals("Deck not found.",
                assertThrows(CustomException.class, () -> controller.updateDeck(ghost)).getMessage());
    }

    @Test
    void caseDifferentNameIsRejected() throws Exception {
        // Audit #3: MySQL's unique key ignores case, so this used to stall saves.
        controller.createDeck("Biology", "d");
        assertEquals("Deck name already exists.", messageOf("biology"));
        assertEquals("Deck name already exists.", messageOf("BIOLOGY"));
        assertEquals(1, controller.allDecks().size());
    }

    @Test
    void paddedNameIsRejected() throws Exception {
        // Audit #3: MySQL's unique key ignores trailing spaces.
        controller.createDeck("Biology", "d");
        assertEquals("Deck name already exists.", messageOf("Biology "));
        assertEquals("Deck name already exists.", messageOf("  biology  "));
        assertEquals(1, controller.allDecks().size());
    }

    @Test
    void emptyNameIsReportedBeforeADuplicate() throws Exception {
        controller.createDeck("Biology", "d");
        assertEquals("Name cannot be empty.", messageOf(null));
        assertEquals("Name cannot be empty.", messageOf("  "));
    }

    @Test
    void renamingADeckToADifferentCaseOfItsOwnNameIsAllowed() throws Exception {
        Deck d = controller.createDeck("Biology", "d");
        d.setName("BIOLOGY");
        controller.updateDeck(d);
        assertEquals("BIOLOGY", controller.findDeck(d.getDeckID()).getName());
    }

    @Test
    void updateToAnotherDecksNameInAnotherCaseIsRejected() throws Exception {
        controller.createDeck("Biology", "d");
        Deck other = controller.createDeck("Chemistry", "d");
        other.setName(" biology");
        assertEquals("Deck name already exists.",
                assertThrows(CustomException.class, () -> controller.updateDeck(other)).getMessage());
    }

    @Test
    void duplicateDeckNameErrorFromMySqlIsRecognised() {
        SQLException duplicateName = new SQLException(
                "Duplicate entry 'Biology' for key 'deck.uq_deck_name'", "23000", 1062);
        assertTrue(DeckController.isDuplicateDeckName(duplicateName));
        assertTrue(DeckController.isDuplicateDeckName(new CustomException("wrapped", duplicateName)));
    }

    @Test
    void otherDatabaseErrorsAreNotADuplicateDeckName() {
        assertFalse(DeckController.isDuplicateDeckName(
                new SQLException("Duplicate entry '1000' for key 'card.PRIMARY'", "23000", 1062)));
        assertFalse(DeckController.isDuplicateDeckName(
                new SQLException("Communications link failure", "08S01", 0)));
        assertFalse(DeckController.isDuplicateDeckName(new RuntimeException("uq_deck_name")));
        assertFalse(DeckController.isDuplicateDeckName(null));
    }

    @Test
    void failedLoadKeepsTheCauseAndTheDecksAlreadyInMemory() throws Exception {
        SQLException down = new SQLException("Communications link failure", "08S01");
        DeckController failing = new DeckController(null, new FailingDeckDao(down));
        failing.createDeck("Biology", "d");

        CustomException e = assertThrows(CustomException.class, failing::loadDecks);

        assertSame(down, e.getCause());
        assertEquals(1, failing.allDecks().size());
    }

    /** A DAO whose reads fail, as they do when the server goes away. */
    private static class FailingDeckDao extends DeckDAOImpl {
        private final SQLException error;

        FailingDeckDao(SQLException error) {
            this.error = error;
        }

        @Override
        public List<Deck> getAllDecks() throws SQLException {
            throw error;
        }

        @Override
        public int getLastID() throws SQLException {
            throw error;
        }
    }
}
