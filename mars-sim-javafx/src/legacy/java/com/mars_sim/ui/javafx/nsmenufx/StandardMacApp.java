package com.mars_sim.ui.javafx.nsmenufx;

import de.codecentric.centerdevice.MenuToolkit;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Skeleton for Standard Macintosh Application See:
 * "OS X Human Interface Guidelines"
 */
public class StandardMacApp extends Application {
	static final String appName = "Standard";
	static final String mainWindowTitle = "Main";
	static final String childWindowTitle = "Child";

	static long counter = 1;

	@Override
	public void start(Stage primaryStage) throws Exception {
		StackPane root = new StackPane();
		Button button = new Button();
		button.setText("Create new Stage");
		button.setOnAction(action -> createNewStage());
		root.getChildren().add(button);

		primaryStage.setScene(new Scene(root, 300, 200));
		primaryStage.requestFocus();
		primaryStage.setTitle(mainWindowTitle);
		primaryStage.show();

		MenuToolkit tk = MenuToolkit.toolkit();

		MenuBar bar = new MenuBar();

		// Application Menu
		Menu appMenu = new Menu(appName); // Name for appMenu can't be set at
											// Runtime
		MenuItem aboutItem = tk.createAboutMenuItem(appName);
		MenuItem prefsItem = new MenuItem("Preferences...");
		prefsItem.setOnAction(action -> showInfoDialog("Preferences", "No configurable preferences are available yet."));
		appMenu.getItems().addAll(aboutItem, new SeparatorMenuItem(), prefsItem, new SeparatorMenuItem(),
				tk.createHideMenuItem(appName), tk.createHideOthersMenuItem(), tk.createUnhideAllMenuItem(),
				new SeparatorMenuItem(), tk.createQuitMenuItem(appName));

		// File Menu
		Menu fileMenu = new Menu("File");
		MenuItem newItem = new MenuItem("New...");
		newItem.setOnAction(action -> createNewStage());
		MenuItem closeAllItem = new MenuItem("Close All Windows");
		closeAllItem.setOnAction(action -> {
			for (Window window : Window.getWindows()) {
				if (window.isShowing()) {
					window.hide();
				}
			}
		});
		fileMenu.getItems().addAll(newItem, new SeparatorMenuItem(), tk.createCloseWindowMenuItem(),
				new SeparatorMenuItem(), closeAllItem);

		// Edit Menu
		Menu editMenu = new Menu("Edit");
		MenuItem renameFocused = new MenuItem("Rename Focused Window");
		renameFocused.setOnAction(action -> {
			Stage focused = getFocusedStage();
			if (focused == null) {
				showInfoDialog("Edit", "No focused window is available.");
				return;
			}
			focused.setTitle(childWindowTitle + " " + (counter++));
		});
		editMenu.getItems().add(renameFocused);

		// Format Menu
		Menu formatMenu = new Menu("Format");
		MenuItem toggleResizable = new MenuItem("Toggle Main Window Resizable");
		toggleResizable.setOnAction(action -> primaryStage.setResizable(!primaryStage.isResizable()));
		formatMenu.getItems().add(toggleResizable);

		// View Menu
		Menu viewMenu = new Menu("View");
		MenuItem showMainWindow = new MenuItem("Bring Main Window to Front");
		showMainWindow.setOnAction(action -> {
			primaryStage.show();
			primaryStage.toFront();
		});
		MenuItem toggleFullscreen = new MenuItem("Toggle Full Screen");
		toggleFullscreen.setOnAction(action -> primaryStage.setFullScreen(!primaryStage.isFullScreen()));
		viewMenu.getItems().addAll(showMainWindow, toggleFullscreen);

		// Window Menu
		Menu windowMenu = new Menu("Window");
		windowMenu.getItems().addAll(tk.createMinimizeMenuItem(), tk.createZoomMenuItem(), tk.createCycleWindowsItem(),
				new SeparatorMenuItem(), tk.createBringAllToFrontItem());

		// Help Menu
		Menu helpMenu = new Menu("Help");
		MenuItem helpItem = new MenuItem("Standard Mac App Help");
		helpItem.setOnAction(action -> showInfoDialog("Help", "Use File > New to open child windows."));
		helpMenu.getItems().add(helpItem);

		bar.getMenus().addAll(appMenu, fileMenu, editMenu, formatMenu, viewMenu, windowMenu, helpMenu);

		tk.autoAddWindowMenuItems(windowMenu);
		tk.setGlobalMenuBar(bar);
	}

	private void createNewStage() {
		Stage stage = new Stage();
		stage.setScene(new Scene(new StackPane()));
		stage.setTitle(childWindowTitle + " " + (counter++));
		stage.show();
	}

	private Stage getFocusedStage() {
		for (Window window : Window.getWindows()) {
			if (window.isFocused() && window instanceof Stage) {
				return (Stage) window;
			}
		}
		return null;
	}

	private void showInfoDialog(String title, String content) {
		Alert alert = new Alert(Alert.AlertType.INFORMATION);
		alert.setTitle(title);
		alert.setHeaderText(null);
		alert.setContentText(content);
		alert.showAndWait();
	}

	public static void main(String[] args) {
		launch(args);
	}
}
