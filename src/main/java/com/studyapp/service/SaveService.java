package com.studyapp.service;

import java.util.logging.Level;
import java.util.logging.Logger;
import com.studyapp.util.AppLog;

import java.sql.Connection;

import com.studyapp.controller.CustomException;
import com.studyapp.controller.DeckController;
import com.studyapp.controller.FlashcardController;
import com.studyapp.controller.ReviewController;
import com.studyapp.controller.StudyController;
import com.studyapp.db.DatabaseConnection;

public class SaveService {
    /** Shown to the user; the technical cause goes to the log. */
    public static final String MSG_SAVE_FAILED =
            "Your changes could not be saved and are still unsaved. Check that MySQL is running, "
                    + "then try again. Details are in the log folder " + AppLog.LOG_FOLDER_HINT + ".";

    private static final Logger LOG = AppLog.get(SaveService.class);


    /** The duplicate deck name gets its own message; everything else the general one. */
    static String saveFailureMessage(Throwable error) {
        return DeckController.isDuplicateDeckName(error)
                ? DeckController.MSG_NAME_EXISTS_IN_DATABASE
                : MSG_SAVE_FAILED;
    }

    public void saveAll(
            DeckController deckController,
            FlashcardController flashcardController,
            StudyController studyController,
            ReviewController reviewController) throws CustomException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                deckController.persistPendingChanges(conn);
                flashcardController.persistPendingChanges(conn);
                studyController.persistNewStudySessions(conn);
                reviewController.persistPendingChanges(conn);
                studyController.finalizeStudySessions(conn);

                conn.commit();

                deckController.markPendingChangesSaved();
                flashcardController.markPendingChangesSaved();
                studyController.markPendingChangesSaved();
                reviewController.markPendingChangesSaved();
            } catch (Exception e) {
                conn.rollback();
                LOG.log(Level.SEVERE, "Saving failed; the changes were rolled back", e);
                throw new CustomException(saveFailureMessage(e), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "Saving failed", e);
            throw new CustomException(MSG_SAVE_FAILED, e);
        }
    }
}
