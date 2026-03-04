/*
 * Mars Simulation Project
 * MapPanelBenchmarkRunner.java
 * @date 2026-02-27
 * @author MarsSim
 */

package com.mars_sim.ui.swing.tool.map;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import com.mars_sim.core.Entity;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.map.MapDataFactory;
import com.mars_sim.core.map.MapMetaData;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.ui.swing.ContentPanel;
import com.mars_sim.ui.swing.UIContext;

/**
 * Runs a repeatable, headless rendering benchmark for {@link MapPanel}.
 */
public final class MapPanelBenchmarkRunner {

	/**
	 * Benchmark input options.
	 */
	public record BenchmarkOptions(String commitRef, String mapType, int resolution, int width, int height,
			int warmupFrames, int measuredFrames, int panStepX, int panStepY, Path csvOutput) {
	}

	/**
	 * Benchmark output row.
	 */
	public record BenchmarkResult(Instant timestampUtc, String commitRef, String mapType, int resolution, int width,
			int height, int warmupFrames, int measuredFrames, double fps, double frameTimeP95Ms,
			double frameTimeAverageMs, double cacheHitRate, long cacheHitTiles, long cacheMissTiles) {
	}

	private static final Logger logger = Logger.getLogger(MapPanelBenchmarkRunner.class.getName());
	private static final long MAP_READY_TIMEOUT_MS = Math.max(5_000L,
			Long.getLong("mars.sim.benchmark.map.timeout.ms", 60_000L));
	private static final Coordinates DEFAULT_CENTER = new Coordinates(Math.PI / 2D, 0D);
	private static final DateTimeFormatter CSV_TIME_FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC);
	private static final String CSV_HEADER = "timestamp_utc,commit,map_type,resolution,width,height,warmup_frames,measured_frames,fps,frame_time_p95_ms,frame_time_avg_ms,cache_hit_rate,cache_hit_tiles,cache_miss_tiles";

	private static class HeadlessUIContext implements UIContext {
		private static final long serialVersionUID = 1L;

		private final Simulation simulation;

		private HeadlessUIContext(Simulation simulation) {
			this.simulation = simulation;
		}

		@Override
		public void showDetails(Entity entity) {
			// Headless benchmark does not open UI details.
		}

		@Override
		public ContentPanel openToolWindow(String name) {
			return null;
		}

		@Override
		public Simulation getSimulation() {
			return simulation;
		}

		@Override
		public JFrame getTopFrame() {
			return null;
		}

		@Override
		public void requestEndSimulation() {
			// Benchmark lifecycle is managed by the caller.
		}
	}

	private MapPanelBenchmarkRunner() {
	}

	/**
	 * Runs the benchmark and appends one CSV row.
	 *
	 * @param simulation Active simulation instance.
	 * @param options    benchmark configuration.
	 * @return benchmark result row.
	 * @throws Exception any startup/render/IO error.
	 */
	public static BenchmarkResult run(Simulation simulation, BenchmarkOptions options) throws Exception {
		if (simulation == null) {
			throw new IllegalArgumentException("simulation is null");
		}
		if (options == null) {
			throw new IllegalArgumentException("options is null");
		}

		var normalized = validate(options);
		MapMetaData mapMeta = MapDataFactory.getMapMetaData(normalized.mapType());
		if (mapMeta == null) {
			throw new IllegalArgumentException("Unknown map type '" + normalized.mapType() + "'");
		}
		if ((normalized.resolution() < 0) || (normalized.resolution() >= mapMeta.getNumLevel())) {
			throw new IllegalArgumentException("Map resolution out of range for " + normalized.mapType()
					+ ": " + normalized.resolution() + " (levels: 0-" + (mapMeta.getNumLevel() - 1) + ")");
		}

		System.setProperty("java.awt.headless", "true");

		MapPanel mapPanel = null;
		try {
			HeadlessUIContext uiContext = new HeadlessUIContext(simulation);
			mapPanel = onEdt(() -> createPanel(uiContext, normalized));
			waitForMapReady(mapPanel);

			MapPanel panelRef = mapPanel;
			MapPanel.BenchmarkSnapshot snapshot = onEdt(() -> runFrames(panelRef, normalized));
			BenchmarkResult result = new BenchmarkResult(Instant.now(),
					normalized.commitRef(),
					normalized.mapType(),
					normalized.resolution(),
					normalized.width(),
					normalized.height(),
					normalized.warmupFrames(),
					normalized.measuredFrames(),
					snapshot.fps(),
					snapshot.frameTimeP95Ms(),
					snapshot.frameTimeAverageMs(),
					snapshot.cacheHitRate(),
					snapshot.cacheHitTiles(),
					snapshot.cacheMissTiles());

			writeCsv(normalized.csvOutput(), result);
			logger.info("Map benchmark complete: fps=" + fmt(result.fps())
					+ ", p95=" + fmt(result.frameTimeP95Ms()) + "ms"
					+ ", cacheHitRate=" + fmt(result.cacheHitRate() * 100D) + "%"
					+ ", commit=" + result.commitRef()
					+ ", csv=" + normalized.csvOutput().toAbsolutePath());
			return result;
		}
		finally {
			if (mapPanel != null) {
				MapPanel panelRef = mapPanel;
				onEdt(() -> {
					panelRef.destroy();
					return null;
				});
			}
		}
	}

	private static BenchmarkOptions validate(BenchmarkOptions options) {
		String mapType = normalizeText(options.mapType(), MapDataFactory.DEFAULT_MAP_TYPE);
		String commitRef = normalizeText(options.commitRef(),
				normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
		int width = requirePositive(options.width(), "width");
		int height = requirePositive(options.height(), "height");
		int warmupFrames = requireNonNegative(options.warmupFrames(), "warmupFrames");
		int measuredFrames = requirePositive(options.measuredFrames(), "measuredFrames");
		Path csvPath = (options.csvOutput() != null)
				? options.csvOutput()
				: Path.of("benchmark", "map-panel-benchmark.csv");

		return new BenchmarkOptions(commitRef, mapType, options.resolution(), width, height,
				warmupFrames, measuredFrames, options.panStepX(), options.panStepY(), csvPath);
	}

	private static MapPanel createPanel(UIContext uiContext, BenchmarkOptions options) {
		MapPanel mapPanel = new MapPanel(uiContext);
		mapPanel.setSize(new Dimension(options.width(), options.height()));
		mapPanel.setPreferredSize(new Dimension(options.width(), options.height()));
		mapPanel.setBenchmarkSynchronousMode(true);

		mapPanel.addMapLayer(new ShadingMapLayer(mapPanel));
		mapPanel.addMapLayer(new StateReactiveVfxMapLayer(mapPanel));
		mapPanel.addMapLayer(new MineralMapLayer(mapPanel));
		mapPanel.addMapLayer(new UnitMapLayer(mapPanel));
		mapPanel.addMapLayer(new NavpointMapLayer(mapPanel));
		mapPanel.addMapLayer(new VehicleTrailMapLayer(mapPanel));
		mapPanel.addMapLayer(new LandmarkMapLayer(mapPanel));
		mapPanel.addMapLayer(new ExploredSiteMapLayer(mapPanel));
		mapPanel.loadMap(options.mapType(), options.resolution());
		return mapPanel;
	}

	private static void waitForMapReady(MapPanel panel) throws Exception {
		long deadline = System.currentTimeMillis() + MAP_READY_TIMEOUT_MS;
		while (System.currentTimeMillis() < deadline) {
			boolean ready = onEdt(() -> panel.getMap() != null);
			if (ready) {
				return;
			}
			Thread.sleep(25L);
		}
		throw new IllegalStateException("Timed out waiting for map data to load.");
	}

	private static MapPanel.BenchmarkSnapshot runFrames(MapPanel mapPanel, BenchmarkOptions options) {
		mapPanel.setSize(new Dimension(options.width(), options.height()));
		double rho = mapPanel.getMap().getRhoDefault();
		mapPanel.benchmarkSetView(DEFAULT_CENTER, rho);
		mapPanel.setBenchmarkCaptureEnabled(false);

		BufferedImage frameBuffer = new BufferedImage(options.width(), options.height(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2d = frameBuffer.createGraphics();
		try {
			for (int i = 0; i < options.warmupFrames(); i++) {
				panForFrame(mapPanel, options, i);
				mapPanel.paintComponent(g2d);
			}

			mapPanel.setBenchmarkCaptureEnabled(true);
			for (int i = 0; i < options.measuredFrames(); i++) {
				panForFrame(mapPanel, options, options.warmupFrames() + i);
				mapPanel.paintComponent(g2d);
			}

			return mapPanel.getBenchmarkSnapshot();
		}
		finally {
			mapPanel.setBenchmarkCaptureEnabled(false);
			g2d.dispose();
			frameBuffer.flush();
		}
	}

	private static void panForFrame(MapPanel mapPanel, BenchmarkOptions options, int frameIndex) {
		int dx = options.panStepX();
		int dy = options.panStepY();
		if ((dx == 0) && (dy == 0)) {
			return;
		}

		// Alternate direction periodically to keep movement bounded over long runs.
		int direction = (((frameIndex / 180) % 2) == 0) ? 1 : -1;
		mapPanel.benchmarkPanByPixels(dx * direction, dy * direction);
	}

	private static void writeCsv(Path csvPath, BenchmarkResult result) throws IOException {
		Path absolutePath = csvPath.toAbsolutePath();
		Path parent = absolutePath.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}

		boolean writeHeader = !Files.exists(absolutePath) || (Files.size(absolutePath) == 0L);
		StringBuilder line = new StringBuilder();
		if (writeHeader) {
			line.append(CSV_HEADER).append(System.lineSeparator());
		}
		line.append(csv(result.timestampUtc())).append(',')
			.append(csv(result.commitRef())).append(',')
			.append(csv(result.mapType())).append(',')
			.append(result.resolution()).append(',')
			.append(result.width()).append(',')
			.append(result.height()).append(',')
			.append(result.warmupFrames()).append(',')
			.append(result.measuredFrames()).append(',')
			.append(fmt(result.fps())).append(',')
			.append(fmt(result.frameTimeP95Ms())).append(',')
			.append(fmt(result.frameTimeAverageMs())).append(',')
			.append(fmt(result.cacheHitRate())).append(',')
			.append(result.cacheHitTiles()).append(',')
			.append(result.cacheMissTiles())
			.append(System.lineSeparator());

		Files.writeString(absolutePath, line.toString(), StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND);
	}

	private static String csv(Object raw) {
		String text = (raw == null) ? "" : raw.toString();
		if (raw instanceof Instant instant) {
			text = CSV_TIME_FORMATTER.format(instant);
		}

		boolean needsQuoting = text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r");
		if (!needsQuoting) {
			return text;
		}
		return "\"" + text.replace("\"", "\"\"") + "\"";
	}

	private static String fmt(double value) {
		return String.format(Locale.US, "%.4f", value);
	}

	private static int requirePositive(int value, String label) {
		if (value <= 0) {
			throw new IllegalArgumentException(label + " must be > 0 (was " + value + ")");
		}
		return value;
	}

	private static int requireNonNegative(int value, String label) {
		if (value < 0) {
			throw new IllegalArgumentException(label + " must be >= 0 (was " + value + ")");
		}
		return value;
	}

	private static String normalizeText(String value, String fallback) {
		if ((value == null) || value.isBlank()) {
			return fallback;
		}
		return value.trim();
	}

	private static <T> T onEdt(Callable<T> task) throws Exception {
		if (SwingUtilities.isEventDispatchThread()) {
			return task.call();
		}

		AtomicReference<T> result = new AtomicReference<>();
		AtomicReference<Exception> error = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.set(task.call());
			}
			catch (Exception e) {
				error.set(e);
			}
		});

		if (error.get() != null) {
			throw error.get();
		}
		return result.get();
	}
}
