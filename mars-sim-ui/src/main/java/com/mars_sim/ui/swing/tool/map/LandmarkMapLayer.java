/*
 * Mars Simulation Project
 * LandmarkMapLayer.java
 * @date 2023-04-29
 * @author Scott Davis
 */
package com.mars_sim.ui.swing.tool.map;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mars_sim.core.environment.Landmark;
import com.mars_sim.core.environment.LandmarkType;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.map.location.SurfaceManager;

/**
 * The LandmarkMapLayer is a graphics layer to display landmarks.
 */
public class LandmarkMapLayer extends SurfaceFeatureLayer<Landmark> 
	implements FilteredMapLayer {
		
	private class LandmarkHotspot extends MapHotspot {

		private Landmark site;

		protected LandmarkHotspot(IntPoint center, Landmark site) {
			super(center, 5);
			this.site = site;
		}

		/**
		 * Create a structured text summary for a tooltip of the Landmark
		 */
		@Override
		public String getTooltipText() {
			String tooltip = "<html>Name: " + site.getName()
					+ "<br>Origin: " + site.getOrigin()
					+ "<br>Type: " + site.getType().getName();
			var desc = site.getDescription();
			if (desc != null) {
				tooltip += "<br>Desc: " + desc;
			}
			tooltip += "</html>";
			return tooltip;
		}	
	}
	
	/** Label font for landmarks. */
	private static final Font OTHERS_LABEL_FONT = new Font("Monospaced", Font.PLAIN, 18);
	private static final Color OTHERS_MONO = new Color(95, 60, 60);
	private static final Color OTHERS_COLOR = new Color(230, 186, 186);
	private static final Color LABEL_SHADOW_COLOR = new Color(0, 0, 0, 120);
	private static final int LABEL_HORIZONTAL_OFFSET = 2;
	private static final int CIRCLE_DIAMETER = 4;

	/** Label font for artificial object. */
	private static final Font AO_LABEL_FONT = new Font("Dialog", Font.ITALIC, 10);
	private static final Color AO_MONO = new Color(173, 173, 173);
	private static final Color AO_COLOR = new Color(127, 127, 255);
	private static final int AO_LABEL_HORIZONTAL_OFFSET = 1;
	private static final int AO_CIRCLE_DIAMETER = 4;
	private static final int LANDMARK_TYPE_COUNT = LandmarkType.values().length;
	private static final int MAX_LABEL_SPRITES = Math.max(128,
			Integer.getInteger("mars.sim.map.landmark.label.cache.max", 640));
	private static final int MAX_MARKER_SPRITES = Math.max(16,
			Integer.getInteger("mars.sim.map.landmark.marker.cache.max", 32));

	private record LabelSpriteKey(String text, Font font, int argb) {
	}

	private record LabelSprite(BufferedImage image, int ascent) {
	}

	private record MarkerSpriteKey(int diameter, int argb) {
	}

	private Set<String> displayed = new HashSet<>();
	private SurfaceManager<Landmark> landmarks;
	private MapPanel displayComponent;
	private final Map<LabelSpriteKey, LabelSprite> labelSpriteCache = new LinkedHashMap<>(256, .75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<LabelSpriteKey, LabelSprite> eldest) {
			return size() > MAX_LABEL_SPRITES;
		}
	};
	private final Map<MarkerSpriteKey, BufferedImage> markerSpriteCache = new LinkedHashMap<>(32, .75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<MarkerSpriteKey, BufferedImage> eldest) {
			return size() > MAX_MARKER_SPRITES;
		}
	};

	/**
	 * Create a landmark layer for a Map Panel
	 * @param panel
	 */
	public LandmarkMapLayer(MapPanel panel) {
		super("Landmark Layer");
		landmarks = panel.getDesktop().getSimulation().getConfig()
							.getLandmarkConfiguration().getLandmarks();
		displayComponent = panel;

		// By default everything
		for(var l : LandmarkType.values()) {
			displayed.add(l.name());
		}
	}

    /**
     * Return a list of landmarks that are within the focus specified
     * @param center Center of the viewpoint
     * @param arcAngle Angle of the viewpoint
     * @return
     */
	@Override
    protected List<Landmark> getFeatures(Coordinates center, double arcAngle) {
		List<Landmark> features = landmarks.getFeatures(center, arcAngle);
		if (displayed.size() == LANDMARK_TYPE_COUNT) {
			return features;
		}

		List<Landmark> filtered = new ArrayList<>(features.size());
		for (var landmark : features) {
			if (displayed.contains(landmark.getType().name())) {
				filtered.add(landmark);
			}
		}
		return filtered;
	}

    /**
     * Setup the graphic context to draw this landmarks to control the font rendering.
     * @param g2d
     */
	@Override
    protected void prepareGraphics(Graphics2D g2d) {
		RenderProfile.apply(g2d, RenderProfile.Profile.OVERLAY_QUALITY);
	}

	/**
     * Display a feature on the map using a Graphic at a particular point.
     * @param f Feature to display
     * @param location Locatino on the Graphic
     * @param g2d Graphic for drawing
	 * @param isColourful Is the destination a colourful map
     */
	@Override
    protected MapHotspot displayFeature(Landmark landmark, IntPoint location, Graphics2D g2d,
								boolean isColourful, boolean collectHotspots) {
		if (!displayed.contains(landmark.getType().name())) {
			return null;
		}

		int locLabelX = 0;
		int locLabelY = 0;

		Font labelFont;
		int circleDim;
		Color circleColour;
		if (landmark.getType() == LandmarkType.AO) {
			// Find location to display label.
			locLabelX = location.getiX() + (AO_CIRCLE_DIAMETER / 2) + AO_LABEL_HORIZONTAL_OFFSET;
			locLabelY = location.getiY() +  AO_CIRCLE_DIAMETER;
			
			circleDim = AO_CIRCLE_DIAMETER;
			labelFont = AO_LABEL_FONT;
			circleColour = (isColourful ? AO_COLOR : AO_MONO);
		}
		else {

			// Find location to display label.
			locLabelX = location.getiX() + (CIRCLE_DIAMETER / 2) + LABEL_HORIZONTAL_OFFSET;
			locLabelY = location.getiY() - (CIRCLE_DIAMETER / 2) - LABEL_HORIZONTAL_OFFSET;

			labelFont = OTHERS_LABEL_FONT;
			circleColour = (isColourful ? OTHERS_COLOR : OTHERS_MONO);
			circleDim = CIRCLE_DIAMETER;
		}

		// Draw a circle at the location.
		int locX = location.getiX() - (circleDim / 2);
		int locY = location.getiY() - (circleDim / 2);
		var markerSprite = getMarkerSprite(circleDim, circleColour);
		g2d.drawImage(markerSprite, locX, locY, null);
		
		// Draw the landmark name.
		var labelSprite = getLabelSprite(landmark.getName(), labelFont, circleColour);
		g2d.drawImage(labelSprite.image(), locLabelX, locLabelY - labelSprite.ascent(), null);

		return (collectHotspots ? new LandmarkHotspot(location, landmark) : null);
	}

	@Override
	public List<MapFilter> getFilterDetails() {
		List<MapFilter> filters = new ArrayList<>();
		for(var lt : LandmarkType.values()) {
			filters.add(new MapFilter(lt.name(), lt.getName(), 
							ColorLegendFactory.getLegend((lt == LandmarkType.AO ? AO_COLOR : OTHERS_COLOR),
													displayComponent)));
		}

		return filters;
	}

	@Override
	public void displayFilter(String name, boolean display) {
		if (display) {
			displayed.add(name);
		}
		else {
			displayed.remove(name);
		}
	}

	@Override
	public boolean isFilterActive(String filterName) {
		return displayed.contains(filterName);
	}

	private LabelSprite getLabelSprite(String text, Font font, Color color) {
		var key = new LabelSpriteKey(text, font, color.getRGB());
		synchronized (labelSpriteCache) {
			var cached = labelSpriteCache.get(key);
			if (cached != null) {
				return cached;
			}

			FontMetrics metrics = displayComponent.getFontMetrics(font);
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

			LabelSprite created = new LabelSprite(image, metrics.getAscent());
			labelSpriteCache.put(key, created);
			return created;
		}
	}

	private BufferedImage getMarkerSprite(int diameter, Color color) {
		var key = new MarkerSpriteKey(diameter, color.getRGB());
		synchronized (markerSpriteCache) {
			var cached = markerSpriteCache.get(key);
			if (cached != null) {
				return cached;
			}

			BufferedImage image = new BufferedImage(diameter, diameter, BufferedImage.TYPE_INT_ARGB);
			Graphics2D markerGraphics = image.createGraphics();
			try {
				RenderProfile.apply(markerGraphics, RenderProfile.Profile.MARKER_SPRITE);
				markerGraphics.setColor(color);
				markerGraphics.drawOval(0, 0, diameter - 1, diameter - 1);
			}
			finally {
				markerGraphics.dispose();
			}

			markerSpriteCache.put(key, image);
			return image;
		}
	}
}
