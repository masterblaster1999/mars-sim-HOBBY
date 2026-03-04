/*
 * Mars Simulation Project
 * CannedMarsMap.java
 * @date 2024-09-30
 * @author Greg Whelan
 */
package com.mars_sim.ui.swing.tool.map;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.logging.Logger;

import javax.swing.JComponent;

import com.mars_sim.core.data.Range;
import com.mars_sim.core.map.MapData;
import com.mars_sim.core.map.MapMetaData;
import com.mars_sim.core.map.location.Coordinates;

/**
 * The CannedMarsMap class reads in data from files in the map_data jar file in
 * order to generate a map image.
 */
public class CannedMarsMap implements MapDisplay {

	private static final Logger logger = Logger.getLogger(CannedMarsMap.class.getName());

	private static final int VIEW_CACHE_SIZE = 8;
	private static final boolean PROCEDURAL_TERRAIN_ENABLED = Boolean
			.parseBoolean(System.getProperty("mars.sim.map.terrain.procedural", "true"));
	private static final long DEFAULT_WORLD_SEED = 0x4D41525353494D4CL; // "MARSSIML"
	private static final long WORLD_SEED = readWorldSeed();
	private static final int TERRAIN_TILE_SIZE = Math.max(48,
			Integer.getInteger("mars.sim.map.terrain.tile.size", 96));
	private static final int TERRAIN_TILE_CACHE_SIZE = Math.max(64,
			Integer.getInteger("mars.sim.map.terrain.tile.cache", 512));
	private static final long HASH_PHI = 0x9E3779B97F4A7C15L;
	private static final long HASH_THETA = 0xC2B2AE3D27D4EB4FL;
	private static final long HASH_RES = 0x165667B19E3779F9L;
	private static final long HASH_SEED = 0x94D049BB133111EBL;

	private static final class ViewKey {
		private final long phiBits;
		private final long thetaBits;
		private final long rhoBits;
		private final int width;
		private final int height;

		private ViewKey(Coordinates center, double rho, Dimension d) {
			this.phiBits = Double.doubleToLongBits(center.getPhi());
			this.thetaBits = Double.doubleToLongBits(center.getTheta());
			this.rhoBits = Double.doubleToLongBits(rho);
			this.width = (int) d.getWidth();
			this.height = (int) d.getHeight();
		}

		private static ViewKey of(Coordinates center, double rho, Dimension d) {
			return new ViewKey(center, rho, d);
		}

		@Override
		public int hashCode() {
			return Objects.hash(phiBits, thetaBits, rhoBits, width, height);
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			if (!(obj instanceof ViewKey other)) {
				return false;
			}
			return (phiBits == other.phiBits)
					&& (thetaBits == other.thetaBits)
					&& (rhoBits == other.rhoBits)
					&& (width == other.width)
					&& (height == other.height);
		}
	}

	private static final class TerrainTileKey {
		private final int resolution;
		private final int latBucket;
		private final int lonBucket;
		private final long seed;
		private final boolean colourful;
		private final double noisePhaseX;
		private final double noisePhaseY;

		private TerrainTileKey(int resolution, int latBucket, int lonBucket, long seed, boolean colourful, double noisePhaseX,
				double noisePhaseY) {
			this.resolution = resolution;
			this.latBucket = latBucket;
			this.lonBucket = lonBucket;
			this.seed = seed;
			this.colourful = colourful;
			this.noisePhaseX = noisePhaseX;
			this.noisePhaseY = noisePhaseY;
		}

		private static TerrainTileKey of(Coordinates coords, int resolution, long worldSeed, boolean colourful) {
			double latDeg = Math.toDegrees((Math.PI / 2D) - coords.getPhi());
			double lonDeg = normalizeLongitudeDegrees(Math.toDegrees(coords.getTheta()));
			double bucketDegrees = bucketDegreesForResolution(resolution);
			int latBucket = (int) Math.floor((latDeg + 90D) / bucketDegrees);
			int lonBucket = (int) Math.floor(lonDeg / bucketDegrees);
			double bucketLonStart = lonBucket * bucketDegrees;
			double bucketLatStart = (latBucket * bucketDegrees) - 90D;
			double noisePhaseX = normalizeNoisePhase(((lonDeg - bucketLonStart) / bucketDegrees) * TERRAIN_TILE_SIZE);
			double noisePhaseY = normalizeNoisePhase(((latDeg - bucketLatStart) / bucketDegrees) * TERRAIN_TILE_SIZE);
			return new TerrainTileKey(resolution, latBucket, lonBucket, worldSeed, colourful,
					noisePhaseX, noisePhaseY);
		}

		@Override
		public int hashCode() {
			return Objects.hash(resolution, latBucket, lonBucket, seed, colourful, noisePhaseX, noisePhaseY);
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj) {
				return true;
			}
			if (!(obj instanceof TerrainTileKey other)) {
				return false;
			}
			return (resolution == other.resolution)
					&& (latBucket == other.latBucket)
					&& (lonBucket == other.lonBucket)
					&& (seed == other.seed)
					&& (colourful == other.colourful)
					&& (noisePhaseX == other.noisePhaseX)
					&& (noisePhaseY == other.noisePhaseY);
		}
	}

	// Data members
	private Image mapImage = null;
	
	private MapData mapData;

	private double lastRHO;

	@SuppressWarnings("unused")
	private Coordinates lastCenter;

	@SuppressWarnings("unused")
	private Dimension lastSize;
	private ViewKey lastViewKey;
	private final Map<ViewKey, Image> viewCache;
	private final Map<TerrainTileKey, BufferedImage> terrainTileCache;

	/**
	 * Constructor.
	 * 
	 * @param displayArea the component display area.
	 * @param type The type name
	 * @param mapData     the map data.
	 */
	protected CannedMarsMap(JComponent displayArea, MapData mapData) {
		this.mapData = mapData;
		this.viewCache = new LinkedHashMap<>(16, 0.75F, true) {
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<ViewKey, Image> eldest) {
				if (size() > VIEW_CACHE_SIZE) {
					Image oldImage = eldest.getValue();
					if ((oldImage != null) && (oldImage != mapImage)) {
						oldImage.flush();
					}
					return true;
				}
				return false;
			}
		};
		this.terrainTileCache = new LinkedHashMap<>(128, 0.75F, true) {
			private static final long serialVersionUID = 1L;

			@Override
			protected boolean removeEldestEntry(Map.Entry<TerrainTileKey, BufferedImage> eldest) {
				if (size() > TERRAIN_TILE_CACHE_SIZE) {
					BufferedImage image = eldest.getValue();
					if (image != null) {
						image.flush();
					}
					return true;
				}
				return false;
			}
		};
		if (PROCEDURAL_TERRAIN_ENABLED) {
			logger.info("Procedural terrain detail enabled with world seed " + WORLD_SEED
					+ " (tile " + TERRAIN_TILE_SIZE + "px, cache " + TERRAIN_TILE_CACHE_SIZE + ").");
		}
	}

	/** 
	 * Gets meta details of the underlying map.
	 */
	@Override
	public MapMetaData getMapMetaData() {
		return mapData.getMetaData();
	}

	/**
	 * Creates a 2D map at a given center point.
	 * 
	 * @param newCenter the new center location
	 */
	@Override
	public void drawMap(Coordinates newCenter, double rho, Dimension d) {	
		ViewKey key = ViewKey.of(newCenter, rho, d);
		Image cachedImage = viewCache.get(key);
		if (cachedImage != null) {
			mapImage = cachedImage;
		}
		else {
			mapImage = mapData.createMapImage(newCenter, (int) d.getWidth(), (int) d.getHeight(), rho);
			if (PROCEDURAL_TERRAIN_ENABLED && (mapImage != null)) {
				mapImage = applyProceduralTerrainDetails(mapImage, newCenter, rho, d);
			}
			if (mapImage != null) {
				viewCache.put(key, mapImage);
			}
		}

		this.lastRHO = rho;
		this.lastCenter = newCenter;
		this.lastSize = d;
		this.lastViewKey = key;
	}

	/**
	 * Gets the constructed map image.
	 * 
	 * @return constructed map image
	 */
	@Override
	public Image getMapImage(Coordinates center, double rho, Dimension size) {
		ViewKey key = ViewKey.of(center, rho, size);
		if (!key.equals(lastViewKey) || (mapImage == null)) {
			// Redraw map
			drawMap(center, rho, size);
		}
		return mapImage;
	}

	@Override
	public Image getMapImage() {
		return mapImage;
	}

	/**
     * Gets the scale of the Mars surface map.
     * 
     * @return
     */
    public double getScale() {
		return lastRHO/mapData.getRhoDefault();
	}
	   
	/**
	 * Gets the rho of the Mars surface map.
	 * 
	 * @return
	 */
	@Override
	public double getRho() {
		return lastRHO;
	}
	
	/**
     * Gets the half angle of the Mars surface map.
     * 
     * @return
     */
	@Override
    public double getHalfAngle() {

    	double ha = Math.sqrt(HALF_MAP_ANGLE / getScale() / (0.25 + mapData.getResolution()));
    	return Math.min(Math.PI, ha);
    }
	
	/**
	 * Gets the height of this map in pixels.
	 * 
	 * @return
	 */
	@Override
    public int getPixelHeight() {
		return mapData.getHeight();
	}

	/**
	 * Gets the width of this map in pixels.
	 * 
	 * @return
	 */
	@Override
    public int getPixelWidth() {
		return mapData.getWidth();
	}
	
	
	/**
	 * Gets the resolution of this map in the map stack
	 * 
	 * @return
	 */
	@Override
    public int getResolution() {
		return mapData.getResolution();
	}

	/**
	 * Prepares map panel for deletion.
	 */
	public void destroy() {
		if (mapImage != null) {
			mapImage.flush();
		}
		for (Image image : viewCache.values()) {
			if ((image != null) && (image != mapImage)) {
				image.flush();
			}
		}
		viewCache.clear();
		for (BufferedImage tile : terrainTileCache.values()) {
			if (tile != null) {
				tile.flush();
			}
		}
		terrainTileCache.clear();
		mapImage = null;
		mapData = null;
		lastViewKey = null;
	}

	@Override
	public Range getRhoRange() {
		return mapData.getRhoRange();
	}

	@Override
	public double getRhoDefault() {
		return mapData.getRhoDefault();
	}

	private Image applyProceduralTerrainDetails(Image baseImage, Coordinates center, double rho, Dimension d) {
		BufferedImage target = asBufferedImage(baseImage, d);
		Graphics2D g2d = target.createGraphics();
		try {
			g2d.setComposite(AlphaComposite.SrcOver.derive(proceduralOverlayOpacity(rho)));

			int width = target.getWidth();
			int height = target.getHeight();
			int halfWidth = width / 2;
			int halfHeight = height / 2;
			boolean colourful = getMapMetaData().isColourful();
			int resolution = mapData.getResolution();

			for (int y = 0; y < height; y += TERRAIN_TILE_SIZE) {
				int tileHeight = Math.min(TERRAIN_TILE_SIZE, height - y);
				for (int x = 0; x < width; x += TERRAIN_TILE_SIZE) {
					int tileWidth = Math.min(TERRAIN_TILE_SIZE, width - x);
					int tileCenterX = x + (tileWidth / 2);
					int tileCenterY = y + (tileHeight / 2);
					Coordinates tileCenter = center.convertRectIntToSpherical(tileCenterX - halfWidth,
							tileCenterY - halfHeight, rho);
					TerrainTileKey tileKey = TerrainTileKey.of(tileCenter, resolution, WORLD_SEED, colourful);
					BufferedImage tile = terrainTileCache.computeIfAbsent(tileKey, this::createTerrainDetailTile);
					g2d.drawImage(tile, x, y, x + tileWidth, y + tileHeight, 0, 0, tileWidth, tileHeight, null);
				}
			}
		}
		finally {
			g2d.dispose();
		}
		return target;
	}

	private BufferedImage createTerrainDetailTile(TerrainTileKey key) {
		BufferedImage tile = new BufferedImage(TERRAIN_TILE_SIZE, TERRAIN_TILE_SIZE, BufferedImage.TYPE_INT_ARGB);
		renderAlbedoNoise(tile, key);

		Graphics2D g2d = tile.createGraphics();
		try {
			renderDuneRipples(g2d, key);
			renderDustStreaks(g2d, key);
			renderMicroCraters(g2d, key);
		}
		finally {
			g2d.dispose();
		}
		return tile;
	}

	private void renderAlbedoNoise(BufferedImage tile, TerrainTileKey key) {
		int[] pixels = ((DataBufferInt) tile.getRaster().getDataBuffer()).getData();
		long phaseSeed = Double.doubleToLongBits(key.noisePhaseX)
				^ Long.rotateLeft(Double.doubleToLongBits(key.noisePhaseY), 17);
		long baseSeed = mix64(key.seed ^ (key.latBucket * HASH_PHI) ^ (key.lonBucket * HASH_THETA)
				^ (key.resolution * HASH_RES));
		double lowFrequency = 0.085D + (key.resolution * 0.013D);
		double highFrequency = lowFrequency * 2.8D;
		double localContrast = 20D + (key.resolution * 2D);
		double noiseXOffset = key.noisePhaseX;
		double noiseYOffset = key.noisePhaseY;

		for (int y = 0; y < TERRAIN_TILE_SIZE; y++) {
			double y1 = (noiseYOffset + y) * lowFrequency;
			double y2 = (noiseYOffset + y) * highFrequency;
			for (int x = 0; x < TERRAIN_TILE_SIZE; x++) {
				double x1 = (noiseXOffset + x) * lowFrequency;
				double x2 = (noiseXOffset + x) * highFrequency;

				double n1 = valueNoise2D(x1, y1, mix64(baseSeed ^ phaseSeed));
				double n2 = valueNoise2D(x2 + 11.7D, y2 - 3.1D, mix64(baseSeed ^ phaseSeed ^ HASH_SEED));
				double signed = ((n1 * 0.72D) + (n2 * 0.28D) - 0.5D) * 2D;
				int alpha = (int) Math.min(34D, Math.abs(signed) * localContrast);
				if (alpha <= 0) {
					continue;
				}

				int rgb = (signed >= 0D) ? 0xFFFFFF : 0x000000;
				pixels[(y * TERRAIN_TILE_SIZE) + x] = (alpha << 24) | rgb;
			}
		}
	}

	private void renderDuneRipples(Graphics2D g2d, TerrainTileKey key) {
		long phaseSeed = Double.doubleToLongBits(key.noisePhaseX)
				^ Long.rotateLeft(Double.doubleToLongBits(key.noisePhaseY), 17);
		long rippleSeed = mix64(key.seed ^ (key.latBucket * 0xA24BAED4963EE407L)
				^ (key.lonBucket * 0x9FB21C651E98DF25L) ^ phaseSeed);
		Random random = new Random(rippleSeed);
		int groups = Math.max(1, 1 + (key.resolution / 2));
		Color rippleColor = key.colourful ? new Color(222, 210, 188, 17) : new Color(236, 236, 236, 14);
		g2d.setColor(rippleColor);

		for (int i = 0; i < groups; i++) {
			double angle = random.nextDouble() * Math.PI;
			int spacing = 5 + random.nextInt(8);
			int phase = random.nextInt(90);
			double wobbleFreq = 0.18D + random.nextDouble() * 0.12D;

			Graphics2D layer = (Graphics2D) g2d.create();
			layer.rotate(angle, TERRAIN_TILE_SIZE / 2D, TERRAIN_TILE_SIZE / 2D);
			layer.setStroke(new BasicStroke(1F));
			for (int y = -TERRAIN_TILE_SIZE; y < TERRAIN_TILE_SIZE * 2; y += spacing) {
				int wobble = (int) Math.round(Math.sin((y + phase) * wobbleFreq) * 1.5D);
				layer.drawLine(-TERRAIN_TILE_SIZE, y + wobble, TERRAIN_TILE_SIZE * 2, y + wobble);
			}
			layer.dispose();
		}
	}

	private void renderDustStreaks(Graphics2D g2d, TerrainTileKey key) {
		long phaseSeed = Double.doubleToLongBits(key.noisePhaseX)
				^ Long.rotateLeft(Double.doubleToLongBits(key.noisePhaseY), 17);
		long streakSeed = mix64(key.seed ^ (key.latBucket * 0xDB4F0B9175AE2165L)
				^ (key.lonBucket * 0xBBE0563303A4615FL) ^ key.resolution ^ phaseSeed);
		Random random = new Random(streakSeed);
		double prevailing = (hashToUnit(streakSeed) * Math.PI) - (Math.PI / 2D);
		int streakCount = 5 + (key.resolution * 2);

		for (int i = 0; i < streakCount; i++) {
			int startX = random.nextInt(TERRAIN_TILE_SIZE);
			int startY = random.nextInt(TERRAIN_TILE_SIZE);
			int length = 16 + random.nextInt(48);
			double angle = prevailing + ((random.nextDouble() - 0.5D) * 0.7D);
			int endX = (int) Math.round(startX + (Math.cos(angle) * length));
			int endY = (int) Math.round(startY + (Math.sin(angle) * length));
			int alpha = 10 + random.nextInt(16);
			Color dust = key.colourful ? new Color(236, 218, 188, alpha) : new Color(240, 240, 240, alpha);

			Graphics2D layer = (Graphics2D) g2d.create();
			layer.setColor(dust);
			layer.setStroke(new BasicStroke(1F + (random.nextFloat() * 1.8F)));
			layer.drawLine(startX, startY, endX, endY);
			layer.dispose();
		}
	}

	private void renderMicroCraters(Graphics2D g2d, TerrainTileKey key) {
		long phaseSeed = Double.doubleToLongBits(key.noisePhaseX)
				^ Long.rotateLeft(Double.doubleToLongBits(key.noisePhaseY), 17);
		long craterSeed = mix64(key.seed ^ (key.latBucket * 0x632BE59BD9B4E019L)
				^ (key.lonBucket * 0x92D78269B9D4D87BL) ^ key.resolution ^ phaseSeed);
		Random random = new Random(craterSeed);
		int craterCount = 8 + (key.resolution * 3);

		for (int i = 0; i < craterCount; i++) {
			int radius = 1 + random.nextInt(2 + Math.max(1, key.resolution));
			int diameter = radius * 2;
			int x = random.nextInt(TERRAIN_TILE_SIZE);
			int y = random.nextInt(TERRAIN_TILE_SIZE);
			int craterAlpha = 12 + random.nextInt(20);
			int rimAlpha = 8 + random.nextInt(12);

			g2d.setColor(new Color(0, 0, 0, craterAlpha));
			g2d.fillOval(x - radius, y - radius, diameter, diameter);
			g2d.setColor(new Color(255, 255, 255, rimAlpha));
			g2d.drawOval(x - radius + 1, y - radius + 1, diameter, diameter);
		}
	}

	private BufferedImage asBufferedImage(Image image, Dimension size) {
		if (image instanceof BufferedImage bi) {
			return bi;
		}
		BufferedImage copy = new BufferedImage((int) size.getWidth(), (int) size.getHeight(),
				BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2d = copy.createGraphics();
		try {
			g2d.drawImage(image, 0, 0, copy.getWidth(), copy.getHeight(), null);
		}
		finally {
			g2d.dispose();
		}
		return copy;
	}

	private static float proceduralOverlayOpacity(double rho) {
		if (rho <= 0D) {
			return 0.26F;
		}
		double zoomFactor = Math.max(0.4D, Math.min(2.5D, rho / 160D));
		double opacity = 0.16D + (Math.log(zoomFactor + 1D) * 0.16D);
		return (float) Math.max(0.16D, Math.min(0.42D, opacity));
	}

	private static double bucketDegreesForResolution(int resolution) {
		return Math.max(0.35D, Math.min(2.4D, 2.2D / (1D + (resolution * 0.55D))));
	}

	private static double normalizeNoisePhase(double value) {
		return normalizePhase(value, TERRAIN_TILE_SIZE);
	}

	private static double normalizePhase(double value, double period) {
		if (period <= 0D) {
			return value;
		}
		double normalized = value % period;
		return (normalized < 0D) ? normalized + period : normalized;
	}

	private static double normalizeLongitudeDegrees(double lonDeg) {
		double normalized = lonDeg % 360D;
		if (normalized < 0D) {
			normalized += 360D;
		}
		return normalized;
	}

	private static long readWorldSeed() {
		String raw = System.getProperty("mars.sim.map.world.seed");
		if ((raw == null) || raw.isBlank()) {
			return DEFAULT_WORLD_SEED;
		}
		try {
			return Long.decode(raw.trim());
		}
		catch (NumberFormatException nfe) {
			logger.warning("Invalid mars.sim.map.world.seed '" + raw + "', using default " + DEFAULT_WORLD_SEED + ".");
			return DEFAULT_WORLD_SEED;
		}
	}

	private static long mix64(long z) {
		z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdl;
		z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53l;
		return z ^ (z >>> 33);
	}

	private static double hashToUnit(long seed) {
		return ((mix64(seed) >>> 11) * 0x1.0p-53);
	}

	private static double valueNoise2D(double x, double y, long seed) {
		long x0 = fastFloor(x);
		long y0 = fastFloor(y);
		long x1 = x0 + 1L;
		long y1 = y0 + 1L;

		double sx = smoothStep(x - x0);
		double sy = smoothStep(y - y0);

		double n00 = hashToUnit(seed ^ (x0 * HASH_PHI) ^ (y0 * HASH_THETA));
		double n10 = hashToUnit(seed ^ (x1 * HASH_PHI) ^ (y0 * HASH_THETA));
		double n01 = hashToUnit(seed ^ (x0 * HASH_PHI) ^ (y1 * HASH_THETA));
		double n11 = hashToUnit(seed ^ (x1 * HASH_PHI) ^ (y1 * HASH_THETA));

		double ix0 = lerp(n00, n10, sx);
		double ix1 = lerp(n01, n11, sx);
		return lerp(ix0, ix1, sy);
	}

	private static long fastFloor(double value) {
		long i = (long) value;
		return (value < i) ? (i - 1L) : i;
	}

	private static double smoothStep(double t) {
		return t * t * (3D - (2D * t));
	}

	private static double lerp(double a, double b, double t) {
		return a + ((b - a) * t);
	}
}
