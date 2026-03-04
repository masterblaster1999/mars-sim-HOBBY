/*
 * Mars Simulation Project
 * MapPanel.java
 * @date 2023-06-19
 * @author Scott Davis
 */

package com.mars_sim.ui.swing.tool.map;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Paint;
import java.awt.Point;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Image;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Dictionary;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.awt.image.BufferedImage;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import com.mars_sim.core.data.Range;
import com.mars_sim.core.map.MapData;
import com.mars_sim.core.map.MapData.MapState;
import com.mars_sim.core.map.MapDataFactory;
import com.mars_sim.core.map.MapMetaData;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.core.tool.Msg;
import com.mars_sim.ui.swing.StyleManager;
import com.mars_sim.ui.swing.UIContext;
import com.mars_sim.ui.swing.UXDiagnostics;

@SuppressWarnings("serial")
public class MapPanel extends JPanel implements MouseWheelListener {

	private static final Logger logger = Logger.getLogger(MapPanel.class.getName());
	
	private static final double HALF_PI = Math.PI / 2d;

	private static final int MAX_SLIDER = 100;	// Slider internal value max
	private static final int SLIDER_LABELS = 6; // Number of labels on slider
	private static final int DEFAULT_ZOOM_SLIDER = 25;
	private static final Coordinates DEFAULT_MAP_CENTER = new Coordinates((Math.PI / 2D), 0D);
	private static final long HOTSPOT_REFRESH_INTERVAL_MS = 200L;
	@SuppressWarnings("unused")
	private static final long DEFAULT_LAYER_REFRESH_INTERVAL_MS = Math
			.max(120L, Long.getLong("mars.sim.map.tile.default.refresh.ms", 300L));
	private static final int TILE_SIZE_PX = Math.max(96, Integer.getInteger("mars.sim.map.tile.size", 192));
	private static final long DYNAMIC_LAYER_REFRESH_INTERVAL_MS = Math
			.max(60L, Long.getLong("mars.sim.map.tile.dynamic.refresh.ms", 120L));
	private static final long SHADING_LAYER_REFRESH_INTERVAL_MS = Math
			.max(250L, Long.getLong("mars.sim.map.tile.shading.refresh.ms", 900L));
	private static final boolean ADAPTIVE_LAYER_LOD_ENABLED = Boolean
			.parseBoolean(System.getProperty("mars.sim.map.layer.lod.adaptive", "true"));
	private static final double FRAME_BUDGET_TARGET_MS = Math.max(8D,
			Double.parseDouble(System.getProperty("mars.sim.map.frame.budget.ms", "16")));
	private static final int MAX_LAYER_SKIP_INTERVAL = Math.max(1,
			Integer.getInteger("mars.sim.map.layer.skip.max", 5));
	private static final int MAX_LAYER_TILE_STRIDE = Math.max(1,
			Integer.getInteger("mars.sim.map.layer.downsample.max", 2));
	private static final double FRAME_BUDGET_HYSTERESIS = .08D;
	private static final double QUALITY_HINT_MAX_PRESSURE = Math.max(1D,
			Double.parseDouble(System.getProperty("mars.sim.map.render.quality.pressure.max", "1.15")));
	private static final double EXPENSIVE_LAYER_CALL_MS = Math.max(.2D,
			Double.parseDouble(System.getProperty("mars.sim.map.layer.expensive.ms", ".9")));
	private static final boolean LAYER_TIMING_ENABLED = Boolean
			.parseBoolean(System.getProperty("mars.sim.map.layer.timing", "true"));
	private static final int LAYER_TIMING_REPORT_FRAMES = Math
			.max(30, Integer.getInteger("mars.sim.map.layer.timing.frames", 180));
	private static final int LAYER_TIMING_REPORT_TOP = Math
			.max(1, Integer.getInteger("mars.sim.map.layer.timing.top", 6));

	private static final boolean SHOW_MAP_DETAILS = false; // Enable for map details in header
	private static final String DRAG_READY_HINT = "Hold left button to drag and pan";
	private static final String DRAG_HANDOFF_HINT = "Release and drag again to hand off navigation.";
	private static final String DRAG_CENTER_HINT = "Double-click to center map on that point.";
	private static final String[] DRAG_ACTIVE_HINTS_TEXT = {
			"Dragging .",
			"Dragging ..",
			"Dragging ...",
			"Dragging"
	};
	private static final Color DRAG_STATUS_BG = new Color(16, 16, 16, 90);
	private static final int DRAG_HINT_INTERVAL_MS = 220;
	private static final int DRAG_HANDOFF_DELAY_MS = 240;
	private static final int DRAG_CENTER_HINT_MS = 900;
	private static final float MAP_VIGNETTE_ALPHA = 0.28f;
	private static final String MAP_ZOOM_EDGE_DARKENING_PROPERTY = "mars.sim.map.render.vignette.zoom-edge.enabled";
	private static final String MAP_ZOOM_DARKEN_THRESHOLD_PROPERTY = "mars.sim.map.render.vignette.zoom-darken.threshold";
	private static final String MAP_ZOOM_DARKEN_MIN_PROPERTY = "mars.sim.map.render.vignette.zoom-darken.minScale";
	private static final String MAP_ZOOM_DARKEN_STRENGTH_PROPERTY = "mars.sim.map.render.vignette.zoom-darken.strength";
	private static final String MAP_GLOW_ALPHA_PROPERTY = "mars.sim.map.render.glow.alpha";
	private static final String MAP_GLOW_RADIUS_SCALE_PROPERTY = "mars.sim.map.render.glow.radiusScale";
	private static final String MAP_GLOW_CENTER_ALPHA_FACTOR_PROPERTY = "mars.sim.map.render.glow.centerFactor";
	private static final String MAP_GLOW_MID_ALPHA_FACTOR_PROPERTY = "mars.sim.map.render.glow.midFactor";
	private static final String MAP_GLOW_CENTER_RED_PROPERTY = "mars.sim.map.render.glow.center.red";
	private static final String MAP_GLOW_CENTER_GREEN_PROPERTY = "mars.sim.map.render.glow.center.green";
	private static final String MAP_GLOW_CENTER_BLUE_PROPERTY = "mars.sim.map.render.glow.center.blue";
	private static final String MAP_GLOW_MID_RED_PROPERTY = "mars.sim.map.render.glow.mid.red";
	private static final String MAP_GLOW_MID_GREEN_PROPERTY = "mars.sim.map.render.glow.mid.green";
	private static final String MAP_GLOW_MID_BLUE_PROPERTY = "mars.sim.map.render.glow.mid.blue";
	private static final float MAP_GLOW_ALPHA = getFloatProperty(MAP_GLOW_ALPHA_PROPERTY, 0.16f, 0F, 1F);
	private static final float MAP_GLOW_RADIUS_SCALE = getFloatProperty(MAP_GLOW_RADIUS_SCALE_PROPERTY, 0.56f, 0F, 2F);
	private static final float MAP_GLOW_CENTER_ALPHA_FACTOR = getFloatProperty(MAP_GLOW_CENTER_ALPHA_FACTOR_PROPERTY, 0.36f, 0F, 1F);
	private static final float MAP_GLOW_MID_ALPHA_FACTOR = getFloatProperty(MAP_GLOW_MID_ALPHA_FACTOR_PROPERTY, 0.12f, 0F, 1F);
	private static final int MAP_GLOW_CENTER_RED = getIntProperty(MAP_GLOW_CENTER_RED_PROPERTY, 255, 0, 255);
	private static final int MAP_GLOW_CENTER_GREEN = getIntProperty(MAP_GLOW_CENTER_GREEN_PROPERTY, 198, 0, 255);
	private static final int MAP_GLOW_CENTER_BLUE = getIntProperty(MAP_GLOW_CENTER_BLUE_PROPERTY, 142, 0, 255);
	private static final int MAP_GLOW_MID_RED = getIntProperty(MAP_GLOW_MID_RED_PROPERTY, 255, 0, 255);
	private static final int MAP_GLOW_MID_GREEN = getIntProperty(MAP_GLOW_MID_GREEN_PROPERTY, 170, 0, 255);
	private static final int MAP_GLOW_MID_BLUE = getIntProperty(MAP_GLOW_MID_BLUE_PROPERTY, 96, 0, 255);
	private static final Color MAP_READER_GUIDE_COLOR = new Color(255, 255, 255, 32);
	private static final Color MAP_READER_GUIDE_EMPHASIS = new Color(255, 255, 255, 56);
	private static final float MAP_READER_GUIDE_MIN_SCALE = 1.2F;
	private static final float MAP_READER_GUIDE_DENSITY = 0.5F;
	private static final Color MAP_CENTER_GUIDE_COLOR = new Color(255, 255, 255, 72);
	private static final Color MAP_CENTER_GUIDE_RING_COLOR = new Color(255, 255, 255, 120);
	private static final int MAP_CENTER_GUIDE_STROKE_WIDTH = 2;
	private static final float MAP_ZOOM_DARKEN_THRESHOLD = getFloatProperty(MAP_ZOOM_DARKEN_THRESHOLD_PROPERTY, 1.05f, 0F, 3F);
	private static final float MAP_ZOOM_DARKEN_MIN = getFloatProperty(MAP_ZOOM_DARKEN_MIN_PROPERTY, 0.55f, 0F, 1.5F);
	private static final float MAP_ZOOM_DARKEN_STRENGTH = getFloatProperty(MAP_ZOOM_DARKEN_STRENGTH_PROPERTY, 0.28f, 0F, 1F);
	private static final int MAP_GLOW_CENTER_RED = 255;
	private static final int MAP_GLOW_CENTER_GREEN = 198;
	private static final int MAP_GLOW_CENTER_BLUE = 142;
	private static final int MAP_GLOW_MID_RED = 255;
	private static final int MAP_GLOW_MID_GREEN = 170;
	private static final int MAP_GLOW_MID_BLUE = 96;
	private static final float MAP_ZOOM_DARKEN_THRESHOLD = 1.05f;
	private static final float MAP_ZOOM_DARKEN_MIN = 0.55f;
	private static final float MAP_ZOOM_DARKEN_STRENGTH = 0.28f;

	/**
	 * Control for the MapLayer to handle the visibility of the layer and the layer itself.
	*/
	private static class LayerControl {
		MapLayer layer;
		boolean visible;
		
		public LayerControl(MapLayer layer) {
			this.layer = layer;
			this.visible = true;
		}
	}

	/**
	 * Lightweight timing rollup for one map layer.
	 */
	private static class LayerTimingStats {
		private final String name;
		private long windowNanos;
		private int windowCalls;
		private double recentMsPerCall;

		LayerTimingStats(MapLayer layer) {
			String simpleName = layer.getClass().getSimpleName();
			this.name = (simpleName == null || simpleName.isEmpty())
					? layer.getClass().getName()
					: simpleName;
		}

		private void add(long elapsedNanos) {
			windowNanos += elapsedNanos;
			windowCalls++;
			double callMs = elapsedNanos / 1_000_000D;
			if (recentMsPerCall <= 0D) {
				recentMsPerCall = callMs;
			}
			else {
				recentMsPerCall = (recentMsPerCall * .85D) + (callMs * .15D);
			}
		}

		private void resetWindow() {
			windowNanos = 0L;
			windowCalls = 0;
		}

		private double getRecentMsPerCall() {
			return recentMsPerCall;
		}
	}

	private enum LayerPriority {
		CRITICAL,
		HIGH,
		NORMAL,
		LOW
	}

	private static class LayerAdaptiveState {
		private final LayerPriority priority;
		private final int phaseOffset;
		private int skipIntervalFrames = 1;
		private int tileStride = 1;

		private LayerAdaptiveState(MapLayer layer, LayerPriority priority) {
			this.priority = priority;
			this.phaseOffset = Math.floorMod(System.identityHashCode(layer), Math.max(2, MAX_LAYER_SKIP_INTERVAL));
		}

		private boolean shouldRenderFrame(long frameIndex) {
			if (skipIntervalFrames <= 1) {
				return true;
			}
			return Math.floorMod(frameIndex + phaseOffset, (long) skipIntervalFrames) == 0L;
		}

		private boolean shouldRenderTile(int tileIndex, int columns, long frameIndex) {
			if (tileStride <= 1) {
				return true;
			}

			int tx = tileIndex % columns;
			int ty = tileIndex / columns;
			int phase = (int) Math.floorMod(frameIndex, (long) tileStride);
			return Math.floorMod((tx + ty + phase), tileStride) == 0;
		}

		private void apply(int skipIntervalFrames, int tileStride) {
			this.skipIntervalFrames = Math.max(1, skipIntervalFrames);
			this.tileStride = Math.max(1, tileStride);
		}

		private boolean isThrottled() {
			return (skipIntervalFrames > 1) || (tileStride > 1);
		}
	}

	/**
	 * Off-screen cache for one layer. Cache is invalidated and refreshed per tile.
	 */
	private static class LayerRenderCache {
		private final MapLayer layer;
		private final long refreshIntervalMs;
		private BufferedImage image;
		private boolean[] dirtyTiles = new boolean[0];
		private int dirtyCount = 0;
		private long lastRefreshMs = 0L;

		private LayerRenderCache(MapLayer layer, long refreshIntervalMs) {
			this.layer = layer;
			this.refreshIntervalMs = refreshIntervalMs;
		}

		private void ensureCapacity(int width, int height, int tileCount) {
			boolean resized = (image == null) || (image.getWidth() != width) || (image.getHeight() != height);
			if (resized) {
				image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			}

			if (dirtyTiles.length != tileCount) {
				dirtyTiles = new boolean[tileCount];
				dirtyCount = 0;
				resized = true;
			}

			if (resized) {
				markAllDirty();
			}
		}

		private void markAllDirty() {
			Arrays.fill(dirtyTiles, true);
			dirtyCount = dirtyTiles.length;
		}

		private void markTileDirty(int index) {
			if ((index >= 0) && (index < dirtyTiles.length) && !dirtyTiles[index]) {
				dirtyTiles[index] = true;
				dirtyCount++;
			}
		}

		private boolean isTileDirty(int index) {
			return ((index >= 0) && (index < dirtyTiles.length)) && dirtyTiles[index];
		}

		private void clearTileDirty(int index) {
			if ((index >= 0) && (index < dirtyTiles.length) && dirtyTiles[index]) {
				dirtyTiles[index] = false;
				dirtyCount--;
			}
		}

		private boolean hasDirtyTiles() {
			return dirtyCount > 0;
		}

		private boolean isRefreshDue(long now) {
			if (refreshIntervalMs <= 0L) {
				return false;
			}
			return (lastRefreshMs <= 0L) || ((now - lastRefreshMs) >= refreshIntervalMs);
		}

		private void touchRefresh(long now) {
			lastRefreshMs = now;
		}
	}

	/**
	 * Summary metrics for a benchmark run.
	 */
	public record BenchmarkSnapshot(long frameCount, double fps, double frameTimeP95Ms, double frameTimeAverageMs,
			double cacheHitRate, long cacheHitTiles, long cacheMissTiles, double elapsedSeconds) {
	}

	/**
	 * Read-only diagnostics for one layer render cache.
	 */
	record LayerCacheSnapshot(MapLayer layer, boolean visible, int dirtyTileCount, int totalTileCount,
			long refreshIntervalMs, long lastRefreshMs, boolean hasImage) {
	}

	/**
	 * Read-only diagnostics for hotspot refresh state.
	 */
	record HotspotSnapshot(int hotspotCount, boolean refreshRequested, long lastRefreshTimeMs,
			long adaptiveRefreshIntervalMs, int adaptiveFrameStride) {
	}

	/**
	 * Read-only diagnostics for render worker scheduling state.
	 */
	record RenderWorkerSnapshot(boolean workerRunning, boolean renderQueued, double queuedRho, boolean mapError,
			String mapErrorMessage, long paintFrameCount, boolean benchmarkSynchronousMode) {

		boolean isIdle() {
			return !workerRunning && !renderQueued;
		}
	}

	private record PanShift(int dx, int dy, boolean available) {
	}
	
	private int dragx;
	private int dragy;
	private int dragButtonMask;

	private transient ExecutorService executor;
	private transient AtomicBoolean renderWorkerRunning;
	private transient AtomicBoolean renderQueued;
	private transient AtomicBoolean displayRefreshQueued;
	private volatile double queuedRho;

	// Data members
	private boolean mouseDragging;
	private Cursor dragCursor;
	private int dragHintPulse;
	private Timer dragHintTimer;
	private boolean mapError;

	private String mapErrorMessage;
	
	private Coordinates centerCoords;

	private MapDisplay marsMap;
	private UIContext desktop;
	
	private JSlider zoomSlider;
	
	private List<LayerControl> mapLayers;

	private JLabel mapDetails;
	private JLabel statusLabel;
	private transient boolean progressiveMapLoadActive;
	private transient boolean progressiveLayerWarmupDone;
	private transient boolean progressiveHotspotWarmupDone;
	private transient int progressiveMapLoadLastPercent = -1;
	private transient long progressiveMapLoadStartNanos;
	private transient String progressiveMapLoadLabel = "map";

	private List<MapHotspot> hotspots = new ArrayList<>();
	private volatile boolean hotspotRefreshRequested = true;
	private volatile long lastHotspotRefreshTime;
	private transient IdentityHashMap<MapLayer, LayerTimingStats> layerTimingByLayer;
	private transient int layerTimingWindowFrames;
	private transient long layerTimingWindowPaintNanos;
	private transient long layerTimingWindowStartNanos;
	private transient double recentFramePaintMs;
	private transient double recentBudgetPressure = 1D;
	private transient IdentityHashMap<MapLayer, LayerRenderCache> layerRenderCaches;
	private transient IdentityHashMap<MapLayer, LayerAdaptiveState> layerAdaptiveByLayer;
	private volatile boolean zoomEdgeDarkeningEnabled = Boolean.parseBoolean(
			System.getProperty(MAP_ZOOM_EDGE_DARKENING_PROPERTY, Boolean.TRUE.toString()));
	private transient BufferedImage hotspotScratch;
	private transient int tileColumns;
	private transient int tileRows;
	private transient int cachedViewWidth = -1;
	private transient int cachedViewHeight = -1;
	private transient double cachedCenterPhi = Double.NaN;
	private transient double cachedCenterTheta = Double.NaN;
	private transient double cachedViewRho = Double.NaN;
	private transient int pendingPanShiftX;
	private transient int pendingPanShiftY;
	private transient long paintFrameCounter;
	private transient long adaptiveHotspotRefreshIntervalMs = HOTSPOT_REFRESH_INTERVAL_MS;
	private transient int adaptiveHotspotFrameStride = 1;
	private transient boolean benchmarkCaptureEnabled;
	private transient volatile boolean benchmarkSynchronousMode;
	private transient long benchmarkStartNanos;
	private transient long benchmarkEndNanos;
	private transient long benchmarkFrameCount;
	private transient long benchmarkCacheHitTiles;
	private transient long benchmarkCacheMissTiles;
	private transient List<Double> benchmarkFrameTimesMs;

	/**
	 * Constructor.
	 * 
	 * @param desktop
	 */
	public MapPanel(UIContext desktop) {
		super();
		this.desktop = desktop;

		setMinimumSize(new Dimension(100, 100));
		executor = Executors.newSingleThreadExecutor();
		renderWorkerRunning = new AtomicBoolean(false);
		renderQueued = new AtomicBoolean(false);
		displayRefreshQueued = new AtomicBoolean(false);
		queuedRho = 0D;
		lastHotspotRefreshTime = 0L;
		progressiveMapLoadActive = false;
		progressiveLayerWarmupDone = false;
		progressiveHotspotWarmupDone = false;
		progressiveMapLoadLastPercent = -1;
		progressiveMapLoadStartNanos = 0L;
		progressiveMapLoadLabel = "map";
		layerRenderCaches = new IdentityHashMap<>();
		layerAdaptiveByLayer = new IdentityHashMap<>();
		benchmarkCaptureEnabled = false;
		benchmarkSynchronousMode = false;
		benchmarkFrameTimesMs = new ArrayList<>();
		resetBenchmarkMetrics();
		if (LAYER_TIMING_ENABLED) {
			layerTimingByLayer = new IdentityHashMap<>();
			layerTimingWindowStartNanos = System.nanoTime();
			logger.info("Map layer timing enabled (report every " + LAYER_TIMING_REPORT_FRAMES + " frames).");
		}
		
		mapError = false;
		mapLayers = new CopyOnWriteArrayList<>();
		centerCoords = new Coordinates(HALF_PI, 0D);
	
		buildZoomSlider();

		addMouseWheelListener(this);
		
		setLayout(new BorderLayout(10, 20));

		zoomSlider.setBorder(BorderFactory.createEmptyBorder(20, 0, 20, 10));
		zoomSlider.setAlignmentX(RIGHT_ALIGNMENT);
		zoomSlider.setAlignmentY(CENTER_ALIGNMENT);
		add(zoomSlider, BorderLayout.EAST);

		// Build the status panel
		statusLabel = new JLabel("");
		statusLabel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
		statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
		statusLabel.setOpaque(false);
		add(statusLabel, BorderLayout.SOUTH);
		showDragReadyHint();

		// Start map loading as soon as panel components are ready to avoid
		// repeated lazy-load attempts during the first paint cycle.
		if ((!progressiveMapLoadActive) && (!mapError)) {
			loadMap(MapDataFactory.DEFAULT_MAP_TYPE, 0);
		}

		// Build the map debug message
		if (SHOW_MAP_DETAILS) {
			mapDetails = new JLabel("");
			mapDetails.setOpaque(true);
			add(mapDetails, BorderLayout.NORTH);
		}

			addComponentListener(new ComponentAdapter() {
				@Override
				public void componentResized(ComponentEvent e) {
					if (marsMap != null) {
						requestHotspotRefresh();
						updateDisplay(calculateRHO());
					}
				}
			});
	}

	/**
	 * Update the status message. If the new message is null then the label is hidden
	 * @param msg New message
	 */
	private void setStatusLabel(String msg) {
		if (msg == null) {
			statusLabel.setText("");
			statusLabel.setOpaque(false);
		}
		else {
			statusLabel.setText(msg);
			statusLabel.setOpaque(true);
			statusLabel.setForeground(Color.WHITE);
			statusLabel.setBackground(DRAG_STATUS_BG);
		}
	}

	private void showDragHint(String msg) {
		if (!progressiveMapLoadActive && !mapError) {
			setStatusLabel(msg);
		}
	}

	private void showDragReadyHint() {
		showDragHint(DRAG_READY_HINT);
	}

	/**
	 * Controls whether zoom-based edge darkening is applied in the vignette effect.
	 * 
	 * @param enabled true to apply a stronger dark edge when zoomed in.
	 */
	public void setZoomEdgeDarkeningEnabled(boolean enabled) {
		if (this.zoomEdgeDarkeningEnabled != enabled) {
			this.zoomEdgeDarkeningEnabled = enabled;
			repaint();
		}
	}

	/**
	 * Returns whether zoom-based edge darkening is enabled.
	 */
	public boolean isZoomEdgeDarkeningEnabled() {
		return zoomEdgeDarkeningEnabled;
	}

	private void startDragHintAnimation() {
		if (progressiveMapLoadActive || mapError) {
			return;
		}

		if ((dragHintTimer != null) && dragHintTimer.isRunning()) {
			return;
		}

		stopDragHintAnimation();
		dragHintPulse = 0;
		dragHintTimer = new Timer(DRAG_HINT_INTERVAL_MS, e -> {
			if (!mouseDragging || progressiveMapLoadActive || mapError) {
				stopDragHintAnimation();
				showDragReadyHint();
				return;
			}
			String nextHint = DRAG_ACTIVE_HINTS_TEXT[dragHintPulse % DRAG_ACTIVE_HINTS_TEXT.length];
			setStatusLabel(nextHint);
			dragHintPulse++;
		});
		dragHintTimer.setRepeats(true);
		dragHintTimer.start();
	}

	private void showDragHandoffHint() {
		if (progressiveMapLoadActive || mapError) {
			return;
		}

		stopDragHintAnimation();
		showDragHint(DRAG_HANDOFF_HINT);
		dragHintTimer = new Timer(DRAG_HANDOFF_DELAY_MS, e -> {
			stopDragHintAnimation();
			showDragReadyHint();
		});
		dragHintTimer.setRepeats(false);
		dragHintTimer.start();
	}

	private void showDragFlashHint(String msg) {
		if (progressiveMapLoadActive || mapError) {
			return;
		}
		stopDragHintAnimation();
		showDragHint(msg);
		dragHintTimer = new Timer(DRAG_CENTER_HINT_MS, e -> {
			stopDragHintAnimation();
			showDragReadyHint();
		});
		dragHintTimer.setRepeats(false);
		dragHintTimer.start();
	}

	private void stopDragHintAnimation() {
		if (dragHintTimer != null) {
			dragHintTimer.stop();
			dragHintTimer = null;
		}
	}

	private Cursor getDragGripCursor() {
		if (dragCursor == null) {
			try {
				int size = 18;
				BufferedImage gripIcon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g = gripIcon.createGraphics();
				try {
					g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
					g.setColor(new Color(50, 50, 50, 210));
					g.setStroke(new java.awt.BasicStroke(1.5f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
					g.drawLine(3, 4, 15, 4);
					g.drawLine(3, 9, 15, 9);
					g.drawLine(3, 14, 15, 14);
					g.drawLine(3, 4, 3, 14);
					g.drawLine(15, 4, 15, 14);
					g.fillOval(5, 2, 3, 3);
					g.fillOval(5, 7, 3, 3);
					g.fillOval(5, 12, 3, 3);
					g.fillOval(9, 2, 3, 3);
					g.fillOval(9, 7, 3, 3);
					g.fillOval(9, 12, 3, 3);
					g.fillOval(13, 2, 3, 3);
					g.fillOval(13, 7, 3, 3);
					g.fillOval(13, 12, 3, 3);
				}
				finally {
					g.dispose();
				}
				dragCursor = Toolkit.getDefaultToolkit().createCustomCursor(
						gripIcon, new Point(size / 2, size / 2), "map-drag-grip");
			}
			catch (Exception e) {
				dragCursor = new Cursor(Cursor.DEFAULT_CURSOR);
			}
		}
		return dragCursor;
	}

	private void beginProgressiveMapLoad(String mapDescription, int resolution) {
		progressiveMapLoadActive = true;
		progressiveLayerWarmupDone = false;
		progressiveHotspotWarmupDone = false;
		progressiveMapLoadLastPercent = -1;
		progressiveMapLoadStartNanos = UXDiagnostics.startTimer();
		progressiveMapLoadLabel = ((mapDescription == null) || mapDescription.isBlank()) ? "map" : mapDescription.trim();
		stopDragHintAnimation();
		setStatusLabel("Loading " + progressiveMapLoadLabel + " level:" + resolution + "...");
		UXDiagnostics.mark("ui.map.load.requested",
				"map=" + progressiveMapLoadLabel + ", resolution=" + resolution);
	}

	private void updateProgressiveMapLoadingStatus() {
		if (!progressiveMapLoadActive || mapError) {
			return;
		}

		int totalTiles = 0;
		int dirtyTiles = 0;
		if ((mapLayers != null) && (layerRenderCaches != null)) {
			for (LayerControl control : mapLayers) {
				if (!control.visible) {
					continue;
				}
				var cache = layerRenderCaches.get(control.layer);
				if ((cache == null) || (cache.dirtyTiles == null)) {
					continue;
				}
				totalTiles += cache.dirtyTiles.length;
				dirtyTiles += Math.max(0, cache.dirtyCount);
			}
		}

		if ((totalTiles == 0) || ((totalTiles > 0) && (dirtyTiles == 0))) {
			progressiveLayerWarmupDone = true;
		}

		boolean done = progressiveLayerWarmupDone && progressiveHotspotWarmupDone;
		if (done) {
			setStatusLabel(null);
			progressiveMapLoadActive = false;
			showDragReadyHint();
			UXDiagnostics.markDuration("ui.map.first_interactive", progressiveMapLoadStartNanos,
					"map=" + progressiveMapLoadLabel);
			return;
		}

		int percent;
		if (totalTiles <= 0) {
			percent = (progressiveHotspotWarmupDone ? 96 : 72);
		}
		else {
			percent = (int) Math.round(((double) (totalTiles - dirtyTiles) / totalTiles) * 100D);
			percent = Math.max(0, Math.min(95, percent));
		}
		if (progressiveLayerWarmupDone) {
			percent = Math.max(percent, 96);
		}
		if (progressiveHotspotWarmupDone) {
			percent = Math.max(percent, 98);
		}
		percent = Math.max(0, Math.min(99, percent));
		if (percent == progressiveMapLoadLastPercent) {
			return;
		}

		String phase = progressiveLayerWarmupDone ? "Preparing map interactions" : "Rendering map layers";
		setStatusLabel(phase + "... " + percent + "%");
		progressiveMapLoadLastPercent = percent;
	}

	private void buildZoomSlider() {
		var color = Color.WHITE;

        zoomSlider = new JSlider(SwingConstants.VERTICAL, 0, MAX_SLIDER, DEFAULT_ZOOM_SLIDER);
		zoomSlider.setPaintTicks(true);
		zoomSlider.setPaintLabels(true);
		zoomSlider.setForeground(color);
		zoomSlider.setOpaque(false);
		
		zoomSlider.setVisible(true);
		
		zoomSlider.setToolTipText(Msg.getString("SettlementTransparentPanel.tooltip.zoom")); //-NLS-1$
		zoomSlider.addChangeListener(e -> setRho(calculateRHO()));

		Dictionary<Integer, JLabel> labelTable = new Hashtable<>();	
		for (int i = 1; i <= SLIDER_LABELS; i++) {
			var tick = new JLabel(Integer.toString(i));
			tick.setForeground(color);
			labelTable.put(i * (MAX_SLIDER/SLIDER_LABELS), tick);
		}
		zoomSlider.setLabelTable(labelTable);
    }

	/**
	 * Converts the RHO. This means convert the slider value
	 * into a rho that is between the min & max of the MapDisplay.
	 * This will update the rho value and hence redraw map.
	 */
	private double calculateRHO() {

		// Change scale of map based on slider position.
		double sliderRatio = (double)zoomSlider.getValue()/MAX_SLIDER;
		Range rhoRange = marsMap.getRhoRange();
						
		// Rho is the slider ratio applied to the min & max
		return rhoRange.min() + ((rhoRange.max() - rhoRange.min()) * sliderRatio);
	}

	/**
	 * Resets map view to the simulator home default location and zoom.
	 */
	public void resetView() {
		if (marsMap == null) {
			return;
		}
		zoomSlider.setValue(DEFAULT_ZOOM_SLIDER);
		showMap(DEFAULT_MAP_CENTER, calculateRHO());
	}

	/**
	 * The mouse wheel has moved.
	 */	
	@Override
	public void mouseWheelMoved(MouseWheelEvent e) {
		UXDiagnostics.markOnce("ui.map.first_interaction", "ui.map.first_interaction", "type=wheel");
		double movement = e.getPreciseWheelRotation();
		// Note: limiting the mouse movement to incrementing or decrementing 1 only
		// to lower the need of having to render a new map excessively		
		if (movement > 0) {
			// Move mouse wheel rotated down, thus moving down zoom slider.
			zoomSlider.setValue(zoomSlider.getValue() - 1);
		}
		else if (movement < 0) {
			// Move mouse wheel rotated up, thus moving up zoom slider.
			zoomSlider.setValue(zoomSlider.getValue() + 1);
		}
	}

	/**
	 * Gets the map resolution.
	 * 
	 * @return
	 */
	public int getMapResolution() {
		return marsMap.getResolution();
	}
	
	/*
	 * Sets up the mouse dragging capability.
	 */
	private int clampToPanel(int coordinate, int maxExclusive) {
		if (maxExclusive <= 1) {
			return 0;
		}
		return Math.max(0, Math.min(coordinate, maxExclusive - 1));
	}
	
	public void setMouseDragger() {

		// Detect the mouse scroll
		addMouseWheelListener(this);
		
		// Note: need navWin prior to calling addMouseMotionListener()
		addMouseMotionListener(new MouseAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				if ((dragButtonMask & InputEvent.BUTTON1_DOWN_MASK) == 0) {
					return;
				}
				UXDiagnostics.markOnce("ui.map.first_interaction", "ui.map.first_interaction", "type=drag");
				int x = clampToPanel(e.getX(), getWidth());
				int y = clampToPanel(e.getY(), getHeight());
				int dx = dragx - x;
				int dy = dragy - y;

				if ((dx != 0 || dy != 0) && centerCoords != null && marsMap != null) {
					
					mouseDragging = true;
					registerPanShift(dx, dy);
					
					// Update the centerCoords while dragging
					centerCoords = centerCoords.convertRectIntToSpherical(dx, dy, marsMap.getRho());
					// Coalesce redraw requests while dragging to avoid repaint storms.
					updateDisplay(getRho());
				}

				dragx = x;
				dragy = y;
				setCursor(new Cursor(Cursor.MOVE_CURSOR));
				startDragHintAnimation();

			}

			@Override
			public void mouseMoved(MouseEvent e) {
				if (!mouseDragging) {
					setCursor(getDragGripCursor());
					showDragReadyHint();
				}
			}
		});

		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				dragButtonMask = 0;
				if (e.getButton() != MouseEvent.BUTTON1) {
					return;
				}
				UXDiagnostics.markOnce("ui.map.first_interaction", "ui.map.first_interaction", "type=press");
				dragButtonMask = e.getModifiersEx();
				dragx = clampToPanel(e.getX(), getWidth());
				dragy = clampToPanel(e.getY(), getHeight());

				mouseDragging = true;
				
				setCursor(new Cursor(Cursor.MOVE_CURSOR));
				stopDragHintAnimation();
				showDragHint(DRAG_ACTIVE_HINTS_TEXT[0]);
				startDragHintAnimation();
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if ((dragButtonMask & InputEvent.BUTTON1_DOWN_MASK) == 0) {
					return;
				}
				dragx = 0;
				dragy = 0;
				dragButtonMask = 0;
					
				mouseDragging = false;
				requestHotspotRefresh();
				stopDragHintAnimation();
				if (contains(e.getPoint())) {
					setCursor(getDragGripCursor());
					showDragHandoffHint();
				}
				else {
					setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
				}
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				if (mouseDragging || mapError || (marsMap == null) || (centerCoords == null)) {
					return;
				}
				if ((e.getClickCount() == 2) && SwingUtilities.isLeftMouseButton(e)) {
					centerCoords = getMouseCoordinates(e.getX(), e.getY());
					updateDisplay(getRho());
					showDragFlashHint(DRAG_CENTER_HINT);
					requestHotspotRefresh();
				}
			}

			@Override
			public void mouseEntered(MouseEvent e) {
				setCursor(getDragGripCursor());
				showDragReadyHint();
			}

			@Override
			public void mouseExited(MouseEvent e) {
				if (!mouseDragging) {
					setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
				}
			}
		});
	}

	public boolean isChanging() {
		return mouseDragging;
	}
	
	/**
	 * Adds a new map layer.
	 * 
	 * @param newLayer the new map layer.
	 */
	public void addMapLayer(MapLayer newLayer) {
		if (newLayer == null) {
			throw new IllegalArgumentException("newLayer is null");
		}

		if (mapLayers.stream().filter(ml -> ml.layer.equals(newLayer)).findFirst().isEmpty()) {
			mapLayers.add(new LayerControl(newLayer));
			invalidateAllLayerTiles();
			requestHotspotRefresh();
		}
	}

	/**
	 * Change visibility of a map layer.
	 * 
	 * @param layer the map layer.
	 * @param visible  the visibility of the map layer.
	 */
	public void setVisibleMapLayer(MapLayer layer, boolean visible) {
		if (layer == null) {
			throw new IllegalArgumentException("layer is null");
		}
		var found = mapLayers.stream().filter(ml -> ml.layer.equals(layer)).findFirst().orElse(null);
		if (found != null) {
			found.visible = visible;
			invalidateLayer(found.layer);
			requestHotspotRefresh();
			repaint();
		}
		else {
			logger.warning("Can't find layer for visibility: " + layer.getClass().getSimpleName());
		}
	}

	/**
	 * Checks if map has a map layer.
	 * 
	 * @param layer the map layer.
	 * @return true if map has the map layer.
	 */
	public boolean isLayerVisible(MapLayer layer) {
		return mapLayers.stream().filter(ml -> ml.layer.equals(layer)).findFirst().map(ml -> ml.visible).orElse(false);
	}
	   
	/**
	 * Gets the current map type instance.
	 * 
	 * @return MapMetaData
	 */
	public MapMetaData getMapMetaData() {
		return marsMap.getMapMetaData();
	}

	/**
	 * Gets the new map type instance.
	 * 
 	 * @param newMapType
	 * @return MapMetaData
	 */
	public MapMetaData getNewMapMetaData(String newMapType) {
		return MapDataFactory.getMapMetaData(newMapType);
	}
	
	public MapDisplay getMap() {
		return marsMap;
	}

	/**
	 * Loads the new map type.
	 * 
	 * @param mapStringType
	 * @param res
	 * @return Display was updated immediately
	 */
	public boolean loadMap(String newMapString, int res) {
		var mapmeta = MapDataFactory.getMapMetaData(newMapString);
		if (mapmeta == null) {
			logger.severe("No map meta with id " + newMapString);
			return false;
		}
		beginProgressiveMapLoad(mapmeta.getDescription(), res);

		var newMapData = mapmeta.getData(res, this::loadCompleted);
		if (newMapData.getStatus() == MapState.LOADED) {
			// It is ready
			createMapDisplay(newMapData);
			return true;
		}

		// Wait for this map to load
		setStatusLabel("Loading " + mapmeta.getDescription() + " level:" + res + "...");
		return false;
	}

	/**
	 * Callback when an async map data load is completed.
	 * @param md MapData loaded
	 */
	private void loadCompleted(MapData md) {
		var state = md.getStatus();
		if (state == MapState.LOADED) {
			// Background map is done so display it
			createMapDisplay(md);
		}
		else if (state == MapState.FAILED) {
			logger.warning("Background loading failed");
			progressiveMapLoadActive = false;
			setStatusLabel("Failed to load map data for " + md.getMetaData().getDescription());
		}
	}

	private void createMapDisplay(MapData newMapData) {
		marsMap = new CannedMarsMap(this, newMapData);
		resetLayerCachesForNewView();
		requestHotspotRefresh();
		UXDiagnostics.markDuration("ui.map.data_ready", progressiveMapLoadStartNanos,
				"map=" + progressiveMapLoadLabel + ", resolution=" + newMapData.getResolution());
		setStatusLabel("Rendering map layers... 0%");

		// Apply the current user's Zoom to the new map; this will redraw map if the Panel is sized
		if (getWidth() > 0) {
			setRho(calculateRHO());
		}
	}

	public Coordinates getCenterLocation() {
		return centerCoords;
	}
	
	/**
	 * Get the center point in the panel
	 * @return
	 */
	public IntPoint getCenterPoint() {
		return new IntPoint(getWidth()/2, getHeight()/2);

	}

	/**
	 * Show the map centred at newCenter, regenerating if necessary.
	 * @param newCenter
	 */
	public void showMap(Coordinates newCenter) {
		showMap(newCenter, getRho());
	}
	
	/**
	 * Displays map at given center, regenerating if necessary.
	 *
	 * @param newCenter the center location for the globe
	 * @param rho
	 */
	private void showMap(Coordinates newCenter, double rho) {
		if (newCenter == null) 
			return;
		
		boolean recreateMap = false;
		if (centerCoords == null
			|| rho != getRho()
			|| !centerCoords.equals(newCenter)
			) {
				recreateMap = true;
				centerCoords = newCenter;
		}
			
		if (recreateMap) {
			requestHotspotRefresh();
			updateDisplay(rho);
		}
	}

	/**
	 * Sets the benchmark view synchronously so headless runs avoid worker
	 * scheduling jitter.
	 *
	 * @param newCenter new center to render
	 * @param rho       target rho
	 */
	public void benchmarkSetView(Coordinates newCenter, double rho) {
		if ((newCenter == null) || (marsMap == null)) {
			return;
		}

		centerCoords = newCenter;
		var size = getSize();
		if ((size.width > 0) && (size.height > 0)) {
			marsMap.drawMap(centerCoords, rho, size);
		}
		resetLayerCachesForNewView();
		requestHotspotRefresh();
	}

	/**
	 * Pans the benchmark view by pixels while preserving map tile-shift behavior.
	 *
	 * @param dx pan delta in X pixels
	 * @param dy pan delta in Y pixels
	 */
	public void benchmarkPanByPixels(int dx, int dy) {
		if ((dx == 0) && (dy == 0)) {
			return;
		}
		if ((centerCoords == null) || (marsMap == null)) {
			return;
		}

		registerPanShift(dx, dy);
		centerCoords = centerCoords.convertRectIntToSpherical(dx, dy, marsMap.getRho());
		var size = getSize();
		if ((size.width > 0) && (size.height > 0)) {
			marsMap.drawMap(centerCoords, marsMap.getRho(), size);
		}
		requestHotspotRefresh();
	}
	
	/**		
	 * Updates the map display.
	 * 
	 * @return Map displayed was changed
	 */
	public void updateDisplay() {
		updateDisplay(getRho());
	}

	/**
	 * Requests a display refresh while coalescing bursts of calls into one EDT cycle.
	 */
	public void requestDisplayRefresh() {
		if (benchmarkSynchronousMode) {
			updateDisplay();
			return;
		}

		if (displayRefreshQueued.compareAndSet(false, true)) {
			SwingUtilities.invokeLater(() -> {
				try {
					updateDisplay();
				}
				finally {
					displayRefreshQueued.set(false);
				}
			});
		}
	}

	/**
	 * Updates the display on a thread.
	 * 
	 * @param rho
	 */
	private void updateDisplay(double rho) {
		if (benchmarkSynchronousMode) {
			if (marsMap != null) {
				renderMap(rho);
			}
			return;
		}

		if ((executor == null) || (marsMap == null) || executor.isShutdown() || executor.isTerminated()) {
			return;
		}
		queuedRho = rho;
		renderQueued.set(true);
		scheduleRenderWorker();
	}

	/**
	 * Schedules the background render worker if not already running.
	 */
	private void scheduleRenderWorker() {
		if (renderWorkerRunning.compareAndSet(false, true)) {
			executor.execute(this::runPendingRenders);
		}
	}

	/**
	 * Runs all queued render requests, always applying the latest request.
	 */
	private void runPendingRenders() {
		try {
			do {
				renderQueued.set(false);
				renderMap(queuedRho);
			}
			while (renderQueued.get());
		}
		finally {
			renderWorkerRunning.set(false);
			if (renderQueued.get()) {
				scheduleRenderWorker();
			}
		}
	}

	/**
	 * Draws the surface map for the latest request.
	 */
	private void renderMap(double rho) {
		try {
			mapError = false;

			if (centerCoords == null) {
				logger.severe("centerCoords is null.");
				centerCoords = new Coordinates(HALF_PI, 0);
			}
			if (rho == 0D) {
				// It happens at the start of the sim.
				if (marsMap == null) {
					return;
 				}
				rho = marsMap.getRhoDefault();
				logger.fine("RHO requested is zero, using default " + rho);
			}
			
			// Add some debug
			if (mapDetails != null) {
				var range = marsMap.getRhoRange();
				String buf = "id: " + marsMap.getMapMetaData().getId() 
							+ "  res:" + marsMap.getResolution()
							+ "  range: " + StyleManager.DECIMAL_PLACES2.format(range.min())
							+ "->" + StyleManager.DECIMAL_PLACES2.format(range.max())
							+ "  rho: " + StyleManager.DECIMAL_PLACES2.format(rho);
				mapDetails.setText(buf);
			}

			var sz = getSize();
			if ((sz.getWidth() > 0) && (sz.getHeight() > 0)) {
				marsMap.drawMap(centerCoords, rho, sz);
			}
			
			repaint();
			
		}
		catch (Exception e) {
			mapError = true;
			mapErrorMessage = e.getMessage();
			logger.log(Level.WARNING, "Can't draw surface map: " + e);
		}
	}
	
	@Override	
	public void paintComponent(Graphics g) {
        super.paintComponent(g);

		Graphics2D g2d = (Graphics2D) g.create();
		boolean trackFrame = !mapError;
		long frameStartNanos = (trackFrame ? System.nanoTime() : 0L);
		boolean highQualityHints = shouldUseQualityHints();
		
		RenderProfile.applyMap(g2d, highQualityHints);
		Object oldRenderingHint = g2d.getRenderingHint(RenderingHints.KEY_RENDERING);

		if (marsMap == null && !progressiveMapLoadActive && !mapError) {
			// First paint with no user-defined map. This is a safe fallback only.
			loadMap(MapDataFactory.DEFAULT_MAP_TYPE, 0);
			logger.fine("MarsMap is null, loading requested.");
		}

		if (mapError) {
			// Draw error message
			if (mapErrorMessage == null)
				mapErrorMessage = "Null Map";
			drawCenteredMessage(mapErrorMessage, g2d);
		}
		else {
			// Paint black background
			g2d.setColor(Color.BLACK);

			var size = getSize();
			
			g2d.fillRect(0, 0, (int)size.getWidth(), (int)size.getHeight());
		
				if ((centerCoords != null) && marsMap != null) {
					Image mapImage = marsMap.getMapImage();
					if (mapImage != null) {
						Object oldInterpolation = g2d.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
						Object oldDither = g2d.getRenderingHint(RenderingHints.KEY_DITHERING);
						Object oldAlphaInterpolation = g2d.getRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION);
						g2d.setRenderingHint(RenderingHints.KEY_RENDERING, highQualityHints
								? RenderingHints.VALUE_RENDER_QUALITY
								: RenderingHints.VALUE_RENDER_SPEED);
						Object interpolation = highQualityHints ? RenderingHints.VALUE_INTERPOLATION_BICUBIC
																					   : RenderingHints.VALUE_INTERPOLATION_BILINEAR;
						g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolation);
						g2d.setRenderingHint(RenderingHints.KEY_DITHERING, RenderingHints.VALUE_DITHER_ENABLE);
						g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
								highQualityHints
								? RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
								: RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED);
						g2d.drawImage(mapImage, 0, 0, this);  
						g2d.setRenderingHint(RenderingHints.KEY_DITHERING, oldDither);
						g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterpolation);
						g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, oldAlphaInterpolation);
					}
					else {
						updateDisplay(calculateRHO());
					}

					long now = System.currentTimeMillis();
					long frameIndex = ++paintFrameCounter;
					updateLayerTilesForCurrentView(size, now, frameIndex);
					drawVisibleLayerCaches(g2d);
					drawReadabilityGuides(g2d, size);
					drawMapVignette(g2d, size);
					drawCenterGuide(g2d, size);
					refreshHotspotsIfNeeded(size, now, frameIndex);
				
					g2d.setBackground(Color.BLACK);
				}
			else {
				drawCenteredMessage("Loading Map Data", g2d);

				logger.fine("Paint skipped " + 
						((centerCoords == null) ? "centerCoords is null. " : "") +
						((marsMap == null) ? "marsMap is null. " : "")
						);
			}
		}
	
		g2d.setRenderingHint(RenderingHints.KEY_RENDERING, oldRenderingHint);
		g2d.dispose();
		if (trackFrame && (centerCoords != null) && (marsMap != null)) {
			recordFrameTiming(System.nanoTime() - frameStartNanos);
		}
    }

	private synchronized void registerPanShift(int dx, int dy) {
		pendingPanShiftX += dx;
		pendingPanShiftY += dy;
	}

	private synchronized PanShift consumePanShift() {
		int dx = pendingPanShiftX;
		int dy = pendingPanShiftY;
		pendingPanShiftX = 0;
		pendingPanShiftY = 0;
		return new PanShift(dx, dy, (dx != 0) || (dy != 0));
	}

	private void resetLayerCachesForNewView() {
		cachedViewWidth = -1;
		cachedViewHeight = -1;
		cachedCenterPhi = Double.NaN;
		cachedCenterTheta = Double.NaN;
		cachedViewRho = Double.NaN;
		pendingPanShiftX = 0;
		pendingPanShiftY = 0;
		adaptiveHotspotRefreshIntervalMs = HOTSPOT_REFRESH_INTERVAL_MS;
		adaptiveHotspotFrameStride = 1;
		invalidateAllLayerTiles();
	}

	/**
	 * Invalidates all cached layer tiles.
	 */
	public void invalidateAllLayerTiles() {
		if (layerRenderCaches == null) {
			return;
		}
		for (var cache : layerRenderCaches.values()) {
			cache.markAllDirty();
		}
	}

	/**
	 * Invalidates one layer cache so all its tiles are rebuilt on next paint.
	 */
	public void invalidateLayer(MapLayer layer) {
		if ((layer == null) || (layerRenderCaches == null)) {
			return;
		}
		var cache = layerRenderCaches.get(layer);
		if (cache != null) {
			cache.markAllDirty();
		}
	}

	private void updateLayerTilesForCurrentView(Dimension size, long now, long frameIndex) {
		if ((mapLayers == null) || (size.width <= 0) || (size.height <= 0) || (centerCoords == null) || (marsMap == null)) {
			return;
		}

		syncLayerRenderCaches(size);
		if ((layerRenderCaches == null) || layerRenderCaches.isEmpty()) {
			return;
		}
		applyAdaptiveLayerBudget();

		boolean viewChanged = hasViewChanged(size);
		PanShift panShift = consumePanShift();
		if (viewChanged) {
			if (canApplyPanShift(panShift, size)) {
				shiftLayerCaches(panShift.dx, panShift.dy, size);
				markExposedTilesDirty(panShift.dx, panShift.dy, size);
			}
			else {
				invalidateAllLayerTiles();
			}
			updateCachedViewSignature(size);
		}

		for (LayerControl control : mapLayers) {
			var cache = layerRenderCaches.get(control.layer);
			if ((cache != null) && cache.isRefreshDue(now)) {
				cache.markAllDirty();
				cache.touchRefresh(now);
			}
		}
		recordLayerCacheStateForBenchmark();

		for (LayerControl control : mapLayers) {
			if (!control.visible) {
				continue;
			}
			var cache = layerRenderCaches.get(control.layer);
			var adaptive = (layerAdaptiveByLayer != null ? layerAdaptiveByLayer.get(control.layer) : null);
			if ((adaptive != null) && !adaptive.shouldRenderFrame(frameIndex)) {
				continue;
			}
			if ((cache != null) && cache.hasDirtyTiles()) {
				renderDirtyTilesForLayer(cache, size, frameIndex, adaptive);
			}
		}
		updateProgressiveMapLoadingStatus();
	}

	private void recordLayerCacheStateForBenchmark() {
		if (!benchmarkCaptureEnabled || (mapLayers == null) || (layerRenderCaches == null)) {
			return;
		}

		long hitTiles = 0L;
		long missTiles = 0L;
		for (LayerControl control : mapLayers) {
			if (!control.visible) {
				continue;
			}

			var cache = layerRenderCaches.get(control.layer);
			if ((cache == null) || (cache.dirtyTiles == null) || (cache.dirtyTiles.length == 0)) {
				continue;
			}

			int totalTiles = cache.dirtyTiles.length;
			int dirtyTiles = Math.max(0, cache.dirtyCount);
			missTiles += dirtyTiles;
			hitTiles += Math.max(0, totalTiles - dirtyTiles);
		}

		recordBenchmarkCacheTiles(hitTiles, missTiles);
	}

	private void drawVisibleLayerCaches(Graphics2D g2d) {
		if ((mapLayers == null) || (layerRenderCaches == null)) {
			return;
		}

		boolean highQualityHints = shouldUseQualityHints();
		Object oldInterpolation = g2d.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
		Object oldAlphaInterpolation = g2d.getRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION);
		Object oldRenderingHint = g2d.getRenderingHint(RenderingHints.KEY_RENDERING);
		Composite oldComposite = g2d.getComposite();
		Object oldAntialiasing = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		Object oldTextAntialiasing = g2d.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
		Object oldFractionalMetrics = g2d.getRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS);

		float layerAlpha = progressiveMapLoadActive ? 0.90f : 1.0f;
		g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, layerAlpha));
		g2d.setRenderingHint(RenderingHints.KEY_RENDERING,
				highQualityHints ? RenderingHints.VALUE_RENDER_QUALITY : RenderingHints.VALUE_RENDER_SPEED);
		g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
				highQualityHints ? RenderingHints.VALUE_INTERPOLATION_BICUBIC : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,
				highQualityHints
				? RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY
				: RenderingHints.VALUE_ALPHA_INTERPOLATION_SPEED);
		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g2d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,
				highQualityHints ? RenderingHints.VALUE_FRACTIONALMETRICS_ON
						: RenderingHints.VALUE_FRACTIONALMETRICS_OFF);

		for (LayerControl control : mapLayers) {
			if (!control.visible) {
				continue;
			}

			var cache = layerRenderCaches.get(control.layer);
			if ((cache != null) && (cache.image != null)) {
				g2d.drawImage(cache.image, 0, 0, this);
			}
		}

		g2d.setComposite(oldComposite);
		g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterpolation);
		g2d.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, oldAlphaInterpolation);
		g2d.setRenderingHint(RenderingHints.KEY_RENDERING, oldRenderingHint);
		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAntialiasing);
		g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, oldTextAntialiasing);
		g2d.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, oldFractionalMetrics);
	}

	private void refreshHotspotsIfNeeded(Dimension size, long now, long frameIndex) {
		if ((mapLayers == null) || (centerCoords == null) || (marsMap == null) || (size == null)) {
			return;
		}

		boolean collectHotspots = shouldCollectHotspots(now, frameIndex);
		if (!collectHotspots) {
			return;
		}

		List<MapHotspot> currentHotspots = new ArrayList<>();
		Graphics2D hotspotGraphics = getHotspotGraphics();
		try {
			for (LayerControl control : mapLayers) {
				if (!control.visible) {
					continue;
				}

				var layerHotspots = invokeLayer(control.layer, centerCoords, marsMap, hotspotGraphics, size, true);
				if (layerHotspots != null) {
					for (MapHotspot hotspot : layerHotspots) {
						if (hotspot != null) {
							currentHotspots.add(hotspot);
						}
					}
				}
			}
		}
		finally {
			hotspotGraphics.dispose();
		}

		hotspots = currentHotspots;
		lastHotspotRefreshTime = now;
		hotspotRefreshRequested = false;
		progressiveHotspotWarmupDone = true;
		updateProgressiveMapLoadingStatus();
	}

	private Graphics2D getHotspotGraphics() {
		if (hotspotScratch == null) {
			hotspotScratch = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		}
		var graphics = hotspotScratch.createGraphics();
		graphics.setComposite(AlphaComposite.Src);
		graphics.setColor(new Color(0, 0, 0, 0));
		graphics.fillRect(0, 0, 1, 1);
		graphics.setClip(0, 0, 1, 1);
		return graphics;
	}

	private void drawMapVignette(Graphics2D g2d, Dimension size) {
		if ((g2d == null) || (size == null) || (size.width <= 0) || (size.height <= 0)) {
			return;
		}

		float centerX = size.width / 2F;
		float centerY = size.height / 2F;
		float radius = Math.max(size.width, size.height) * 0.75F;
		float fadeMultiplier = progressiveMapLoadActive ? 0.75F : 1F;
		float glowRadius = Math.min(size.width, size.height) * MAP_GLOW_RADIUS_SCALE;
		double mapScale = ((marsMap != null) && (marsMap.getRhoDefault() > 0D))
				? (marsMap.getRho() / marsMap.getRhoDefault())
				: 1D;
		float zoomDarkenBias = 1F;
		if (zoomEdgeDarkeningEnabled && (mapScale < MAP_ZOOM_DARKEN_THRESHOLD)) {
			float range = MAP_ZOOM_DARKEN_THRESHOLD - MAP_ZOOM_DARKEN_MIN;
			float zoomBlend = (float) ((MAP_ZOOM_DARKEN_THRESHOLD - mapScale) / Math.max(range, 0.0001F));
			zoomDarkenBias = 1F
					+ (MAP_ZOOM_DARKEN_STRENGTH * (float) Math.max(0D, Math.min(1D, zoomBlend)));
		}

		float[] fractions = {0F, 0.55F, 1F};
		float edgeAlpha = Math.min(255F, 180F * MAP_VIGNETTE_ALPHA * fadeMultiplier * zoomDarkenBias);
		Color[] colors = {
				new Color(0, 0, 0, 0),
				new Color(0, 0, 0, 0),
				new Color(0, 0, 0, Math.round(edgeAlpha))
		};
		float[] glowFractions = {0F, 0.22F, 0.62F, 1F};
		float glowAlpha = Math.min(1F, MAP_GLOW_ALPHA * fadeMultiplier);
		float centerGlow = Math.max(0F, Math.min(255F, 255F * glowAlpha * MAP_GLOW_CENTER_ALPHA_FACTOR));
		float midGlow = Math.max(0F, Math.min(255F, 255F * glowAlpha * MAP_GLOW_MID_ALPHA_FACTOR));
		float edgeGlow = Math.max(0F, Math.min(255F, midGlow * 0.4F));
		Color[] glowColors = {
				new Color(MAP_GLOW_CENTER_RED, MAP_GLOW_CENTER_GREEN, MAP_GLOW_CENTER_BLUE, Math.round(centerGlow)),
				new Color(MAP_GLOW_MID_RED, MAP_GLOW_MID_GREEN, MAP_GLOW_MID_BLUE, Math.round(midGlow)),
				new Color(MAP_GLOW_MID_RED, MAP_GLOW_MID_GREEN, MAP_GLOW_MID_BLUE, Math.round(edgeGlow)),
				new Color(MAP_GLOW_MID_RED, MAP_GLOW_MID_GREEN, MAP_GLOW_MID_BLUE, 0)
		};

		Paint previousPaint = g2d.getPaint();
		Composite previousComposite = g2d.getComposite();
		Object oldRenderingHint = g2d.getRenderingHint(RenderingHints.KEY_RENDERING);
		try {
			g2d.setPaint(new RadialGradientPaint(centerX, centerY, radius, fractions, colors));
			g2d.setComposite(AlphaComposite.SrcOver);
			g2d.fillRect(0, 0, size.width, size.height);

			g2d.setPaint(new RadialGradientPaint(centerX, centerY, glowRadius, glowFractions, glowColors));
			g2d.setComposite(AlphaComposite.SrcOver);
			g2d.fillRect(0, 0, size.width, size.height);
		}
		finally {
			g2d.setRenderingHint(RenderingHints.KEY_RENDERING, oldRenderingHint);
			g2d.setPaint(previousPaint);
			g2d.setComposite(previousComposite);
		}
	}

	private void drawReadabilityGuides(Graphics2D g2d, Dimension size) {
		if ((g2d == null) || (size == null) || (size.width <= 0) || (size.height <= 0)) {
			return;
		}

		double mapScale = ((marsMap != null) && (marsMap.getRhoDefault() > 0D)) ? (marsMap.getRho() / marsMap.getRhoDefault()) : 1D;
		if (mapScale < MAP_READER_GUIDE_MIN_SCALE) {
			return;
		}

		double rho = marsMap != null ? marsMap.getRho() : 0D;
		if (rho == 0D || centerCoords == null) {
			return;
		}

		double lonStepDeg = (mapScale >= 2D ? 30D : 45D);
		double latStepDeg = (mapScale >= 2D ? 15D : 30D);

		Composite oldComposite = g2d.getComposite();
		Paint oldPaint = g2d.getPaint();
		Object oldStroke = g2d.getStroke();
		Object oldHint = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);

		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d.setComposite(AlphaComposite.SrcOver);
		g2d.setPaint(MAP_READER_GUIDE_COLOR);
		g2d.setStroke(new java.awt.BasicStroke(1F, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND,
				1F, new float[] { 3F, 5F }, 0F));

		int widthHalf = size.width / 2;
		int heightHalf = size.height / 2;
		// Meridians, every lonStepDeg around the globe.
		for (double lon = -180D; lon <= 180D; lon += lonStepDeg) {
			double lonRad = Math.toRadians(lon);
			int maxPoints = (int) (180D / MAP_READER_GUIDE_DENSITY) + 1;
			int[] x = new int[maxPoints];
			int[] y = new int[maxPoints];
			int count = 0;
			for (double lat = -90D; lat <= 90D; lat += MAP_READER_GUIDE_DENSITY) {
				double phi = Math.toRadians(90D - lat);
				var point = centerCoords.findRectPosition(new Coordinates(phi, lonRad), rho, widthHalf, 0,
							heightHalf, 0);
				x[count] = point.getiX();
				y[count] = point.getiY();
				count++;
			}
			g2d.drawPolyline(x, y, count);
		}

		// Equally spaced parallels, emphasis on Equator.
		g2d.setPaint(MAP_READER_GUIDE_EMPHASIS);
		for (double lat = -60D; lat <= 60D; lat += latStepDeg) {
			if (Math.abs(lat) < 1D) {
				g2d.setStroke(new java.awt.BasicStroke(1F, java.awt.BasicStroke.CAP_ROUND,
						java.awt.BasicStroke.JOIN_ROUND));
			}
			else {
				g2d.setStroke(new java.awt.BasicStroke(1F, java.awt.BasicStroke.CAP_ROUND,
						java.awt.BasicStroke.JOIN_ROUND, 1F, new float[] { 1F, 5F }, 0F));
			}

			int maxPoints = (int) (360D / MAP_READER_GUIDE_DENSITY) + 1;
			int[] x = new int[maxPoints];
			int[] y = new int[maxPoints];
			int count = 0;
			double phi = Math.toRadians(90D - lat);
			for (double lon = -180D; lon <= 180D; lon += MAP_READER_GUIDE_DENSITY) {
				double lonRad = Math.toRadians(lon);
				var point = centerCoords.findRectPosition(new Coordinates(phi, lonRad), rho, widthHalf, 0,
							heightHalf, 0);
				x[count] = point.getiX();
				y[count] = point.getiY();
				count++;
			}
			g2d.drawPolyline(x, y, count);
		}

		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldHint);
		g2d.setPaint(oldPaint);
		g2d.setComposite(oldComposite);
		g2d.setStroke(oldStroke);
	}

	private void drawCenterGuide(Graphics2D g2d, Dimension size) {
		if ((g2d == null) || (size == null) || (size.width <= 0) || (size.height <= 0)) {
			return;
		}

		float centerX = size.width / 2F;
		float centerY = size.height / 2F;
		float base = Math.min(size.width, size.height);
		float armLength = Math.max(10F, base * 0.015F);
		float ringRadius = Math.max(10F, base * 0.025F);
		float gap = armLength * 0.8F;

		Object oldHint = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		Composite oldComposite = g2d.getComposite();
		Paint oldPaint = g2d.getPaint();
		Object oldStroke = g2d.getStroke();

		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d.setPaint(MAP_CENTER_GUIDE_COLOR);
		g2d.setComposite(AlphaComposite.SrcOver);
		g2d.setStroke(new java.awt.BasicStroke(MAP_CENTER_GUIDE_STROKE_WIDTH, java.awt.BasicStroke.CAP_ROUND,
				java.awt.BasicStroke.JOIN_ROUND));

		g2d.drawLine(Math.round(centerX - armLength - gap), Math.round(centerY), Math.round(centerX - gap), Math.round(centerY));
		g2d.drawLine(Math.round(centerX + gap), Math.round(centerY), Math.round(centerX + armLength + gap), Math.round(centerY));
		g2d.drawLine(Math.round(centerX), Math.round(centerY - armLength - gap), Math.round(centerX), Math.round(centerY - gap));
		g2d.drawLine(Math.round(centerX), Math.round(centerY + gap), Math.round(centerX), Math.round(centerY + armLength + gap));

		g2d.setPaint(MAP_CENTER_GUIDE_RING_COLOR);
		float ringInset = ringRadius * 0.5F;
		g2d.drawOval(Math.round(centerX - ringRadius), Math.round(centerY - ringRadius),
				Math.round(ringRadius * 2F), Math.round(ringRadius * 2F));
		g2d.drawOval(Math.round(centerX - ringInset), Math.round(centerY - ringInset),
				Math.round(ringInset * 2F), Math.round(ringInset * 2F));

		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldHint);
		g2d.setComposite(oldComposite);
		g2d.setPaint(oldPaint);
		g2d.setStroke(oldStroke);
	}

	private void syncLayerRenderCaches(Dimension size) {
		if (layerRenderCaches == null) {
			layerRenderCaches = new IdentityHashMap<>();
		}
		if (layerAdaptiveByLayer == null) {
			layerAdaptiveByLayer = new IdentityHashMap<>();
		}
		if ((mapLayers == null) || mapLayers.isEmpty()) {
			layerRenderCaches.clear();
			layerAdaptiveByLayer.clear();
			return;
		}

		tileColumns = Math.max(1, (size.width + TILE_SIZE_PX - 1) / TILE_SIZE_PX);
		tileRows = Math.max(1, (size.height + TILE_SIZE_PX - 1) / TILE_SIZE_PX);
		int tileCount = tileColumns * tileRows;

		Set<MapLayer> activeLayers = new HashSet<>();
		for (LayerControl control : mapLayers) {
			activeLayers.add(control.layer);
		}
		layerRenderCaches.entrySet().removeIf(e -> !activeLayers.contains(e.getKey()));
		layerAdaptiveByLayer.entrySet().removeIf(e -> !activeLayers.contains(e.getKey()));

		for (LayerControl control : mapLayers) {
			var cache = layerRenderCaches.computeIfAbsent(control.layer,
					layer -> new LayerRenderCache(layer, getLayerRefreshInterval(layer)));
			cache.ensureCapacity(size.width, size.height, tileCount);
			layerAdaptiveByLayer.computeIfAbsent(control.layer,
					layer -> new LayerAdaptiveState(layer, getLayerPriority(layer)));
		}
	}

	private void applyAdaptiveLayerBudget() {
		if (!ADAPTIVE_LAYER_LOD_ENABLED || (layerAdaptiveByLayer == null) || (mapLayers == null)) {
			adaptiveHotspotRefreshIntervalMs = HOTSPOT_REFRESH_INTERVAL_MS;
			adaptiveHotspotFrameStride = 1;
			return;
		}

		double smoothedFrameMs = (recentFramePaintMs > 0D ? recentFramePaintMs : FRAME_BUDGET_TARGET_MS);
		recentBudgetPressure = smoothedFrameMs / FRAME_BUDGET_TARGET_MS;
		boolean overBudget = recentBudgetPressure > (1D + FRAME_BUDGET_HYSTERESIS);
		boolean underBudget = recentBudgetPressure < (1D - FRAME_BUDGET_HYSTERESIS);

		if (underBudget) {
			for (LayerControl control : mapLayers) {
				var state = layerAdaptiveByLayer.get(control.layer);
				if (state != null) {
					state.apply(1, 1);
				}
			}
			adaptiveHotspotRefreshIntervalMs = HOTSPOT_REFRESH_INTERVAL_MS;
			adaptiveHotspotFrameStride = 1;
			return;
		}

		if (!overBudget) {
			return;
		}

		int pressureTier = getPressureTier(recentBudgetPressure);
		for (LayerControl control : mapLayers) {
			var state = layerAdaptiveByLayer.get(control.layer);
			if (state == null) {
				continue;
			}

			if (state.priority == LayerPriority.CRITICAL) {
				state.apply(1, 1);
				continue;
			}

			double recentLayerCallMs = getRecentLayerCallMs(control.layer);
			boolean expensiveLayer = recentLayerCallMs >= EXPENSIVE_LAYER_CALL_MS;
			int skipInterval = 1;
			int tileStride = 1;

			switch (state.priority) {
			case HIGH:
				skipInterval = 1 + Math.max(0, pressureTier - 1) + (expensiveLayer && pressureTier >= 3 ? 1 : 0);
				tileStride = ((pressureTier >= 3) && expensiveLayer ? 2 : 1);
				break;
			case NORMAL:
				skipInterval = 1 + pressureTier + (expensiveLayer ? 1 : 0);
				tileStride = ((pressureTier >= 2) || (expensiveLayer && pressureTier >= 1) ? 2 : 1);
				break;
			case LOW:
				skipInterval = 1 + pressureTier + (expensiveLayer ? 1 : 0);
				if (pressureTier >= 3) {
					skipInterval++;
				}
				tileStride = (pressureTier >= 1 ? 2 : 1);
				break;
			case CRITICAL:
			default:
				skipInterval = 1;
				tileStride = 1;
				break;
			}

			skipInterval = clamp(skipInterval, 1, MAX_LAYER_SKIP_INTERVAL);
			tileStride = clamp(tileStride, 1, MAX_LAYER_TILE_STRIDE);
			state.apply(skipInterval, tileStride);
		}

		adaptiveHotspotFrameStride = clamp(1 + Math.max(0, pressureTier - 1), 1, MAX_LAYER_SKIP_INTERVAL);
		adaptiveHotspotRefreshIntervalMs = HOTSPOT_REFRESH_INTERVAL_MS + (pressureTier * 120L);
	}

	private int getPressureTier(double pressure) {
		if (pressure >= 1.80D) {
			return 3;
		}
		if (pressure >= 1.45D) {
			return 2;
		}
		return 1;
	}

	private double getRecentLayerCallMs(MapLayer layer) {
		if ((layer == null) || (layerTimingByLayer == null)) {
			return 0D;
		}
		var stats = layerTimingByLayer.get(layer);
		return (stats != null ? stats.getRecentMsPerCall() : 0D);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int getIntProperty(String key, int defaultValue, int min, int max) {
		String raw = System.getProperty(key);
		if ((raw == null) || raw.isBlank()) {
			return clamp(defaultValue, min, max);
		}
		try {
			return clamp(Integer.parseInt(raw.trim()), min, max);
		}
		catch (NumberFormatException e) {
			return clamp(defaultValue, min, max);
		}
	}

	private static float getFloatProperty(String key, float defaultValue, float min, float max) {
		String raw = System.getProperty(key);
		if ((raw == null) || raw.isBlank()) {
			return clamp(defaultValue, min, max);
		}
		try {
			return clamp(Float.parseFloat(raw.trim()), min, max);
		}
		catch (NumberFormatException e) {
			return clamp(defaultValue, min, max);
		}
	}

	private boolean shouldUseQualityHints() {
		if (mouseDragging) {
			return false;
		}
		if (!ADAPTIVE_LAYER_LOD_ENABLED) {
			return true;
		}

		double pressure = (recentBudgetPressure > 0D ? recentBudgetPressure : 1D);
		return pressure <= QUALITY_HINT_MAX_PRESSURE;
	}

	private boolean hasViewChanged(Dimension size) {
		if ((centerCoords == null) || (marsMap == null)) {
			return false;
		}

		double rho = marsMap.getRho();
		double centerPhi = centerCoords.getPhi();
		double centerTheta = centerCoords.getTheta();

		return (size.width != cachedViewWidth)
				|| (size.height != cachedViewHeight)
				|| (Double.compare(rho, cachedViewRho) != 0)
				|| (Double.compare(centerPhi, cachedCenterPhi) != 0)
				|| (Double.compare(centerTheta, cachedCenterTheta) != 0);
	}

	private void updateCachedViewSignature(Dimension size) {
		if ((centerCoords == null) || (marsMap == null)) {
			return;
		}

		cachedViewWidth = size.width;
		cachedViewHeight = size.height;
		cachedViewRho = marsMap.getRho();
		cachedCenterPhi = centerCoords.getPhi();
		cachedCenterTheta = centerCoords.getTheta();
	}

	private boolean canApplyPanShift(PanShift panShift, Dimension size) {
		if ((panShift == null) || !panShift.available) {
			return false;
		}
		return (size.width == cachedViewWidth)
				&& (size.height == cachedViewHeight)
				&& (Math.abs(panShift.dx) < size.width)
				&& (Math.abs(panShift.dy) < size.height);
	}

	private void shiftLayerCaches(int dx, int dy, Dimension size) {
		if ((dx == 0) && (dy == 0)) {
			return;
		}
		for (LayerRenderCache cache : layerRenderCaches.values()) {
			if (cache.image != null) {
				shiftImage(cache.image, dx, dy, size.width, size.height);
			}
		}
	}

	private static void shiftImage(BufferedImage image, int dx, int dy, int width, int height) {
		Graphics2D g2d = image.createGraphics();
		try {
			int copyWidth = width - Math.abs(dx);
			int copyHeight = height - Math.abs(dy);
			if ((copyWidth > 0) && (copyHeight > 0)) {
				int sourceX = Math.max(0, -dx);
				int sourceY = Math.max(0, -dy);
				g2d.copyArea(sourceX, sourceY, copyWidth, copyHeight, dx, dy);
			}

			g2d.setComposite(AlphaComposite.Clear);
			if (dx > 0) {
				g2d.fillRect(0, 0, dx, height);
			}
			else if (dx < 0) {
				g2d.fillRect(width + dx, 0, -dx, height);
			}
			if (dy > 0) {
				g2d.fillRect(0, 0, width, dy);
			}
			else if (dy < 0) {
				g2d.fillRect(0, height + dy, width, -dy);
			}
		}
		finally {
			g2d.dispose();
		}
	}

	private void markExposedTilesDirty(int dx, int dy, Dimension size) {
		if (layerRenderCaches == null || layerRenderCaches.isEmpty()) {
			return;
		}
		if ((Math.abs(dx) >= size.width) || (Math.abs(dy) >= size.height)) {
			invalidateAllLayerTiles();
			return;
		}
		int width = size.width;
		int height = size.height;

		for (LayerRenderCache cache : layerRenderCaches.values()) {
			if (dx > 0) {
				markTilesDirtyRange(cache, 0, 0, dx, height, width, height);
			}
			else if (dx < 0) {
				markTilesDirtyRange(cache, width + dx, 0, -dx, height, width, height);
			}
			if (dy > 0) {
				markTilesDirtyRange(cache, 0, 0, width, dy, width, height);
			}
			else if (dy < 0) {
				markTilesDirtyRange(cache, 0, height + dy, width, -dy, width, height);
			}
		}
	}

	private void markTilesDirtyRange(LayerRenderCache cache, int x, int y, int w, int h, int width, int height) {
		if ((cache == null) || (w <= 0) || (h <= 0)) {
			return;
		}
		int x0 = Math.max(0, x);
		int y0 = Math.max(0, y);
		int x1 = Math.min(width, x + w);
		int y1 = Math.min(height, y + h);
		if ((x0 >= x1) || (y0 >= y1)) {
			return;
		}

		int tx0 = Math.max(0, x0 / TILE_SIZE_PX);
		int ty0 = Math.max(0, y0 / TILE_SIZE_PX);
		int tx1 = Math.min(tileColumns - 1, (x1 - 1) / TILE_SIZE_PX);
		int ty1 = Math.min(tileRows - 1, (y1 - 1) / TILE_SIZE_PX);

		for (int ty = ty0; ty <= ty1; ty++) {
			for (int tx = tx0; tx <= tx1; tx++) {
				cache.markTileDirty(ty * tileColumns + tx);
			}
		}
	}

	private void renderDirtyTilesForLayer(LayerRenderCache cache, Dimension size, long frameIndex,
			LayerAdaptiveState adaptive) {
		if ((cache == null) || (cache.image == null) || !cache.hasDirtyTiles()) {
			return;
		}
		if ((centerCoords == null) || (marsMap == null)) {
			return;
		}

		Graphics2D layerGraphics = cache.image.createGraphics();
		try {
			boolean highQualityHints = shouldUseQualityHints() && ((adaptive == null) || !adaptive.isThrottled());
			RenderProfile.applyMap(layerGraphics, highQualityHints);

			for (int i = 0; i < cache.dirtyTiles.length; i++) {
				if (!cache.isTileDirty(i)) {
					continue;
				}
				if ((adaptive != null) && !adaptive.shouldRenderTile(i, tileColumns, frameIndex)) {
					continue;
				}

				Rectangle tile = getTileBounds(i, size);
				layerGraphics.setComposite(AlphaComposite.Clear);
				layerGraphics.fillRect(tile.x, tile.y, tile.width, tile.height);
				layerGraphics.setComposite(AlphaComposite.SrcOver);
				layerGraphics.setClip(tile.x, tile.y, tile.width, tile.height);
				invokeLayer(cache.layer, centerCoords, marsMap, layerGraphics, size, false);
				cache.clearTileDirty(i);
			}
			layerGraphics.setClip(null);
		}
		finally {
			layerGraphics.dispose();
		}
	}

	private Rectangle getTileBounds(int tileIndex, Dimension size) {
		int tx = tileIndex % tileColumns;
		int ty = tileIndex / tileColumns;

		int x = tx * TILE_SIZE_PX;
		int y = ty * TILE_SIZE_PX;
		int w = Math.min(TILE_SIZE_PX, size.width - x);
		int h = Math.min(TILE_SIZE_PX, size.height - y);
		return new Rectangle(x, y, Math.max(0, w), Math.max(0, h));
	}

	private static LayerPriority getLayerPriority(MapLayer layer) {
		if ((layer instanceof UnitMapLayer) || (layer instanceof StateReactiveVfxMapLayer)) {
			return LayerPriority.CRITICAL;
		}
		if ((layer instanceof NavpointMapLayer) || (layer instanceof VehicleTrailMapLayer) || (layer instanceof ShadingMapLayer)) {
			return LayerPriority.HIGH;
		}
		if ((layer instanceof MineralMapLayer)
				|| (layer instanceof LandmarkMapLayer)
				|| (layer instanceof ExploredSiteMapLayer)) {
			return LayerPriority.LOW;
		}
		return LayerPriority.NORMAL;
	}

	private static long getLayerRefreshInterval(MapLayer layer) {
		if ((layer instanceof UnitMapLayer)
				|| (layer instanceof VehicleTrailMapLayer)
				|| (layer instanceof NavpointMapLayer)
				|| (layer instanceof StateReactiveVfxMapLayer)) {
			return DYNAMIC_LAYER_REFRESH_INTERVAL_MS;
		}
		if (layer instanceof ShadingMapLayer) {
			return SHADING_LAYER_REFRESH_INTERVAL_MS;
		}
		return 0L;
	}

	/**
	 * Draws a message string in the center of the map panel.
	 * 
	 * @param message the message string
	 * @param g       the graphics context
	 */
	private void drawCenteredMessage(String message, Graphics g) {
		if ((message == null) || (message.isBlank())) {
			return;
		}
		
		Graphics2D g2d = (Graphics2D) g;
		Object oldAA = g2d.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		Object oldTextAA = g2d.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
		
		// Set message color
		g2d.setColor(new Color(0, 0, 0, 140));
		Font messageFont = new Font("SansSerif", Font.BOLD, 25);
		g2d.setFont(messageFont);
		FontMetrics messageMetrics = getFontMetrics(messageFont);
		int msgHeight = messageMetrics.getHeight();
		int msgWidth = messageMetrics.stringWidth(message);
		int x = ((getWidth() - msgWidth) / 2);
		int y = ((getHeight() + msgHeight) / 2);
		g2d.drawString(message, x + 1, y + 1);

		g2d.setColor(Color.green);
		g2d.drawString(message, x, y);

		g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, oldAA);
		g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, oldTextAA);
	}

	/**
	 * Gets the true surface lat and lon coordinates of the mouse pointer.
	 * 
	 * @param x
	 * @param y
	 * @return
	 */
    public Coordinates getMouseCoordinates(int x, int y) {
		if (centerCoords == null) {
			return DEFAULT_MAP_CENTER;
		}
		if (marsMap == null) {
			return centerCoords;
		}
		double xx = x - getWidth() / 2.0;
		double yy = y - getHeight() / 2.0;
		// Based on the current centerCoords
		return centerCoords.convertRectToSpherical(xx, yy, marsMap.getRho());
    }

	
	/**
	 * Gets the Coordinates of a point on the Map from a center.
	 * 
	 * @param center
	 * @param displayPos
	 * @return
	 */
    public Coordinates getCoordsOfPoint(Coordinates center, IntPoint displayPos) {
		if ((center == null) || (marsMap == null) || (displayPos == null)) {
			return null;
		}
		return center.convertRectIntToSpherical(displayPos.getiX() - getWidth()/2, 
										displayPos.getiY() - getHeight()/2,
										marsMap.getRho());
    }

	/**
	 * Gets the parent desktop.
	 */
	public UIContext getDesktop() {
		return desktop;
	}

    /**
     * Gets the rho of the Mars surface map.
     * 
     * @return
     */
    public double getRho() {
    	if (marsMap != null)
    		return marsMap.getRho();
    	
    	return 0;
    }

	/**
	 * Sets the map rho.
	 *
	 * @param rho
	 */
	private void setRho(double rho) {
		if (marsMap != null) {
			requestHotspotRefresh();
			updateDisplay(rho);
		}
	}
	
    
    /**
     * Gets the scale of the Mars surface map.
     * 
     * @return
     */
    public double getScale() {
    	return getRho() / marsMap.getRhoDefault();
    }

	/**
	 * Requests refresh of interactive hotspots on the next paint.
	 */
	public void requestHotspotRefresh() {
		hotspotRefreshRequested = true;
	}

	/**
	 * Enables a synchronous render path for benchmark mode.
	 *
	 * @param enabled true to bypass async worker scheduling.
	 */
	public synchronized void setBenchmarkSynchronousMode(boolean enabled) {
		benchmarkSynchronousMode = enabled;
		if (enabled && (renderQueued != null)) {
			renderQueued.set(false);
		}
	}

	/**
	 * Is benchmark synchronous mode enabled?
	 *
	 * @return true if benchmark synchronous mode is enabled.
	 */
	public synchronized boolean isBenchmarkSynchronousMode() {
		return benchmarkSynchronousMode;
	}

	/**
	 * Enables/disables capture of benchmark metrics.
	 *
	 * @param enabled true to capture frame and cache metrics.
	 */
	public synchronized void setBenchmarkCaptureEnabled(boolean enabled) {
		benchmarkCaptureEnabled = enabled;
		if (enabled) {
			resetBenchmarkMetrics();
		}
	}

	/**
	 * Is benchmark metric capture enabled?
	 *
	 * @return true if metric capture is enabled.
	 */
	public synchronized boolean isBenchmarkCaptureEnabled() {
		return benchmarkCaptureEnabled;
	}

	/**
	 * Resets benchmark metric counters and frame sample history.
	 */
	public synchronized void resetBenchmarkMetrics() {
		long now = System.nanoTime();
		benchmarkStartNanos = now;
		benchmarkEndNanos = now;
		benchmarkFrameCount = 0L;
		benchmarkCacheHitTiles = 0L;
		benchmarkCacheMissTiles = 0L;
		if (benchmarkFrameTimesMs == null) {
			benchmarkFrameTimesMs = new ArrayList<>();
		}
		else {
			benchmarkFrameTimesMs.clear();
		}
	}

	/**
	 * Gets an immutable snapshot of benchmark metrics captured so far.
	 *
	 * @return benchmark snapshot
	 */
	public synchronized BenchmarkSnapshot getBenchmarkSnapshot() {
		double averageMs = 0D;
		for (double frameMs : benchmarkFrameTimesMs) {
			averageMs += frameMs;
		}
		if (!benchmarkFrameTimesMs.isEmpty()) {
			averageMs /= benchmarkFrameTimesMs.size();
		}

		double elapsedSeconds = Math.max(0D, (benchmarkEndNanos - benchmarkStartNanos) / 1_000_000_000D);
		if ((elapsedSeconds <= 0D) && (averageMs > 0D) && (benchmarkFrameCount > 0L)) {
			elapsedSeconds = (averageMs * benchmarkFrameCount) / 1_000D;
		}
		double fps = ((elapsedSeconds > 0D) ? (benchmarkFrameCount / elapsedSeconds) : 0D);
		double p95Ms = percentile(benchmarkFrameTimesMs, .95D);
		long cacheTotal = benchmarkCacheHitTiles + benchmarkCacheMissTiles;
		double cacheHitRate = (cacheTotal > 0L) ? ((double) benchmarkCacheHitTiles / cacheTotal) : 0D;

		return new BenchmarkSnapshot(benchmarkFrameCount, fps, p95Ms, averageMs, cacheHitRate,
				benchmarkCacheHitTiles, benchmarkCacheMissTiles, elapsedSeconds);
	}

	private boolean shouldCollectHotspots(long now, long frameIndex) {
		if (mouseDragging) {
			return false;
		}

		long refreshIntervalMs = (ADAPTIVE_LAYER_LOD_ENABLED ? adaptiveHotspotRefreshIntervalMs : HOTSPOT_REFRESH_INTERVAL_MS);
		boolean dueByTime = ((now - lastHotspotRefreshTime) >= refreshIntervalMs);
		if (!hotspotRefreshRequested && !dueByTime) {
			return false;
		}

		int frameStride = (ADAPTIVE_LAYER_LOD_ENABLED ? adaptiveHotspotFrameStride : 1);
		if (hotspotRefreshRequested || (frameStride <= 1)) {
			return true;
		}

		return Math.floorMod(frameIndex, (long) frameStride) == 0L;
	}

	private List<MapHotspot> invokeLayer(MapLayer layer, Coordinates mapCenter, MapDisplay baseMap, Graphics2D g2d,
			Dimension d, boolean collectHotspots) {
		if (!LAYER_TIMING_ENABLED || (layerTimingByLayer == null)) {
			return layer.displayLayer(mapCenter, baseMap, g2d, d, collectHotspots);
		}

		long startNanos = System.nanoTime();
		var result = layer.displayLayer(mapCenter, baseMap, g2d, d, collectHotspots);
		long elapsedNanos = System.nanoTime() - startNanos;
		var stats = layerTimingByLayer.computeIfAbsent(layer, LayerTimingStats::new);
		stats.add(elapsedNanos);
		return result;
	}

	private void recordFrameTiming(long frameNanos) {
		double frameMs = frameNanos / 1_000_000D;
		if (recentFramePaintMs <= 0D) {
			recentFramePaintMs = frameMs;
		}
		else {
			recentFramePaintMs = (recentFramePaintMs * .8D) + (frameMs * .2D);
		}
		recordBenchmarkFrame(frameMs);

		if (!LAYER_TIMING_ENABLED || (layerTimingByLayer == null)) {
			return;
		}

		layerTimingWindowFrames++;
		layerTimingWindowPaintNanos += frameNanos;
		if (layerTimingWindowFrames >= LAYER_TIMING_REPORT_FRAMES) {
			reportLayerTimings();
		}
	}

	private synchronized void recordBenchmarkFrame(double frameMs) {
		if (!benchmarkCaptureEnabled) {
			return;
		}
		if (benchmarkFrameTimesMs == null) {
			benchmarkFrameTimesMs = new ArrayList<>();
		}
		benchmarkFrameCount++;
		benchmarkFrameTimesMs.add(frameMs);
		benchmarkEndNanos = System.nanoTime();
	}

	private synchronized void recordBenchmarkCacheTiles(long hitTiles, long missTiles) {
		if (!benchmarkCaptureEnabled) {
			return;
		}
		benchmarkCacheHitTiles += Math.max(0L, hitTiles);
		benchmarkCacheMissTiles += Math.max(0L, missTiles);
	}

	private static double percentile(List<Double> values, double percentile) {
		if ((values == null) || values.isEmpty()) {
			return 0D;
		}

		List<Double> sorted = new ArrayList<>(values);
		Collections.sort(sorted);
		int index = (int) Math.ceil(percentile * sorted.size()) - 1;
		index = clamp(index, 0, sorted.size() - 1);
		return sorted.get(index);
	}

	private void reportLayerTimings() {
		if (layerTimingByLayer.isEmpty()) {
			resetLayerTimingWindow();
			return;
		}

		List<LayerTimingStats> active = new ArrayList<>(layerTimingByLayer.values());
		active.removeIf(s -> s.windowCalls == 0);
		if (active.isEmpty()) {
			resetLayerTimingWindow();
			return;
		}

		active.sort((a, b) -> Long.compare(b.windowNanos, a.windowNanos));

		long elapsedNanos = Math.max(1L, System.nanoTime() - layerTimingWindowStartNanos);
		double fps = (layerTimingWindowFrames * 1_000_000_000D) / elapsedNanos;
		double paintMsPerFrame = (layerTimingWindowPaintNanos / (double) layerTimingWindowFrames) / 1_000_000D;

		long layerTotalNanos = 0L;
		for (var s : active) {
			layerTotalNanos += s.windowNanos;
		}
		double layerMsPerFrame = (layerTotalNanos / (double) layerTimingWindowFrames) / 1_000_000D;

		StringBuilder top = new StringBuilder();
		int limit = Math.min(active.size(), LAYER_TIMING_REPORT_TOP);
		for (int i = 0; i < limit; i++) {
			var s = active.get(i);
			if (i > 0) {
				top.append("; ");
			}
			double msPerFrame = (s.windowNanos / (double) layerTimingWindowFrames) / 1_000_000D;
			double pct = (layerTotalNanos > 0L ? (100D * s.windowNanos / layerTotalNanos) : 0D);
			top.append(s.name).append("=").append(formatTiming(msPerFrame))
				.append("ms/frame (").append(formatTiming(pct)).append("%)");
		}

		logger.info("Map layer timing: frames=" + layerTimingWindowFrames
				+ ", fps~" + formatTiming(fps)
				+ ", paint=" + formatTiming(paintMsPerFrame) + "ms/frame"
				+ ", layers=" + formatTiming(layerMsPerFrame) + "ms/frame"
				+ ", budget=" + formatTiming(recentFramePaintMs) + "/" + formatTiming(FRAME_BUDGET_TARGET_MS) + "ms"
				+ ", pressure=" + formatTiming(recentBudgetPressure)
				+ ", throttledLayers=" + countThrottledLayers()
				+ ", hotspots=" + adaptiveHotspotFrameStride + "f/" + adaptiveHotspotRefreshIntervalMs + "ms"
				+ ", top=" + top);

		for (var s : layerTimingByLayer.values()) {
			s.resetWindow();
		}
		resetLayerTimingWindow();
	}

	private void resetLayerTimingWindow() {
		layerTimingWindowFrames = 0;
		layerTimingWindowPaintNanos = 0L;
		layerTimingWindowStartNanos = System.nanoTime();
	}

	private int countThrottledLayers() {
		if (layerAdaptiveByLayer == null) {
			return 0;
		}
		int throttled = 0;
		for (var state : layerAdaptiveByLayer.values()) {
			if ((state != null) && state.isThrottled()) {
				throttled++;
			}
		}
		return throttled;
	}

	private static String formatTiming(double value) {
		return String.format(Locale.US, "%.2f", value);
	}

	/**
	 * Returns a read-only diagnostics snapshot for one layer cache.
	 */
	LayerCacheSnapshot getLayerCacheSnapshot(MapLayer layer) {
		if ((layer == null) || (layerRenderCaches == null)) {
			return null;
		}

		var cache = layerRenderCaches.get(layer);
		if (cache == null) {
			return null;
		}

		boolean visible = isLayerVisible(layer);
		int totalTiles = ((cache.dirtyTiles != null) ? cache.dirtyTiles.length : 0);
		int dirtyTiles = Math.max(0, cache.dirtyCount);
		return new LayerCacheSnapshot(layer, visible, dirtyTiles, totalTiles,
				cache.refreshIntervalMs, cache.lastRefreshMs, cache.image != null);
	}

	/**
	 * Returns read-only diagnostics snapshots for all tracked layer caches.
	 */
	List<LayerCacheSnapshot> getLayerCacheSnapshots() {
		if ((mapLayers == null) || (layerRenderCaches == null) || layerRenderCaches.isEmpty()) {
			return List.of();
		}

		List<LayerCacheSnapshot> snapshots = new ArrayList<>();
		for (LayerControl control : mapLayers) {
			var cache = layerRenderCaches.get(control.layer);
			if (cache != null) {
				int totalTiles = ((cache.dirtyTiles != null) ? cache.dirtyTiles.length : 0);
				int dirtyTiles = Math.max(0, cache.dirtyCount);
				snapshots.add(new LayerCacheSnapshot(control.layer, control.visible, dirtyTiles, totalTiles,
						cache.refreshIntervalMs, cache.lastRefreshMs, cache.image != null));
			}
		}
		return List.copyOf(snapshots);
	}

	/**
	 * Returns a read-only diagnostics snapshot of hotspot refresh state.
	 */
	HotspotSnapshot getHotspotSnapshot() {
		int hotspotCount = (hotspots != null ? hotspots.size() : 0);
		return new HotspotSnapshot(hotspotCount, hotspotRefreshRequested, lastHotspotRefreshTime,
				adaptiveHotspotRefreshIntervalMs, adaptiveHotspotFrameStride);
	}

	/**
	 * Returns a read-only diagnostics snapshot of render worker state.
	 */
	RenderWorkerSnapshot getRenderWorkerSnapshot() {
		boolean running = (renderWorkerRunning != null) && renderWorkerRunning.get();
		boolean queued = (renderQueued != null) && renderQueued.get();
		return new RenderWorkerSnapshot(running, queued, queuedRho, mapError, mapErrorMessage,
				paintFrameCounter, benchmarkSynchronousMode);
	}

	/**
	 * Gets the current hotspot in the map.
	 * 
	 * @return
	 */
    public List<MapHotspot> getHotspots() {
        return hotspots;
    }

	/**
	 * Prepares map panel for deletion.
	 */
	public void destroy() {
		if (dragHintTimer != null) {
			dragHintTimer.stop();
			dragHintTimer = null;
		}
		dragCursor = null;
		mapLayers = null;
		if (executor != null) {
			// Stop anything running
			executor.shutdownNow();
		}
		executor = null;
		if (layerTimingByLayer != null) {
			layerTimingByLayer.clear();
		}
		layerTimingByLayer = null;
		if (layerRenderCaches != null) {
			layerRenderCaches.clear();
		}
		layerRenderCaches = null;
		if (layerAdaptiveByLayer != null) {
			layerAdaptiveByLayer.clear();
		}
		layerAdaptiveByLayer = null;
		benchmarkSynchronousMode = false;
		if (benchmarkFrameTimesMs != null) {
			benchmarkFrameTimesMs.clear();
		}
		benchmarkFrameTimesMs = null;
		hotspotScratch = null;
		progressiveMapLoadActive = false;
		progressiveLayerWarmupDone = false;
		progressiveHotspotWarmupDone = false;
		progressiveMapLoadLastPercent = -1;
		marsMap = null;
	}
}
