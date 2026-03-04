package com.mars_sim.ui.javafx;

import com.almasb.fxgl.scene.GameScene;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Lightweight JavaFX facade used by the actively-maintained msp JavaFX package.
 * <p>
 * The original {@code org.mars_sim.javafx.MainScene} implementation depends on
 * legacy APIs and does not currently compile against the modern core/UI module
 * layout. This class keeps a minimal compatible API surface so current JavaFX
 * screens can compile while the legacy scene stack is migrated incrementally.
 */
public class MainScene {

    private static final Pattern LOADING_PROGRESS_PATTERN = Pattern.compile("(\\d{1,3})%");
    public static final int TAB_PANEL_HEIGHT = 35;

    public static final String THEME_PATH = "/fxui/css/theme/";
    public static final String ORANGE_CSS_THEME = THEME_PATH + "nimrodskin.css";
    public static final String BLUE_CSS_THEME = THEME_PATH + "snowBlue.css";

    private static int theme = 6;

    private final AnchorPane anchorPane = new AnchorPane();
    private final Object loadingLock = new Object();

    private final int width;

    private final int height;

    private final GameScene gameScene;

    private Stage loadingStage;
    private ProgressIndicator loadingSpinner;
    private ProgressBar loadingProgressBar;
    private Label loadingLabel;
    private Label loadingHintLabel;
    private Label loadingPercentLabel;

    public MainScene(int width, int height, GameScene gameScene) {
        this.width = width;
        this.height = height;
        this.gameScene = gameScene;
        anchorPane.setPrefSize(width, height);
    }

    public void createLoadingIndicator() {
        createLoadingIndicator("Loading simulation...");
    }

    public void createLoadingIndicator(String message) {
        runOnFxThread(() -> {
            synchronized (loadingLock) {
                if (loadingStage == null) {
                    loadingSpinner = new ProgressIndicator();
                    loadingSpinner.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
                    loadingSpinner.setMaxSize(64, 64);

                    loadingProgressBar = new ProgressBar(ProgressIndicator.INDETERMINATE_PROGRESS);
                    loadingProgressBar.setPrefWidth(250);
                    loadingProgressBar.setMinHeight(10);
                    loadingProgressBar.setVisible(false);

                    loadingPercentLabel = new Label("");
                    loadingPercentLabel.setVisible(false);
                    loadingPercentLabel.setStyle("-fx-text-fill: #90a4ae; -fx-font-size: 10px;");

                    loadingLabel = new Label();
                    loadingLabel.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
                    loadingLabel.setMaxWidth(320);
                    loadingLabel.setWrapText(true);

                    loadingHintLabel = new Label("Please wait...");
                    loadingHintLabel.setStyle("-fx-text-fill: #cfd8dc; -fx-font-size: 12px;");

                    VBox content = new VBox(8,
                            loadingSpinner,
                            loadingProgressBar,
                            loadingLabel,
                            loadingHintLabel,
                            loadingPercentLabel);
                    content.setAlignment(Pos.CENTER);
                    content.setPadding(new Insets(20));

                    StackPane root = new StackPane(content);
                    root.setStyle("-fx-background-color: rgba(0, 0, 0, 0.85); "
                            + "-fx-background-radius: 8; -fx-border-radius: 8; "
                            + "-fx-border-color: rgba(255,255,255,0.25);");

                    Scene scene = new Scene(root);
                    scene.setFill(Color.TRANSPARENT);

                    loadingStage = new Stage(StageStyle.TRANSPARENT);
                    loadingStage.initModality(Modality.NONE);
                    if (gameScene != null) {
                        Window owner = resolveLoadingOwnerWindow();
                        if (owner != null) {
                            loadingStage.initOwner(owner);
                        }
                    }
                    loadingStage.setAlwaysOnTop(true);
                    loadingStage.setResizable(false);
                    loadingStage.setScene(scene);
                }

                loadingLabel.setText(message != null && !message.isBlank()
                        ? message
                        : "Loading simulation...");
                updateLoadingMessageHint(message);
                updateLoadingProgress(message);

                if (ownerWindowIsReady()) {
                    loadingStage.toFront();
                }

                if (!loadingStage.isShowing()) {
                    loadingStage.show();
                }
                loadingStage.sizeToScene();
                positionLoadingStage();
            }
        });
    }

    public void updateLoadingIndicator(String message) {
        createLoadingIndicator(message);
    }

    private void updateLoadingMessageHint(String message) {
        if (loadingHintLabel == null) {
            return;
        }
        if ((message != null) && message.trim().endsWith("...")) {
            loadingHintLabel.setText("This may take a few seconds");
        }
        else if ((message != null) && message.toLowerCase().contains("scenario")) {
            loadingHintLabel.setText("Scenario assets are loading");
        }
        else {
            loadingHintLabel.setText("Please wait...");
        }
    }

    private void updateLoadingProgress(String message) {
        if ((loadingSpinner == null) || (loadingProgressBar == null) || (loadingPercentLabel == null)) {
            return;
        }

        Double progress = parseLoadingProgress(message);
        if (progress == null) {
            loadingSpinner.setVisible(true);
            loadingProgressBar.setVisible(false);
            loadingProgressBar.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
            loadingPercentLabel.setVisible(false);
            return;
        }

        loadingSpinner.setVisible(false);
        loadingProgressBar.setVisible(true);
        loadingProgressBar.setProgress(progress);
        loadingPercentLabel.setText(Math.round(progress * 100D) + "%");
        loadingPercentLabel.setVisible(true);
    }

    private Double parseLoadingProgress(String message) {
        if ((message == null) || message.isBlank()) {
            return null;
        }

        Matcher matcher = LOADING_PROGRESS_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }

        int percentage = Integer.parseInt(matcher.group(1));
        if ((percentage < 0) || (percentage > 100)) {
            return null;
        }

        return percentage / 100D;
    }

    private Window resolveLoadingOwnerWindow() {
        if (gameScene == null) {
            return null;
        }
        if ((gameScene.getRoot() == null) || (gameScene.getRoot().getScene() == null)) {
            return null;
        }
        return gameScene.getRoot().getScene().getWindow();
    }

    private boolean ownerWindowIsReady() {
        Window owner = resolveLoadingOwnerWindow();
        return (owner != null) && owner.isShowing();
    }

    private void positionLoadingStage() {
        Window owner = resolveLoadingOwnerWindow();
        if ((owner == null) || !owner.isShowing()) {
            loadingStage.centerOnScreen();
            return;
        }

        double stageWidth = loadingStage.getWidth();
        double stageHeight = loadingStage.getHeight();
        if ((stageWidth <= 0D) || (stageHeight <= 0D)) {
            Rectangle2D ownerBounds = new Rectangle2D(owner.getX(), owner.getY(), owner.getWidth(), owner.getHeight());
            loadingStage.setX(ownerBounds.getMinX() + ((ownerBounds.getWidth() - loadingStage.getMinWidth()) / 2D));
            loadingStage.setY(ownerBounds.getMinY() + ((ownerBounds.getHeight() - loadingStage.getMinHeight()) / 2D));
        }
        else {
            loadingStage.setX(owner.getX() + ((owner.getWidth() - stageWidth) / 2D));
            loadingStage.setY(owner.getY() + ((owner.getHeight() - stageHeight) / 2D));
        }
    }

    public void finalizeMainScene() {
        runOnFxThread(() -> {
            synchronized (loadingLock) {
                if (loadingStage != null) {
                    loadingStage.hide();
                }
            }
        });
    }

    public AnchorPane getAnchorPane() {
        return anchorPane;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public GameScene getGameScene() {
        return gameScene;
    }

    public static int getTheme() {
        return theme;
    }

    public static void setTheme(int themeValue) {
        theme = themeValue;
    }

    public static void setQuickToolTip(Node node, String text) {
        if (node == null || text == null) {
            return;
        }
        Tooltip tooltip = new Tooltip(text);
        tooltip.getStyleClass().add("ttip");
        Tooltip.install(node, tooltip);
        tooltip.setOnShowing(event -> tooltip.setText(text));
    }

    private static void runOnFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
