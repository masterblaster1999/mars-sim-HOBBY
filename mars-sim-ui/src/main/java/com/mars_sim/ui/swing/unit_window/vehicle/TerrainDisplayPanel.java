/**
 * Mars Simulation Project
 * TerrainDisplayPanel.java
 * @version 3.2.0 2021-06-20
 * @author Scott Davis
 */

package com.mars_sim.ui.swing.unit_window.vehicle;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.util.Locale;

import javax.swing.JPanel;
import javax.swing.border.LineBorder;

import com.mars_sim.core.vehicle.StatusType;
import com.mars_sim.core.vehicle.Vehicle;
import com.mars_sim.ui.swing.StyleManager;

/**
 * The TerrainDisplayPanel class displays the compass direction a vehicle is
 * currently traveling.
 */
class TerrainDisplayPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int PANEL_WIDTH = 102;
	private static final int PANEL_HEIGHT = 58;
	private static final Color BORDER_COLOR = Color.ORANGE.darker();
	private static final Color PANEL_BACKGROUND = Color.BLACK;
	private static final Color FLAT_COLOR = new Color(67, 150, 95);
	private static final Color MODERATE_COLOR = new Color(206, 146, 70);
	private static final Color STEEP_COLOR = new Color(190, 79, 79);
	private static final Color MARKER_COLOR = new Color(240, 240, 240);

	/** The Vehicle instance. */
	private Vehicle vehicle;
	
	/**
	 * Constructor
	 *
	 * @param vehicle the vehicle to track
	 */
	public TerrainDisplayPanel(Vehicle vehicle) {
		// Use WebPanel constructor
		super();

		// Initialize data members
		this.vehicle = vehicle;

		// Set preferred component size.
		var panelSize = new Dimension(PANEL_WIDTH, PANEL_HEIGHT);
		setPreferredSize(panelSize);
		setMinimumSize(panelSize);
		
		// Add border
		setBorder(new LineBorder(BORDER_COLOR));

		// Set panel to be opaque.
		setOpaque(true);

		// Set background to black
		setBackground(PANEL_BACKGROUND);
	}

	/**
	 * Update this panel.
	 */
	public void update() {
		repaint();
	}

	/**
	 * Override paintComponent method
	 * 
	 * @param g graphics context
	 */
	@Override
	protected void paintComponent(Graphics g) {

		super.paintComponent(g);

		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		// Get component height and width
		int height = getHeight();
		int width = getWidth();
		int centerX = width / 2;
		int centerY = (height - 10) / 2;

		// Find terrain grade.
		double terrainGrade = 0D;
		if (vehicle != null && vehicle.getPrimaryStatus() == StatusType.MOVING)
			terrainGrade = vehicle.getTerrainGrade();
		double gradeDegrees = Math.toDegrees(terrainGrade);

		// Determine y difference
		int opp = (int) Math.round(75D * Math.sin(terrainGrade));

		// Set polygon coordinates
		int[] xPoints = { 0, 0, width - 1, width - 1, 0 };
		int[] yPoints = { height - 1, centerY + opp, centerY - opp, height - 1, height - 1 };
		Polygon terrainShape = new Polygon(xPoints, yPoints, 5);

		// Draw terrain fill with grade-severity color.
		double absGrade = Math.abs(gradeDegrees);
		Color terrainColor = (absGrade < 5D) ? FLAT_COLOR
				: (absGrade < 15D ? MODERATE_COLOR : STEEP_COLOR);
		g2.setColor(terrainColor);
		g2.fillPolygon(terrainShape);

		// Draw horizon line.
		g2.setColor(MARKER_COLOR);
		g2.drawLine(0, centerY, width - 1, centerY);

		// Draw direction arrow
		int arrowCenterY = centerY - (height / 4);
		g2.setColor(MARKER_COLOR);
		g2.drawLine(centerX - 10, arrowCenterY, centerX + 10, arrowCenterY);
		g2.drawLine(centerX + 10, arrowCenterY, centerX + 5, arrowCenterY + 5);
		g2.drawLine(centerX + 10, arrowCenterY, centerX + 5, arrowCenterY - 5);

		// Draw current grade label.
		String gradeText = String.format(Locale.US, "%+.1f\u00B0", gradeDegrees);
		g2.setFont(StyleManager.getSmallLabelFont());
		g2.drawString(gradeText, 6, height - 3);

		g2.dispose();
	}

	public void destroy() {
		vehicle = null;
	}
}
