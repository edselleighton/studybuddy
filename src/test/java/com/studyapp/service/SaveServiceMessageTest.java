package com.studyapp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;

import com.studyapp.controller.DeckController;

class SaveServiceMessageTest {

    @Test
    void duplicateDeckNameFromMySqlGetsItsOwnMessage() {
        // Audit #3: MySQL error 1062 on the deck name used to show only the general save error.
        SQLException duplicate = new SQLException(
                "Duplicate entry 'Café' for key 'deck.uq_deck_name'", "23000", 1062);

        assertEquals(DeckController.MSG_NAME_EXISTS_IN_DATABASE, SaveService.saveFailureMessage(duplicate));
    }

    @Test
    void otherFailuresKeepTheGeneralMessage() {
        assertEquals(SaveService.MSG_SAVE_FAILED,
                SaveService.saveFailureMessage(new SQLException("Communications link failure", "08S01", 0)));
        assertEquals(SaveService.MSG_SAVE_FAILED,
                SaveService.saveFailureMessage(
                        new SQLException("Duplicate entry '1000' for key 'card.PRIMARY'", "23000", 1062)));
    }
}
