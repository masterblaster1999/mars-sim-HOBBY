/**
 * Mars Simulation Project
 * DirectionDisplayPanel.java
 * @version 3.2.0 2021-06-20
 * @author Scott Davis
 */

package com.mars_sim.ui.swing.unit_window.vehicle;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Locale;

import javax.swing.JPanel;
import javax.swing.border.LineBorder;

import com.mars_sim.core.map.location.Direction;
import com.mars_sim.core.vehicle.StatusType;
import com.mars_sim.core.vehicle.Vehicle;

/**
 * The DirectionDisplayPanel class displays the compass direction a vehicle is
 * currently traveling.
 */
public class DirectionDisplayPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int PANEL_WIDTH = 52;
	private static final int PANEL_HEIGHT = 58;
	private static final int CIRCLE_DIAMETER = 44;
	private static final int CIRCLE_RADIUS = CIRCLE_DIAMETER / 2;
	private static final int COMPASS_LABEL_RADIUS = CIRCLE_RADIUS - 7;
	private static final int HEADING_AREA_HEIGHT = 12;

	private static final Color BORDER_COLOR = Color.GREEN;
	private static final Color PANEL_BACKGROUND = Color.BLACK;
	private static final Color COMPASS_BACKGROUND = new Color(0, 62, 0);
	private static final Color NEEDLE_COLOR = new Color(255, 85, 85);
	private static final Color NEEDLE_TAIL_COLOR = new Color(120, 180, 120);
	private static final Font COMPASS_FONT = new Font("SansSerif", Font.PLAIN, 9);
	private static final Font HEADING_FONT = new Font("SansSerif", Font.BOLD, 9);

	// Data members
	private Vehicle vehicle;

	/**
	 * Constructor
	 *
	 * @param vehicle the vehicle to track
	 */
	public DirectionDisplayPanel(Vehicle vehicle) {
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
		g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

		// Get component height and width
		int height = getHeight();
		int width = getWidth();
		int centerX = width / 2;
		int centerY = (height - HEADING_AREA_HEIGHT) / 2;

		// Draw dark green background circle
		g2.setColor(COMPASS_BACKGROUND);
		g2.fillOval(centerX - CIRCLE_RADIUS, centerY - CIRCLE_RADIUS, CIRCLE_DIAMETER, CIRCLE_DIAMETER);

		// Draw bright green outer circle
		g2.setColor(BORDER_COLOR);
		g2.drawOval(centerX - CIRCLE_RADIUS, centerY - CIRCLE_RADIUS, CIRCLE_DIAMETER, CIRCLE_DIAMETER);

		// Draw center dot
		g2.fillRect(centerX, centerY, 1, 1);

		// Prepare letter font
		g2.setFont(COMPASS_FONT);
		FontMetrics tempMetrics = getFontMetrics(COMPASS_FONT);
		int fontHeight = tempMetrics.getAscent();

		// Draw 'N'
		int nWidth = tempMetrics.charWidth('N');
		g2.drawString("N", centerX - (nWidth / 2), centerY - COMPASS_LABEL_RADIUS + (fontHeight / 2));

		// Draw 'S'
		int sWidth = tempMetrics.charWidth('S');
		g2.drawString("S", centerX - (sWidth / 2), centerY + COMPASS_LABEL_RADIUS + (fontHeight / 2));

		// Draw 'W'
		int wWidth = tempMetrics.charWidth('W');
		g2.drawString("W", centerX - COMPASS_LABEL_RADIUS - (wWidth / 2), centerY + (fontHeight / 2));

		// Draw 'E'
		int eWidth = tempMetrics.charWidth('E');
		g2.drawString("E", centerX + COMPASS_LABEL_RADIUS - (eWidth / 2), centerY + (fontHeight / 2));

		Direction direction = (vehicle != null) ? vehicle.getDirection() : null;
		boolean moving = vehicle != null && vehicle.getPrimaryStatus() == StatusType.MOVING && direction != null;

		// Draw direction needle if necessary
		if (moving) {
			double hyp = CIRCLE_RADIUS;
			int newX = (int) Math.round(hyp * direction.getSinDirection());
			int newY = -1 * (int) Math.round(hyp * direction.getCosDirection());
			int tailX = (int) Math.round((hyp * 0.45D) * direction.getSinDirection());
			int tailY = -1 * (int) Math.round((hyp * 0.45D) * direction.getCosDirection());

			g2.setColor(NEEDLE_TAIL_COLOR);
			g2.drawLine(centerX, centerY, centerX - tailX, centerY - tailY);

			g2.setColor(NEEDLE_COLOR);
			g2.drawLine(centerX, centerY, centerX + newX, centerY + newY);
		}

		// Draw heading readout.
		String headingText = "---";
		if (moving) {
			int degrees = Math.floorMod((int) Math.round(Math.toDegrees(direction.getDirection())), 360);
			headingText = String.format(Locale.US, "%03d\u00B0", degrees);
		}
		g2.setFont(HEADING_FONT);
		FontMetrics headingMetrics = getFontMetrics(HEADING_FONT);
		int headingWidth = headingMetrics.stringWidth(headingText);
		int headingY = height - 2;
		g2.setColor(BORDER_COLOR);
		g2.drawString(headingText, centerX - (headingWidth / 2), headingY);

		g2.dispose();
	}

	public void destroy() {
		vehicle = null;
	}
}
