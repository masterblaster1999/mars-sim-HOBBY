/*
 * Mars Simulation Project
 * StateReactiveVfxMapLayer.java
 * @date 2026-02-25
 * @author MarsSim
 */
package com.mars_sim.ui.swing.tool.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mars_sim.core.UnitManager;
import com.mars_sim.core.building.Building;
import com.mars_sim.core.building.function.FunctionType;
import com.mars_sim.core.building.utility.power.PowerGrid;
import com.mars_sim.core.building.utility.power.SolarPowerSource;
import com.mars_sim.core.environment.SurfaceFeatures;
import com.mars_sim.core.environment.Weather;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.MasterClock;

/**
 * Draws state-reactive procedural VFX around settlements to communicate local
 * environment and infrastructure stress.
 */
public class StateReactiveVfxMapLayer implements MapLayer {

	private static final long METRIC_REFRESH_MS = 750L;
	private static final int BASE_RADIUS = 10;
	private static final double TWO_PI = Math.PI * 2D;
	private static final long SPLITMIX64_GAMMA = 0x9E3779B97F4A7C15L;
	private static final BasicStroke RAYS_STROKE = new BasicStroke(1.2F);
	private static final int MAX_CIRCLE_SPRITES = Math.max(128,
			Integer.getInteger("mars.sim.map.vfx.circle.cache.max", 384));
	private static final Color[] DUST_COLORS = buildAlphaLut(209, 179, 136);
	private static final Color[] LOW_POWER_COLORS = buildAlphaLut(255, 84, 66);
	private static final Color[] GRIME_COLORS = buildAlphaLut(70, 56, 46);
	private static final Color[] CORE_COLORS_COLORFUL = buildAlphaLut(255, 246, 210);
	private static final Color[] HALO_COLORS_COLORFUL = buildAlphaLut(252, 230, 184);
	private static final Color[] RAY_COLORS_COLORFUL = buildAlphaLut(255, 245, 214);
	private static final Color[] CORE_COLORS_MONO = buildAlphaLut(255, 255, 255);
	private static final Color[] HALO_COLORS_MONO = buildAlphaLut(255, 255, 255);
	private static final Color[] RAY_COLORS_MONO = buildAlphaLut(255, 255, 255);

	private record CircleSpriteKey(int radius, int argb, int strokeWidthTenths, boolean filled) {
	}

	private static final class VfxMetrics {
		private final double dust;
		private final double glare;
		private final double lowPower;
		private final double grime;
		private final double windDirectionRad;
		private final long stableSeed;

		private VfxMetrics(double dust, double glare, double lowPower, double grime, double windDirectionRad,
				long stableSeed) {
			this.dust = dust;
			this.glare = glare;
			this.lowPower = lowPower;
			this.grime = grime;
			this.windDirectionRad = windDirectionRad;
			this.stableSeed = stableSeed;
		}
	}

	private final UnitManager unitManager;
	private final Weather weather;
	private final SurfaceFeatures surfaceFeatures;
	private final MasterClock masterClock;
	private final Map<Settlement, VfxMetrics> metricsCache = new HashMap<>();
	private final Map<CircleSpriteKey, BufferedImage> circleSpriteCache = createCircleSpriteCache();
	private long lastMetricRefresh;

	public StateReactiveVfxMapLayer(MapPanel mapPanel) {
		var sim = mapPanel.getDesktop().getSimulation();
		this.unitManager = sim.getUnitManager();
		this.weather = sim.getWeather();
		this.surfaceFeatures = sim.getSurfaceFeatures();
		this.masterClock = sim.getMasterClock();
	}

	@Override
	public List<MapHotspot> displayLayer(Coordinates mapCenter, MapDisplay baseMap, Graphics2D g2d, Dimension d,
			boolean collectHotspots) {
		if ((mapCenter == null) || (baseMap == null)) {
			return Collections.emptyList();
		}

		long now = System.currentTimeMillis();
		refreshMetricsIfNeeded(now);

		double halfAngle = baseMap.getHalfAngle();
		double millisol = (masterClock != null ? masterClock.getMarsTime().getMillisol() : 0D);
		boolean colourful = baseMap.getMapMetaData().isColourful();
		int width = d.width;
		int height = d.height;

		for (Settlement settlement : unitManager.getSettlements()) {
			VfxMetrics metrics = metricsCache.get(settlement);
			if (metrics == null) {
				continue;
			}

			Coordinates location = settlement.getCoordinates();
			if ((location == null) || (mapCenter.getAngle(location) >= halfAngle)) {
				continue;
			}

			IntPoint point = MapUtils.getRectPosition(location, mapCenter, baseMap, d);
			int x = point.getiX();
			int y = point.getiY();
			if ((x < -48) || (y < -48) || (x > (width + 48)) || (y > (height + 48))) {
				continue;
			}

			drawDustPlume(g2d, x, y, metrics, millisol);
			drawSolarGlare(g2d, x, y, metrics, millisol, colourful);
			drawLowPowerFlicker(g2d, x, y, metrics, millisol);
			drawWearGrime(g2d, x, y, metrics);
		}

		return Collections.emptyList();
	}

	private void refreshMetricsIfNeeded(long now) {
		if ((now - lastMetricRefresh) < METRIC_REFRESH_MS && !metricsCache.isEmpty()) {
			return;
		}

		metricsCache.clear();
		for (Settlement settlement : unitManager.getSettlements()) {
			metricsCache.put(settlement, computeMetrics(settlement));
		}
		lastMetricRefresh = now;
	}

	private VfxMetrics computeMetrics(Settlement settlement) {
		Coordinates location = settlement.getCoordinates();
		double sunlight = clamp01(surfaceFeatures.getSunlightRatio(location));
		double opticalDepth = Math.max(0D, surfaceFeatures.getOpticalDepth(location));
		double windSpeed = Math.max(0D, weather.getWindSpeed(location));
		int windDirectionDeg = weather.getWindDirection(location);
		double windDirectionRad = Math.toRadians(windDirectionDeg);

		double dustFromOptics = clamp01((opticalDepth - 0.35D) / 1.9D);
		double dustFromWind = clamp01((windSpeed - 7D) / 24D);
		double dustIntensity = clamp01((dustFromOptics * 0.62D) + (dustFromWind * 0.38D));

		double solarShare = getSolarShare(settlement);
		double glareIntensity = clamp01(sunlight * solarShare * (1D - (dustIntensity * 0.45D)));

		PowerGrid grid = settlement.getPowerGrid();
		double required = Math.max(0D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double shortfall = (required > 0D ? Math.max(0D, (required - generated) / required) : 0D);
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(0D, grid.getStoredEnergyCapacity());
		double storageRatio = (capacity > 0D ? stored / capacity : 1D);
		double reserveRisk = clamp01((0.45D - storageRatio) / 0.45D);
		double lowPowerIntensity = clamp01((shortfall * 0.72D) + (reserveRisk * 0.28D));

		var buildingSet = settlement.getBuildingManager().getBuildingSet();
		int totalBuildings = buildingSet.size();
		int malfunctioning = 0;
		double wearTotal = 0D;
		for (Building building : buildingSet) {
			var mm = building.getMalfunctionManager();
			if (mm.hasMalfunction()) {
				malfunctioning++;
			}
			wearTotal += mm.getWearCondition();
		}

		double averageWear = (totalBuildings > 0 ? wearTotal / totalBuildings : 100D);
		double wearRisk = clamp01((78D - averageWear) / 78D);
		double malfunctionRisk = (totalBuildings > 0 ? (double) malfunctioning / totalBuildings : 0D);
		double grimeIntensity = clamp01((wearRisk * 0.6D) + (malfunctionRisk * 0.4D));

		long stableSeed = settlementSeed(settlement, location);
		return new VfxMetrics(dustIntensity, glareIntensity, lowPowerIntensity, grimeIntensity, windDirectionRad, stableSeed);
	}

	private double getSolarShare(Settlement settlement) {
		int totalSources = 0;
		int solarSources = 0;

		for (Building building : settlement.getBuildingManager().getBuildingSet(FunctionType.POWER_GENERATION)) {
			var generation = building.getPowerGeneration();
			if (generation == null) {
				continue;
			}
			for (var source : generation.getPowerSources()) {
				totalSources++;
				if (source instanceof SolarPowerSource) {
					solarSources++;
				}
			}
		}

		if (totalSources == 0) {
			return 0D;
		}
		return clamp01((double) solarSources / totalSources);
	}

	private void drawDustPlume(Graphics2D g2d, int x, int y, VfxMetrics m, double millisol) {
		if (m.dust < 0.08D) {
			return;
		}

		double drift = ((millisol % 1000D) / 1000D);
		double dx = Math.sin(m.windDirectionRad);
		double dy = -Math.cos(m.windDirectionRad);
		double px = -dy;
		double py = dx;
		int puffCount = 2 + (int) Math.round(m.dust * 4D);
		double plumeLength = 14D + (m.dust * 62D);
		double plumeSpread = 3D + (m.dust * 15D);

		for (int i = 0; i < puffCount; i++) {
			double t = ((i + drift) % puffCount) / puffCount;
			double length = t * plumeLength;
			double spread = Math.sin((t * Math.PI) + (i * .9D)) * plumeSpread;
			int puffX = (int) Math.round(x + (dx * length) + (px * spread));
			int puffY = (int) Math.round(y + (dy * length) + (py * spread));
			int radius = 6 + (int) Math.round((1D - t) * (7D + (m.dust * 6D)));
			int alpha = (int) Math.round((18D + (50D * m.dust)) * (1D - (t * 0.65D)));
			drawFilledCircleSprite(g2d, puffX, puffY, radius, colorForAlpha(DUST_COLORS, alpha));
		}
	}

	private void drawSolarGlare(Graphics2D g2d, int x, int y, VfxMetrics m, double millisol, boolean colourful) {
		if (m.glare < 0.08D) {
			return;
		}

		double pulse = 0.7D + (0.3D * Math.sin((millisol * 0.035D) + (m.stableSeed & 0xFF)));
		int coreRadius = BASE_RADIUS + (int) Math.round(m.glare * 12D);
		int haloRadius = coreRadius + (int) Math.round(10D + (m.glare * 16D));
		int coreAlpha = clampAlpha((int) Math.round((36D + (90D * m.glare)) * pulse));
		int haloAlpha = clampAlpha((int) Math.round((12D + (38D * m.glare)) * pulse));
		Color core = colorForAlpha((colourful ? CORE_COLORS_COLORFUL : CORE_COLORS_MONO), coreAlpha);
		Color halo = colorForAlpha((colourful ? HALO_COLORS_COLORFUL : HALO_COLORS_MONO), haloAlpha);
		Color rayColor = colorForAlpha((colourful ? RAY_COLORS_COLORFUL : RAY_COLORS_MONO), coreAlpha - 14);

		drawFilledCircleSprite(g2d, x, y, haloRadius, halo);
		drawFilledCircleSprite(g2d, x, y, coreRadius, core);

		Color previousColor = g2d.getColor();
		Stroke previousStroke = g2d.getStroke();
		g2d.setColor(rayColor);
		g2d.setStroke(RAYS_STROKE);
		double rotation = (millisol * 0.01D) + ((m.stableSeed & 0xFFFF) / 2048D);
		int rayCount = 6;
		for (int i = 0; i < rayCount; i++) {
			double angle = rotation + ((TWO_PI * i) / rayCount);
			int rayLength = haloRadius + (int) Math.round((m.glare * 14D) * (0.8D + ((i % 2) * 0.35D)));
			int endX = x + (int) Math.round(Math.cos(angle) * rayLength);
			int endY = y + (int) Math.round(Math.sin(angle) * rayLength);
			g2d.drawLine(x, y, endX, endY);
		}
		g2d.setStroke(previousStroke);
		g2d.setColor(previousColor);
	}

	private void drawLowPowerFlicker(Graphics2D g2d, int x, int y, VfxMetrics m, double millisol) {
		if (m.lowPower < 0.07D) {
			return;
		}

		double phase = (m.stableSeed & 0x3FF) / 73D;
		double flicker = 0.55D + (0.45D * Math.sin((millisol * 0.12D) + phase));
		int radius = BASE_RADIUS + 8 + (int) Math.round((m.lowPower * 16D) + (flicker * 4D));
		int alpha = clampAlpha((int) Math.round((18D + (84D * m.lowPower)) * flicker));
		float strokeWidth = (float) (1.3D + (m.lowPower * 2.2D));
		drawStrokedCircleSprite(g2d, x, y, radius, colorForAlpha(LOW_POWER_COLORS, alpha), strokeWidth);
	}

	private void drawWearGrime(Graphics2D g2d, int x, int y, VfxMetrics m) {
		if (m.grime < 0.08D) {
			return;
		}

		int blotches = 2 + (int) Math.round(m.grime * 5D);
		int baseDistance = BASE_RADIUS + 10;
		long state = m.stableSeed ^ 0x6A09E667F3BCC909L;
		int alpha = clampAlpha((int) Math.round(12D + (44D * m.grime)));
		Color grimeColor = colorForAlpha(GRIME_COLORS, alpha);
		for (int i = 0; i < blotches; i++) {
			state += SPLITMIX64_GAMMA;
			double angle = unitDouble(state) * TWO_PI;
			state += SPLITMIX64_GAMMA;
			double distance = baseDistance + (unitDouble(state) * (7D + (m.grime * 14D)));
			int cx = x + (int) Math.round(Math.cos(angle) * distance);
			int cy = y + (int) Math.round(Math.sin(angle) * distance);
			state += SPLITMIX64_GAMMA;
			int radius = 3 + (int) Math.round(2D + (unitDouble(state) * (5D + (m.grime * 6D))));
			drawFilledCircleSprite(g2d, cx, cy, radius, grimeColor);
		}
	}

	private void drawFilledCircleSprite(Graphics2D g2d, int centerX, int centerY, int radius, Color color) {
		if ((radius <= 0) || (color == null)) {
			return;
		}
		BufferedImage sprite = getCircleSprite(radius, color, 0, true);
		if (sprite == null) {
			return;
		}
		g2d.drawImage(sprite, centerX - (sprite.getWidth() / 2), centerY - (sprite.getHeight() / 2), null);
	}

	private void drawStrokedCircleSprite(Graphics2D g2d, int centerX, int centerY, int radius, Color color,
			float strokeWidth) {
		if ((radius <= 0) || (color == null)) {
			return;
		}
		int strokeTenths = Math.max(1, Math.round(strokeWidth * 10F));
		BufferedImage sprite = getCircleSprite(radius, color, strokeTenths, false);
		if (sprite == null) {
			return;
		}
		g2d.drawImage(sprite, centerX - (sprite.getWidth() / 2), centerY - (sprite.getHeight() / 2), null);
	}

	private BufferedImage getCircleSprite(int radius, Color color, int strokeWidthTenths, boolean filled) {
		var key = new CircleSpriteKey(radius, color.getRGB(), strokeWidthTenths, filled);
		synchronized (circleSpriteCache) {
			var cached = circleSpriteCache.get(key);
			if (cached != null) {
				return cached;
			}

			var created = createCircleSprite(radius, color, strokeWidthTenths, filled);
			circleSpriteCache.put(key, created);
			return created;
		}
	}

	private static BufferedImage createCircleSprite(int radius, Color color, int strokeWidthTenths, boolean filled) {
		float strokeWidth = (strokeWidthTenths > 0 ? strokeWidthTenths / 10F : 0F);
		int pad = Math.max(1, (filled ? 1 : (int) Math.ceil(strokeWidth)));
		int size = Math.max(2, (radius * 2) + (pad * 2) + 1);
		int center = size / 2;
		int diameter = radius * 2;
		int left = center - radius;
		int top = center - radius;

		BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D sprite = image.createGraphics();
		try {
			sprite.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			sprite.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			sprite.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			sprite.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
					RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
			sprite.setColor(color);
			if (filled) {
				sprite.fillOval(left, top, diameter, diameter);
			}
			else {
				sprite.setStroke(new BasicStroke(strokeWidth));
				sprite.drawOval(left, top, diameter, diameter);
			}
		}
		finally {
			sprite.dispose();
		}

		return image;
	}

	private static Map<CircleSpriteKey, BufferedImage> createCircleSpriteCache() {
		return new LinkedHashMap<>(256, .75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<CircleSpriteKey, BufferedImage> eldest) {
				return size() > MAX_CIRCLE_SPRITES;
			}
		};
	}

	private static Color colorForAlpha(Color[] lut, int alpha) {
		return lut[clampAlpha(alpha)];
	}

	private static Color[] buildAlphaLut(int r, int g, int b) {
		Color[] colors = new Color[256];
		for (int alpha = 0; alpha < colors.length; alpha++) {
			colors[alpha] = new Color(r, g, b, alpha);
		}
		return colors;
	}

	private static double unitDouble(long value) {
		long mixed = mix64(value);
		return ((mixed >>> 11) * 0x1.0p-53);
	}

	private static long mix64(long z) {
		z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
		z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return z ^ (z >>> 33);
	}

	private static long settlementSeed(Settlement settlement, Coordinates c) {
		long v = 1469598103934665603L;
		String name = settlement.getName();
		for (int i = 0; i < name.length(); i++) {
			v ^= name.charAt(i);
			v *= 1099511628211L;
		}
		v ^= Double.doubleToLongBits(c.getPhi());
		v *= 1099511628211L;
		v ^= Double.doubleToLongBits(c.getTheta());
		v *= 1099511628211L;
		return v;
	}

	private static double clamp01(double value) {
		return Math.max(0D, Math.min(1D, value));
	}

	private static int clampAlpha(int alpha) {
		return Math.max(0, Math.min(255, alpha));
	}
}
