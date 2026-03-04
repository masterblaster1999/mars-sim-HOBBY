/**
 * Mars Simulation Project
 * Screen2Controller.java
 * @version 3.1.0 2017-05-08
 * @author Manny Kung
 */

package com.mars_sim.ui.javafx.config.controller;
 

import java.net.URL;
import java.util.ResourceBundle;
import java.util.logging.Logger;

import com.mars_sim.ui.javafx.mainmenu.ControlledScreen;
import com.mars_sim.ui.javafx.mainmenu.MainMenu;
import com.mars_sim.ui.javafx.mainmenu.ScreensSwitcher;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;


public class Screen2Controller implements Initializable , ControlledScreen {

	private static final Logger logger = Logger.getLogger(Screen2Controller.class.getName());

    ScreensSwitcher switcher;
    /**
     * Initializes the controller class.
     */
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        // No eager setup required.
    }
    
    public void setScreenParent(ScreensSwitcher screenParent){
        switcher = screenParent;
    }

    @FXML
    private void goToScreen1(ActionEvent event){
    	if (switcher != null) {
    		switcher.setScreen(MainMenu.screen1ID);
    	}
    	else {
    		logger.warning("Screen switcher not initialized. Cannot navigate to screen 1.");
    	}
    }
    
    @FXML
    private void goToScreen3(ActionEvent event){
    	if (switcher != null) {
    		switcher.setScreen(MainMenu.screen3ID);
    	}
    	else {
    		logger.warning("Screen switcher not initialized. Cannot navigate to screen 3.");
    	}
    }
}
