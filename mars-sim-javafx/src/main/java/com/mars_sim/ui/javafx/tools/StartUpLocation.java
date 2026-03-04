package com.mars_sim.ui.javafx.tools;

import java.awt.HeadlessException;
import java.awt.MouseInfo;
import java.awt.Point;
import java.util.List;

import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;

/**
 * Computes startup coordinates so a window opens centered on the currently
 * active monitor when multiple screens are present.
 */
public class StartUpLocation {

    private double xPos = 0D;
    private double yPos = 0D;

    public StartUpLocation(double windowWidth, double windowHeight) {
        try {
            Point p = MouseInfo.getPointerInfo().getLocation();
            List<Screen> screens = Screen.getScreens();
            if (p != null && screens != null && screens.size() > 1) {
                for (Screen screen : screens) {
                    Rectangle2D bounds = screen.getVisualBounds();
                    if (bounds.contains(p.x, p.y)) {
                        xPos = bounds.getMinX() + ((bounds.getMaxX() - bounds.getMinX() - windowWidth) / 2);
                        yPos = bounds.getMinY() + ((bounds.getMaxY() - bounds.getMinY() - windowHeight) / 2);
                        return;
                    }
                }
            }
        } catch (HeadlessException headlessException) {
            headlessException.printStackTrace();
        }
    }

    public double getXPos() {
        return xPos;
    }

    public double getYPos() {
        return yPos;
    }
}
