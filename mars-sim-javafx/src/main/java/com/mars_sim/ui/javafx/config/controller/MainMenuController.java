/**
 * Mars Simulation Project
 * MainMenuController.java
 * @version 3.1.0 2017-05-08
 * @author Manny Kung
 */

package com.mars_sim.ui.javafx.config.controller;

import java.net.URL;
import java.util.ResourceBundle;
import java.util.logging.Logger;

import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.ui.javafx.mainmenu.ControlledScreen;
import com.mars_sim.ui.javafx.mainmenu.MainMenu;
import com.mars_sim.ui.javafx.mainmenu.ScreensSwitcher;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
//import javafx.scene.control.Button;
import javafx.scene.control.Label;

public class MainMenuController implements Initializable, ControlledScreen {

	private static final Logger logger = Logger.getLogger(MainMenuController.class.getName());

	@FXML Label rotationRate;
	@FXML Label buildLabel;

	//@FXML private Button button0, button1, button2;

    ScreensSwitcher switcher;
    /**
     * Initializes the controller class.
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
    	if (rotationRate != null && (rotationRate.getText() == null || rotationRate.getText().isEmpty())) {
    		rotationRate.setText("500");
    	}
    	if (buildLabel != null) {
    		setBuild();
    	}
    }

    public void setScreenParent(ScreensSwitcher screenParent){
        switcher = screenParent;
        setBuild();
    }

    //@FXML
    //private void onMouseExited(ActionEvent event) {
    //	menu.setFont("-fx-text-fill: #FFB03B;");
    //}

    //@FXML
    //private void enlarge(ActionEvent event){
    //	button0.setStyle("-fx-background-color:#dae7f3;");
    //}

    @FXML
    private void goToOne(ActionEvent event){
    	if (switcher != null && switcher.getMainMenu() != null) {
    		switcher.getMainMenu().runNew(false, false);
    	}
    	else {
    		logger.warning("Main menu switcher is not available. Cannot start a new simulation.");
    	}
    }

    @FXML
    private void goToTwo(ActionEvent event){
    	if (switcher != null && switcher.getMainMenu() != null) {
    		switcher.getMainMenu().runLoad(false);
    	}
    	else {
    		logger.warning("Main menu switcher is not available. Cannot load a simulation.");
    	}
    }

    @FXML
    private void goToThree(ActionEvent event){
    	if (switcher != null && switcher.getMainMenu() != null) {
    		switcher.getMainMenu().runMultiplayer();
    	}
    	else {
    		logger.warning("Main menu switcher is not available. Cannot open multiplayer.");
    	}
    }

    @FXML
    private void goToScreen2(ActionEvent event){
    	if (switcher != null) {
    		switcher.setScreen(MainMenu.screen2ID);
    	}
    }

    @FXML
    private void goToScreen3(ActionEvent event){
    	if (switcher != null) {
    		switcher.setScreen(MainMenu.screen3ID);
    	}
    }

    @FXML
    private void exit(ActionEvent event){
    	if (switcher != null && switcher.getMainMenu() != null) {
    		switcher.exitDialog(switcher.getMainMenu().getStage());
    	}
    }

    @FXML
    private void setDefaultRotation(ActionEvent event) {
    	if (rotationRate != null) {
    		rotationRate.setText("500");
    	}
    	if (switcher != null && switcher.getMainMenu() != null) {
    		switcher.getMainMenu().getSpinningGlobe().setDefaultRotation();
    	}
    }

    public void setRotation(int rate) {
    	rotationRate.setText(rate+"");
    }
    
    public void setBuild() {
    	String build = SimulationRuntime.VERSION.getBuildDescription();
    	buildLabel.setText(build);
    }
}
