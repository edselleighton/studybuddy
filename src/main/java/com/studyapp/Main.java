package com.studyapp;

import com.studyapp.util.AppLog;

import com.studyapp.controller.MainController;
import com.studyapp.view.MainFrame;
import com.studyapp.view.SetupPanel;

import com.studyapp.view.SplashScreen;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

public class Main extends Application {
    public static final MainController MAIN_CONTROLLER = new MainController();

    @Override
    public void start(Stage primaryStage) {
        primaryStage.initStyle(StageStyle.TRANSPARENT);
        if (MAIN_CONTROLLER.tryAutoLogin()) {
            SplashScreen.show(primaryStage, MAIN_CONTROLLER, () -> {});
        } else {
            showAutoLoginFailure(primaryStage);
        }
    }

    /**
     * Shows the login card with the reason auto-login failed. When signing in
     * worked but the data could not be loaded, the error offers Retry, which
     * runs the auto-login again.
     */
    private static void showAutoLoginFailure(Stage stage) {
        String message = MAIN_CONTROLLER.getAutoLoginMessage();
        if (!MAIN_CONTROLLER.isAutoLoginLoadFailure()) {
            showLogin(stage, message);
            return;
        }
        showLogin(stage, null);
        Platform.runLater(() -> MainFrame.showErrorDialog(message, () -> retryAutoLogin(stage)));
    }

    private static void retryAutoLogin(Stage stage) {
        if (MAIN_CONTROLLER.tryAutoLogin()) {
            SplashScreen.show(stage, MAIN_CONTROLLER, () -> {});
            return;
        }
        String message = MAIN_CONTROLLER.getAutoLoginMessage();
        if (MAIN_CONTROLLER.isAutoLoginLoadFailure()) {
            MainFrame.showErrorDialog(message, () -> retryAutoLogin(stage));
        } else if (message != null) {
            MainFrame.showErrorDialog(message);
        }
    }

    /**
     * Shows the login card on the primary stage: at start-up when there is
     * no usable saved login, and again after signing out.
     *
     * @param message shown in an error dialog once the card is visible, or {@code null}
     */
    public static void showLogin(Stage stage, String message) {
        // Coming back from the main window: leave its maximised state and its exit prompt.
        stage.hide();
        stage.setMaximized(false);
        stage.setOnCloseRequest(null);

        Scene setupScene = SetupPanel.createScene(stage, MAIN_CONTROLLER, () ->
                SplashScreen.show(stage, MAIN_CONTROLLER, () -> {})
        );
        stage.setTitle("Study Assistant");
        stage.setScene(setupScene);
        stage.show();

        if (message != null) {
            Platform.runLater(() -> MainFrame.showErrorDialog(message));
        }
    }

    public static void main(String[] args) {
        // Optional CLI fallback:
        // new CLIView(new MainController()).start();

        AppLog.init();
        Application.launch(args);
    }
}
