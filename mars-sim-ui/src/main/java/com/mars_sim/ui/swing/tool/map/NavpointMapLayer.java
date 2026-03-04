/*
 * Mars Simulation Project
 * NavpointMapLayer.java
 * @date 2023-04-29
 * @author Scott Davis
 */
package com.mars_sim.ui.swing.tool.map;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;

import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.person.ai.mission.Mission;
import com.mars_sim.core.person.ai.mission.MissionManager;
import com.mars_sim.core.person.ai.mission.NavPoint;
import com.mars_sim.core.person.ai.mission.VehicleMission;
import com.mars_sim.ui.swing.ImageLoader;

/**
 * The NavpointMapLayer is a graphics layer to display mission navpoints.
 */
public class NavpointMapLayer implements MapLayer {
	private class NavpointHotspot extends MapHotspot {

		private Mission parent;
		private NavPoint point;

		protected NavpointHotspot(IntPoint center, Mission parent, NavPoint point) {
			super(center, 5);
			this.parent = parent;
			this.point = point;
		}

		/**
		 * Create a structured text summary for a tooltip of the Mission navpoint
		 */
		@Override
		public String getTooltipText() {
			return "<html>Mission: " + parent.getName()
					+ "<br>Nav Point: " + point.getDescription()
					+ "</html>";
		}	
	}

	// Static members
	private static final String BLUE_ICON_NAME = "map/flag_blue";
	private static final String WHITE_ICON_NAME = "map/flag_white";
	private static final String GREEN_ICON_NAME = "map/flag_green";
	
	// Domain members
	private static final int MAP_X_OFFSET = 5;
	private static final int MAP_Y_OFFSET = 5;
	
	private Component displayComponent;
	
	private Icon navpointIconColor;
	private Icon navpointIconWhite;
	private Icon navpointIconSelected;
	
	private Mission singleMission;
	private NavPoint selectedNavpoint;
	private MissionManager missionManager;
	private final Map<Icon, BufferedImage> iconSpriteCache = new IdentityHashMap<>();

	/**
	 * Constructor
	 * 
	 * @param parent the display component.
	 */
	public NavpointMapLayer(MapPanel parent) {

		// Initialize domain data.
		this.displayComponent = parent;

		missionManager = parent.getDesktop().getSimulation().getMissionManager();
		
		navpointIconColor = ImageLoader.getIconByName(BLUE_ICON_NAME);
		navpointIconWhite = ImageLoader.getIconByName(WHITE_ICON_NAME);
		navpointIconSelected = ImageLoader.getIconByName(GREEN_ICON_NAME);
	}

	/**
	 * Sets the single mission to display navpoints for. Set to null to display all
	 * mission navpoints.
	 * 
	 * @param singleMission the mission to display navpoints for.
	 */
	public void setSingleMission(Mission singleMission) {
		this.singleMission = singleMission;
	}

	/**
	 * Sets a navpoint to be selected and displayed differently than the others.
	 * 
	 * @param selectedNavpoint the selected navpoint.
	 */
	public void setSelectedNavpoint(NavPoint selectedNavpoint) {
		this.selectedNavpoint = selectedNavpoint;
	}

	/**
	 * Displays the layer on the map image.
	 * 
	 * @param mapCenter the location of the center of the map.
	 * @param mapType   the type of map.
	 * @param g         graphics context of the map display.
	 */
	@Override
	public List<MapHotspot> displayLayer(Coordinates mapCenter, MapDisplay baseMap, Graphics2D g, Dimension d,
			boolean collectHotspots) {
		List<MapHotspot> results = (collectHotspots ? new ArrayList<>() : Collections.emptyList());
		double halfAngle = baseMap.getHalfAngle();
		boolean isColourful = baseMap.getMapMetaData().isColourful();
		int width = d.width;
		int height = d.height;

		if (singleMission != null) {
			if (singleMission instanceof VehicleMission vm) {
				displayMission(vm, mapCenter, baseMap, g, d, width, height, halfAngle, isColourful,
						results, collectHotspots);
			}
		} else {
			for (Mission mission : missionManager.getMissions()) {
				if (mission instanceof VehicleMission vm) {
					displayMission(vm, mapCenter, baseMap, g, d, width, height, halfAngle, isColourful,
							results, collectHotspots);
				}
			}
		}

		return results;
	}

	/**
	 * Displays the navpoints in a travel mission.
	 * 
	 * @param mission   the travel mission to display.
	 * @param mapCenter the location of the center of the map.
	 * @param baseMap   the type of map.
	 * @param g         graphics context of the map display.
	 */
	private void displayMission(VehicleMission mission, Coordinates mapCenter, MapDisplay baseMap, Graphics g,
			Dimension displaySize,
			int width, int height, double halfAngle, boolean isColourful,
			List<MapHotspot> results, boolean collectHotspots) {
		for (NavPoint np : mission.getNavpoints()) {
			var hotspot = displayNavpoint(mission, np, mapCenter, baseMap, g, displaySize, width, height,
					halfAngle, isColourful, collectHotspots);
			if (collectHotspots && (hotspot != null)) {
				results.add(hotspot);
			}
		}
	}

	/**
	 * Displays a navpoint.
	 *
	 * @param mission   The Mission of the nav point
	 * @param navpoint  the navpoint to display.
	 * @param mapCenter the location of the center of the map.
	 * @param baseMap   the type of map.
	 * @param g         graphics context of the map display.
	 * @return 
	 */
	private NavpointHotspot displayNavpoint(Mission mission, NavPoint navpoint, Coordinates mapCenter, MapDisplay baseMap,
					Graphics g, Dimension displaySize, int width, int height, double halfAngle, boolean isColourful,
					boolean collectHotspots) {

		if (mapCenter.getAngle(navpoint.getLocation()) < halfAngle) {
			
			// Chose a navpoint icon based on the map type.
			Icon navIcon = null;
			if (navpoint == selectedNavpoint)
				navIcon = navpointIconSelected;
			else if (isColourful)
				navIcon = navpointIconWhite;
			else
				navIcon = navpointIconColor;

			// Determine the draw location for the icon.
			IntPoint location = MapUtils.getRectPosition(navpoint.getLocation(), mapCenter, baseMap, displaySize);
			if ((location.getiX() < 0) || (location.getiY() < 0)
					|| (location.getiX() >= width) || (location.getiY() >= height)) {
				return null;
			}
			int drawX = location.getiX() + MAP_X_OFFSET;
			int drawY = location.getiY() + MAP_Y_OFFSET - navIcon.getIconHeight();
			drawIconSprite(navIcon, g, drawX, drawY);

			return (collectHotspots ? new NavpointHotspot(location, mission, navpoint) : null);
		}

		return null;
	}

	private void drawIconSprite(Icon icon, Graphics g, int x, int y) {
		BufferedImage sprite = iconSpriteCache.get(icon);
		if (sprite == null) {
			int width = Math.max(1, icon.getIconWidth());
			int height = Math.max(1, icon.getIconHeight());
			sprite = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D iconGraphics = sprite.createGraphics();
			try {
				icon.paintIcon(displayComponent, iconGraphics, 0, 0);
			}
			finally {
				iconGraphics.dispose();
			}
			iconSpriteCache.put(icon, sprite);
		}
		g.drawImage(sprite, x, y, null);
	}
}
