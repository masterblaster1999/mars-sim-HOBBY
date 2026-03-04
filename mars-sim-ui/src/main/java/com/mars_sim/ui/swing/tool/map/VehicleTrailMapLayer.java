/*
 * Mars Simulation Project
 * VehicleTrailMapLayer.java
 * @date 2022-07-31
 * @author Scott Davis
 */

package com.mars_sim.ui.swing.tool.map;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import com.mars_sim.core.UnitManager;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.vehicle.Vehicle;

/**
 * The VehicleTrailMapLayer is a graphics layer to display vehicle trails.
 */
public class VehicleTrailMapLayer implements MapLayer {
	private static final Color TRAIL_COLOR_MONO = new Color(0, 96, 0);

	// Data members
	private Vehicle singleVehicle;

	private UnitManager unitManager;

	public VehicleTrailMapLayer(MapPanel parent) {
		unitManager = parent.getDesktop().getSimulation().getUnitManager();
	}

	/**
	 * Sets the single vehicle trail to display. Set to null if display all vehicle
	 * trails.
	 * 
	 * @param singleVehicle the vehicle to display trail.
	 */
	public void setSingleVehicle(Vehicle singleVehicle) {
		this.singleVehicle = singleVehicle;
	}

	/**
	 * Displays the layer on the map image.
	 * 
	 * @param mapCenter the location of the center of the map.
	 * @param baseMap   the type of map.
	 * @param g         graphics context of the map display.
	 */
	@Override
	public List<MapHotspot> displayLayer(Coordinates mapCenter, MapDisplay baseMap, Graphics2D g, Dimension d,
			boolean collectHotspots) {
		double halfAngle = baseMap.getHalfAngle();
		int width = d.width;
		int height = d.height;

		// Set trail color
		g.setColor((baseMap.getMapMetaData().isColourful() ? Color.BLACK : TRAIL_COLOR_MONO));

		// Draw trail
		if (singleVehicle != null)
			displayTrail(singleVehicle, mapCenter, baseMap, g, d, halfAngle, width, height);
		else {
			for(var v : unitManager.getVehicles()) {
				displayTrail(v, mapCenter, baseMap, g, d, halfAngle, width, height);
			}
		}

		return Collections.emptyList();
	}

	/**
	 * Displays the trail behind a vehicle.
	 * 
	 * @param vehicle   the vehicle to display.
	 * @param mapCenter the location of the center of the map.
	 * @param baseMap   the type of map.
	 * @param g         the graphics context.
	 */
	private void displayTrail(Vehicle vehicle, Coordinates mapCenter, MapDisplay baseMap, Graphics g,
			Dimension displaySize, double halfAngle, int width, int height) {

		Collection<Coordinates> trail = vehicle.getTrail();
		if (trail.isEmpty()) {
			return;
		}

		// Draw trail.
		IntPoint oldpt = null;
		boolean oldVisible = false;
		if (trail instanceof List<?> trailList) {
			int trailSize = trailList.size();
			for (int i = 0; i < trailSize; i++) {
				Object entry = trailList.get(i);
				if (entry instanceof Coordinates c) {
					oldpt = drawTrailSegment(c, oldpt, oldVisible, mapCenter, baseMap, g, displaySize, halfAngle, width,
							height);
					oldVisible = ((oldpt != null) && (oldpt.getiX() >= 0) && (oldpt.getiY() >= 0)
							&& (oldpt.getiX() < width) && (oldpt.getiY() < height));
				}
			}
			return;
		}

		for (Coordinates c : trail) {
			oldpt = drawTrailSegment(c, oldpt, oldVisible, mapCenter, baseMap, g, displaySize, halfAngle, width, height);
			oldVisible = ((oldpt != null) && (oldpt.getiX() >= 0) && (oldpt.getiY() >= 0)
					&& (oldpt.getiX() < width) && (oldpt.getiY() < height));
		}
	}

	private IntPoint drawTrailSegment(Coordinates c, IntPoint oldpt, boolean oldVisible, Coordinates mapCenter,
			MapDisplay baseMap, Graphics g, Dimension displaySize, double halfAngle, int width, int height) {
		if ((c != null) && (mapCenter.getAngle(c) < halfAngle)) {
			IntPoint pt = MapUtils.getRectPosition(c, mapCenter, baseMap, displaySize);
			int x = pt.getiX();
			int y = pt.getiY();
			boolean visible = (x >= 0) && (y >= 0) && (x < width) && (y < height);

			if (oldpt == null) {
				if (visible) {
					g.drawRect(x, y, 1, 1);
				}
			}
			else if (!pt.equals(oldpt) && (visible || oldVisible)) {
				g.drawLine(oldpt.getiX(), oldpt.getiY(), x, y);
			}

			return pt;
		}

		return oldpt;
	}
}
