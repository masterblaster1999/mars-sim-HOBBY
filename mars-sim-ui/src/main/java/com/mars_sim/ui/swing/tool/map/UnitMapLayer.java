/*
 * Mars Simulation Project
 * UnitMapLayer.java
 * @date 2023-04-29
 * @author Scott Davis
 */
package com.mars_sim.ui.swing.tool.map;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.Icon;

import com.mars_sim.core.Unit;
import com.mars_sim.core.UnitManager;
import com.mars_sim.core.map.MapMetaData;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.vehicle.Vehicle;
import com.mars_sim.ui.swing.ImageLoader;
import com.mars_sim.ui.swing.displayinfo.EntityDisplayInfo;
import com.mars_sim.ui.swing.displayinfo.EntityDisplayInfoFactory;
import com.mars_sim.ui.swing.displayinfo.MapEntityDisplayInfo;

/**
 * The UnitMapLayer is an abstract graphics layer to display units.
 */
public class UnitMapLayer implements FilteredMapLayer {
	/**
	 * Is a clickable hotspot for a Unit on the surface
	 */
	private class UnitHotspot extends MapHotspot {

		private Unit target;

		protected UnitHotspot(IntPoint center, Unit target) {
			super(center, 5);
			this.target = target;
		}

		/**
		 * Delegate to the desktop to display the unit window
		 */
		@Override
		public void clicked() {
			displayComponent.getDesktop().showDetails(target);
		}
	}

	private static final int LABEL_HORIZONTAL_OFFSET = 2;
	private static final String LABEL_FILTER = "label";
	private static final Color LABEL_SHADOW_COLOR = new Color(0, 0, 0, 120);
	private static final int MAX_LABEL_SPRITES = Math.max(128,
			Integer.getInteger("mars.sim.map.unit.label.cache.max", 512));

	private record LabelSpriteKey(String text, Font font, int argb) {
	}

	private record LabelSprite(BufferedImage image, int ascent) {
	}

	// Domain data
	private boolean blinkFlag = false;
	private long blinkTime = 0L;
	private Collection<Settlement> unitsToDisplay;
	private UnitManager unitManager;
	private MapPanel displayComponent;
	private boolean displayLabel = true;
	private Icon labelIcon = ImageLoader.getIconByName("map/text_small");
	private final Map<LabelSpriteKey, LabelSprite> labelSpriteCache = new LinkedHashMap<>(256, .75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<LabelSpriteKey, LabelSprite> eldest) {
			return size() > MAX_LABEL_SPRITES;
		}
	};
	private final Map<Icon, BufferedImage> iconSpriteCache = new IdentityHashMap<>();

	public UnitMapLayer(MapPanel panel) {
		unitManager = panel.getDesktop().getSimulation().getUnitManager();
		displayComponent = panel;
	}

	/**
	 * Gets the blink flag.
	 * 
	 * @return blink flag
	 */
	protected boolean getBlinkFlag() {
		return blinkFlag;
	}

	/**
	 * Sets the units to display in this layer.
	 * 
	 * @param unitsToDisplay collection of units to display.
	 */
	public void setUnitsToDisplay(Collection<Settlement> unitsToDisplay) {
		this.unitsToDisplay = unitsToDisplay;
	}

	/**
	 * Displays the layer on the map image.
	 * 
	 * @param mapCenter the location of the center of the map.
	 * @param mapType   the type of map.
	 * @param g2d         graphics context of the map display.
	 */
	@Override
	public List<MapHotspot> displayLayer(Coordinates mapCenter, MapDisplay baseMap, Graphics2D g2d, Dimension d,
			boolean collectHotspots) {	
		List<MapHotspot> hotspots = (collectHotspots ? new ArrayList<>() : Collections.emptyList());
		MapMetaData mapType = baseMap.getMapMetaData();
		double halfAngle = baseMap.getHalfAngle();
		int width = d.width;
		int height = d.height;
		
		Collection<Settlement> settlements = unitsToDisplay;
		Collection<Vehicle> vehicles = null;
				
		if (settlements == null) {
			settlements = unitManager.getSettlements();
			vehicles = unitManager.getVehicles();
		}

		// Display Settlements first
		settlements.forEach(s -> renderUnit(s, s.getCoordinates(), mapCenter, baseMap, g2d, d,
				mapType, halfAngle, width, height, hotspots, collectHotspots));

		if (vehicles != null) {
			for(var v : vehicles) {
				if (v.isOutsideOnMarsMission()) {
					renderUnit(v, v.getCoordinates(), mapCenter, baseMap, g2d, d,
							mapType, halfAngle, width, height, hotspots, collectHotspots);
				}
			}
		}

		long currentTime = System.currentTimeMillis();
		if ((currentTime - blinkTime) > 1000L) {
			blinkFlag = !blinkFlag;
			blinkTime = currentTime;
		}

		return hotspots;
	}

	/**
	 * Render a unit in the layer if it is within the range` of the map center
	 * @param unit
	 * @param unitPosn
	 * @param mapCenter
	 * @param baseMap
	 * @param g
	 * @param hotspots 
	 */
	private void renderUnit(Unit unit, Coordinates unitPosn, Coordinates mapCenter, MapDisplay baseMap, Graphics2D g,
							Dimension displaySize,
							MapMetaData mapType, double halfAngle, int width, int height,
							List<MapHotspot> hotspots, boolean collectHotspots) {

		if ((mapCenter == null) || (unitPosn == null) || (mapCenter.getAngle(unitPosn) >= halfAngle)) {
			return;
		}

		EntityDisplayInfo i = EntityDisplayInfoFactory.getDisplayInfo(unit);
		if (i instanceof MapEntityDisplayInfo mui && mui.isMapDisplayed(unit)) {
			IntPoint locn = MapUtils.getRectPosition(unitPosn, mapCenter, baseMap, displaySize);
			int x = locn.getiX();
			int y = locn.getiY();
			if ((x < 0) || (y < 0) || (x >= width) || (y >= height)) {
				return;
			}

			var hs = displayUnit(unit, mui, locn, mapType, g, collectHotspots);
			if (collectHotspots && (hs != null)) {
				hotspots.add(hs);
			}
		}
	}

	/**
	 * Displays a unit on the map.
	 * 
 	 * @param unit      the unit to display.
	 * @param info		details how to render unit
	 * @param location  Lociation on the map of this unit
	 * @param baseMap   the type of map.
	 * @param g         the graphics context.
	 */
	private MapHotspot displayUnit(Unit unit, MapEntityDisplayInfo displayInfo, IntPoint location,
							MapMetaData mapType, Graphics2D g, boolean collectHotspots) {


		if (!(displayInfo.isMapBlink(unit) && getBlinkFlag())) {
			Icon displayIcon = displayInfo.getMapIcon(unit, mapType);	
			if (displayIcon == null) {
				return null;
			}

			int locX = location.getiX() - (displayIcon.getIconWidth() / 2);
			int locY =  location.getiY() - (displayIcon.getIconHeight() / 2);
			drawIconSprite(displayIcon, g, locX, locY);

			//Draw label
			if (displayLabel) {
				Color labelColor = displayInfo.getMapLabelColor(mapType);
				Font labelFont = displayInfo.getMapLabelFont();
				int labelX = locX + displayIcon.getIconWidth() + LABEL_HORIZONTAL_OFFSET;
				int baselineY = locY + (displayIcon.getIconHeight() / 2);
				var labelSprite = getLabelSprite(unit.getName(), labelFont, labelColor);
				g.drawImage(labelSprite.image(), labelX, baselineY - labelSprite.ascent(), null);
			}

			return (collectHotspots ? new UnitHotspot(location, unit) : null);
		}

		return null;
	}

	@Override
	public List<MapFilter> getFilterDetails() {
		List<MapFilter> filters = new ArrayList<>();
		filters.add(new MapFilter(LABEL_FILTER, "Labels", labelIcon));
		return filters;
	}

	@Override
	public void displayFilter(String name, boolean display) {
		if (name.equals(LABEL_FILTER)) {
			displayLabel = display;
		}
	}

	@Override
	public boolean isFilterActive(String filterName) {
		return (LABEL_FILTER.equals(filterName) && displayLabel);
	}

	private FontMetrics getFontMetrics(Font font) {
		return displayComponent.getFontMetrics(font);
	}

	private LabelSprite getLabelSprite(String text, Font font, Color color) {
		var key = new LabelSpriteKey(text, font, color.getRGB());
		synchronized (labelSpriteCache) {
			var cached = labelSpriteCache.get(key);
			if (cached != null) {
				return cached;
			}

			FontMetrics metrics = getFontMetrics(font);
			int width = Math.max(1, metrics.stringWidth(text) + 3);
			int height = Math.max(1, metrics.getHeight() + 1);

			BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D spriteGraphics = image.createGraphics();
			try {
				RenderProfile.apply(spriteGraphics, RenderProfile.Profile.TEXT_SPRITE);
				spriteGraphics.setFont(font);
				spriteGraphics.setColor(LABEL_SHADOW_COLOR);
				spriteGraphics.drawString(text, 1, metrics.getAscent() + 1);
				spriteGraphics.setColor(color);
				spriteGraphics.drawString(text, 0, metrics.getAscent());
			}
			finally {
				spriteGraphics.dispose();
			}

			LabelSprite sprite = new LabelSprite(image, metrics.getAscent());
			labelSpriteCache.put(key, sprite);
			return sprite;
		}
	}

	private void drawIconSprite(Icon icon, Graphics2D g2d, int x, int y) {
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
		g2d.drawImage(sprite, x, y, null);
	}
}
