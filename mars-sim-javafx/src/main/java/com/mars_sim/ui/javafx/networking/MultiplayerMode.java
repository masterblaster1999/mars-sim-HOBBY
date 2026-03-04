package com.mars_sim.ui.javafx.networking;

import java.io.IOException;
import java.util.logging.Logger;

import com.jfoenix.controls.JFXButton;
import com.jfoenix.controls.JFXDialog;
import com.jfoenix.controls.JFXDialog.DialogTransition;
import com.mars_sim.ui.javafx.mainmenu.MainMenu;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Compatibility adapter for multiplayer entry points used by the JavaFX main
 * menu.
 * <p>
 * The legacy multiplayer stack has not been migrated yet. This adapter now
 * provides a visible status dialog and restores the main menu state.
 */
public class MultiplayerMode {

    private static final Logger logger = Logger.getLogger(MultiplayerMode.class.getName());

    private final Runnable modeTask;
    private final MainMenu mainMenu;
    private JFXDialog choiceDialog;

    public MultiplayerMode(MainMenu mainMenu) throws IOException {
        this.mainMenu = mainMenu;
        this.modeTask = this::showUnavailableDialog;
    }

    public Runnable getModeTask() {
        return modeTask;
    }

    public JFXDialog getChoiceDialog() {
        return choiceDialog;
    }

    public void setChoiceDialog(JFXDialog choiceDialog) {
        this.choiceDialog = choiceDialog;
    }

    private void showUnavailableDialog() {
        Platform.runLater(() -> {
            if (mainMenu == null || mainMenu.getPane() == null) {
                showFallbackAlert();
                return;
            }

            Label header = new Label("Multiplayer mode is under active migration.");
            Label body = new Label("Please use single-player for now.");

            JFXButton backButton = new JFXButton("Back to Menu");
            backButton.setOnAction(e -> {
                if (choiceDialog != null) {
                    choiceDialog.close();
                }
                mainMenu.restoreMainMenu();
            });

            VBox contentBox = new VBox(12, header, body, backButton);
            contentBox.setAlignment(Pos.CENTER);
            contentBox.setPadding(new Insets(16));

            StackPane content = new StackPane(contentBox);
            content.setStyle("-fx-background-color: black;");

            choiceDialog = new JFXDialog(mainMenu.getPane(), content, DialogTransition.CENTER);
            choiceDialog.setOverlayClose(false);
            choiceDialog.show();

            logger.info("Multiplayer mode is currently unavailable; fallback dialog displayed.");
        });
    }

    private void showFallbackAlert() {
        Alert alert = new Alert(AlertType.INFORMATION);
        alert.setTitle("Multiplayer");
        alert.setHeaderText("Multiplayer mode is currently unavailable");
        alert.setContentText("The JavaFX multiplayer migration is in progress.");
        alert.showAndWait();
        if (mainMenu != null) {
            mainMenu.restoreMainMenu();
        }
    }
}
