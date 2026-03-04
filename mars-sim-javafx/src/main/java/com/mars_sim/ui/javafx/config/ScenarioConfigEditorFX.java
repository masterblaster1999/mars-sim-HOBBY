package com.mars_sim.ui.javafx.config;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;

import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationBuilder;
import com.mars_sim.core.SimulationConfig;
import com.mars_sim.core.configuration.Scenario;
import com.mars_sim.core.configuration.ScenarioConfig;
import com.mars_sim.ui.javafx.mainmenu.MainMenu;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Compatibility adapter for scenario startup in the JavaFX main menu.
 * <p>
 * The historical full editor is not yet migrated. This class provides a
 * lightweight scenario picker and starts the selected scenario using modern core
 * bootstrap APIs.
 */
public class ScenarioConfigEditorFX {

    private static final Logger logger = Logger.getLogger(ScenarioConfigEditorFX.class.getName());
    private static final Preferences PREFS = Preferences.userNodeForPackage(ScenarioConfigEditorFX.class);
    private static final String LAST_SCENARIO_KEY = "lastSelectedScenario";

    private final MainMenu mainMenu;
    private final boolean isFXGL;
    private final boolean isCommanderMode;

    private Stage pickerStage;
    private ComboBox<ScenarioOption> scenarioCombo;
    private Label detailsLabel;
    private Button startButton;
    private Button cancelButton;

    public ScenarioConfigEditorFX(MainMenu mainMenu, boolean isCommanderMode, boolean isFXGL) {
        this.mainMenu = mainMenu;
        this.isCommanderMode = isCommanderMode;
        this.isFXGL = isFXGL;

        logger.info(() -> "Opening JavaFX scenario picker. commanderMode=" + isCommanderMode);

        if (mainMenu == null || mainMenu.getMainScene() == null) {
            logger.warning("MainMenu/MainScene is unavailable. Cannot start scenario bootstrap.");
            return;
        }

        CompletableFuture.supplyAsync(this::loadScenarioOptions)
                .whenComplete((options, error) -> {
                    if (error != null) {
                        logger.log(Level.SEVERE, "Failed to load available scenarios.", error);
                        Platform.runLater(() -> showError("Unable to load scenarios", error));
                        return;
                    }
                    Platform.runLater(() -> showPicker(options));
                });
    }

    private List<ScenarioOption> loadScenarioOptions() {
        SimulationConfig.loadConfig();
        SimulationBuilder builder = new SimulationBuilder();
        ScenarioConfig config = builder.getScenarioConfig();

        List<ScenarioOption> options = new ArrayList<>();
        for (Scenario scenario : config.getKnownItems()) {
            options.add(new ScenarioOption(scenario));
        }
        options.sort(Comparator.comparing(ScenarioOption::name, String.CASE_INSENSITIVE_ORDER));

        if (options.isEmpty()) {
            options.add(new ScenarioOption(ScenarioConfig.DEFAULT_SCENARIO, "Default startup scenario.", 0, 0, 0));
        }

        return options;
    }

    private void showPicker(List<ScenarioOption> options) {
        Label title = new Label("Choose Scenario");
        title.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        scenarioCombo = new ComboBox<>();
        scenarioCombo.getItems().setAll(options);
        scenarioCombo.setMaxWidth(Double.MAX_VALUE);
        scenarioCombo.setPromptText("Select a scenario");

        detailsLabel = new Label();
        detailsLabel.setWrapText(true);
        detailsLabel.setMinHeight(80);
        detailsLabel.setStyle("-fx-text-fill: #cfd8dc;");

        Label modeLabel = new Label(isCommanderMode
                ? "Commander mode enabled."
                : "Sandbox mode enabled.");
        modeLabel.setStyle("-fx-text-fill: #90a4ae;");

        startButton = new Button("Start");
        cancelButton = new Button("Cancel");
        startButton.setDefaultButton(true);
        cancelButton.setCancelButton(true);

        startButton.setOnAction(event -> startScenario());
        cancelButton.setOnAction(event -> closePicker());

        HBox actions = new HBox(8, startButton, cancelButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(10, title, scenarioCombo, detailsLabel, modeLabel, actions);
        root.setPadding(new Insets(14));
        root.setStyle("-fx-background-color: #1f1f1f; -fx-border-color: #4f5b62; -fx-border-width: 1;");
        VBox.setVgrow(detailsLabel, Priority.ALWAYS);

        pickerStage = new Stage();
        if (mainMenu.getStage() != null) {
            pickerStage.initOwner(mainMenu.getStage());
            pickerStage.initModality(Modality.WINDOW_MODAL);
        } else {
            pickerStage.initModality(Modality.APPLICATION_MODAL);
        }
        pickerStage.setTitle("Mars Simulation Project - Scenario Picker");
        pickerStage.setResizable(false);
        pickerStage.setOnCloseRequest(event -> pickerStage = null);
        pickerStage.setScene(new javafx.scene.Scene(root, 460, 250));
        pickerStage.getScene().addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if ((event.getCode() == KeyCode.ENTER) && (scenarioCombo.getValue() != null)) {
                startScenario();
                event.consume();
            }
            else if (event.getCode() == KeyCode.ESCAPE) {
                closePicker();
                event.consume();
            }
        });

        scenarioCombo.setOnMouseClicked(e -> {
            if ((e.getClickCount() == 2) && (scenarioCombo.getValue() != null)) {
                startScenario();
                e.consume();
            }
        });

        scenarioCombo.getSelectionModel().selectedItemProperty().addListener((obs, oldValue, newValue) -> {
            updateScenarioDetails(newValue);
        });

        ScenarioOption defaultOption = options.stream()
                .filter(option -> ScenarioConfig.DEFAULT_SCENARIO.equals(option.name()))
                .findFirst()
                .orElse(options.get(0));
        ScenarioOption initialOption = getInitialScenarioSelection(options, defaultOption);
        scenarioCombo.getSelectionModel().select(initialOption);
        updateScenarioDetails(initialOption);

        pickerStage.show();
        pickerStage.toFront();
    }

    private void startScenario() {
        ScenarioOption selected = scenarioCombo.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }

        persistLastSelectedScenario(selected.name());
        setControlsDisabled(true);
        mainMenu.getMainScene().createLoadingIndicator("Starting scenario: " + selected.name() + "...");

        CompletableFuture.runAsync(() -> startScenarioSimulation(selected.name()))
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        logger.log(Level.SEVERE, "Failed to start selected scenario.", error);
                        Platform.runLater(() -> {
                            mainMenu.getMainScene().finalizeMainScene();
                            setControlsDisabled(false);
                            showError("Unable to start scenario '" + selected.name() + "'", error);
                        });
                        return;
                    }

                    Platform.runLater(() -> {
                        closePicker();
                        mainMenu.closeStage(isFXGL);
                        mainMenu.getMainScene().finalizeMainScene();
                    });
                });
    }

    private void startScenarioSimulation(String scenarioName) {
        SimulationConfig.loadConfig();
        SimulationBuilder builder = new SimulationBuilder();
        builder.setScenarioName(scenarioName);
        Simulation sim = builder.start(status -> {
            if (status != null && !status.isBlank()) {
                logger.fine(status);
                mainMenu.getMainScene().updateLoadingIndicator("Starting scenario: " + scenarioName + " — " + status);
            }
        });
        sim.startClock(false);
    }

    private void updateScenarioDetails(ScenarioOption option) {
        if (option == null) {
            detailsLabel.setText("");
            return;
        }

        String description = option.description();
        if (description == null || description.isBlank()) {
            description = "No description provided.";
        }

        detailsLabel.setText(description + System.lineSeparator()
                + "Initial settlements: " + option.initialSettlements()
                + " | Arrivals: " + option.arrivals()
                + " | Max colonies: " + option.maxColonies());
    }

    private void setControlsDisabled(boolean disabled) {
        if (scenarioCombo != null) {
            scenarioCombo.setDisable(disabled);
        }
        if (startButton != null) {
            startButton.setDisable(disabled);
        }
        if (cancelButton != null) {
            cancelButton.setDisable(disabled);
        }
    }

    private void closePicker() {
        if (pickerStage != null) {
            pickerStage.close();
            pickerStage = null;
        }
    }

    private void showError(String header, Throwable error) {
        Alert alert = new Alert(AlertType.ERROR);
        alert.setTitle("Simulation Startup Error");
        alert.setHeaderText(header);
        alert.setContentText(error.getMessage() != null ? error.getMessage() : error.toString());

        if (pickerStage != null) {
            alert.initOwner(pickerStage);
        } else if (mainMenu.getStage() != null) {
            alert.initOwner(mainMenu.getStage());
        }

        alert.showAndWait();
    }

    private ScenarioOption getInitialScenarioSelection(List<ScenarioOption> options, ScenarioOption defaultOption) {
        String lastSelectedName = PREFS.get(LAST_SCENARIO_KEY, null);
        if (lastSelectedName != null && !lastSelectedName.isBlank()) {
            for (ScenarioOption option : options) {
                if (lastSelectedName.equals(option.name())) {
                    return option;
                }
            }
        }
        return defaultOption;
    }

    private void persistLastSelectedScenario(String scenarioName) {
        if (scenarioName == null || scenarioName.isBlank()) {
            return;
        }
        try {
            PREFS.put(LAST_SCENARIO_KEY, scenarioName);
        } catch (SecurityException se) {
            logger.log(Level.FINE, "Unable to persist scenario picker selection.", se);
        }
    }

    private record ScenarioOption(
            String name,
            String description,
            int initialSettlements,
            int arrivals,
            int maxColonies) {

        private ScenarioOption(Scenario scenario) {
            this(
                    scenario.getName(),
                    scenario.getDescription(),
                    scenario.getSettlements() != null ? scenario.getSettlements().size() : 0,
                    scenario.getArrivals() != null ? scenario.getArrivals().size() : 0,
                    scenario.getMaxColonies());
        }

        @Override
        public String toString() {
            return name;
        }
    }
}
