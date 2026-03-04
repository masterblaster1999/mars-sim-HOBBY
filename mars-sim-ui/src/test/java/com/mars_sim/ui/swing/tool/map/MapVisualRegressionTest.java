package com.mars_sim.ui.swing.tool.map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import com.mars_sim.core.Entity;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationBuilder;
import com.mars_sim.core.map.MapDataFactory;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.ui.swing.ContentPanel;
import com.mars_sim.ui.swing.UIContext;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MapVisualRegressionTest {

	private static final Path GOLDEN_DIR = Path.of("src", "test", "resources", "visual-golden", "map");
	private static final Path REGRESSION_OUTPUT_DIR = Path.of("target", "visual-regressions", "map");
	private static final int WIDTH = 1024;
	private static final int HEIGHT = 768;
	private static final int MAP_RESOLUTION = 0;
	private static final int WARMUP_FRAMES = 2;
	private static final int CHANNEL_TOLERANCE = Math.max(0,
			Integer.getInteger("mars.sim.visual.channel.tolerance", 6));
	private static final double PIXEL_MISMATCH_TOLERANCE = Math.max(0D,
			Double.parseDouble(System.getProperty("mars.sim.visual.pixel.mismatch.ratio", "0.0030")));
	private static final long MAP_READY_TIMEOUT_MS = Math.max(5_000L,
			Long.getLong("mars.sim.visual.map.ready.timeout.ms", 60_000L));
	private static final boolean UPDATE_GOLDENS = Boolean.getBoolean("mars.sim.visual.updateGoldens");
	private static final Coordinates EQUATOR_CENTER = new Coordinates(Math.PI / 2D, 0D);

	private static final String SNAPSHOT_BASE_MAP = "base-map-equator";
	private static final String SNAPSHOT_UNITS_LAYER = "units-layer-settlement-focus";
	private static final String SNAPSHOT_CORE_STACK = "core-stack-settlement-focus";

	private Simulation simulation;
	private Coordinates settlementFocus;

	private static final class HeadlessUIContext implements UIContext {
		private static final long serialVersionUID = 1L;

		private final Simulation simulation;

		private HeadlessUIContext(Simulation simulation) {
			this.simulation = simulation;
		}

		@Override
		public void showDetails(Entity entity) {
			// No-op for visual regression tests.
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
			// No-op for visual regression tests.
		}
	}

	@BeforeAll
	void setUp() throws Exception {
		System.setProperty("java.awt.headless", "true");
		System.setProperty("mars.sim.map.layer.lod.adaptive", "false");
		System.setProperty("mars.sim.map.layer.timing", "false");
		System.setProperty("mars.sim.map.terrain.procedural", "false");
		System.setProperty("mars.sim.map.world.seed", "0x4D41525353494D4C");
		reduceTestLoggingNoise();

		SimulationBuilder builder = new SimulationBuilder();
		simulation = builder.start(message -> {
			// Avoid noisy startup output in tests.
		});

		settlementFocus = simulation.getUnitManager().getSettlements().stream()
				.sorted(Comparator.comparing(Settlement::getName))
				.map(Settlement::getCoordinates)
				.filter(c -> c != null)
				.findFirst()
				.orElse(EQUATOR_CENTER);
	}

	private static void reduceTestLoggingNoise() {
		Logger root = Logger.getLogger("");
		root.setLevel(Level.WARNING);
		for (Handler handler : root.getHandlers()) {
			handler.setLevel(Level.WARNING);
		}
	}

	@AfterAll
	void tearDown() {
		if (simulation != null) {
			simulation.endSimulation();
			simulation = null;
		}
	}

	@Test
	void shouldMatchBaseMapGoldenSnapshot() throws Exception {
		BufferedImage actual = renderSnapshot(panel -> {
			// Base map only.
		}, EQUATOR_CENTER);
		assertMatchesGolden(SNAPSHOT_BASE_MAP, actual);
	}

	@Test
	void shouldMatchUnitsLayerGoldenSnapshot() throws Exception {
		BufferedImage actual = renderSnapshot(panel -> {
			UnitMapLayer unitLayer = new UnitMapLayer(panel);
			unitLayer.displayFilter("label", false);
			panel.addMapLayer(unitLayer);
		}, settlementFocus);
		assertMatchesGolden(SNAPSHOT_UNITS_LAYER, actual);
	}

	@Test
	void shouldMatchCoreLayerStackGoldenSnapshot() throws Exception {
		BufferedImage actual = renderSnapshot(panel -> {
			panel.addMapLayer(new ShadingMapLayer(panel));
			UnitMapLayer unitLayer = new UnitMapLayer(panel);
			unitLayer.displayFilter("label", false);
			panel.addMapLayer(unitLayer);
			panel.addMapLayer(new ExploredSiteMapLayer(panel));
		}, settlementFocus);
		assertMatchesGolden(SNAPSHOT_CORE_STACK, actual);
	}

	private BufferedImage renderSnapshot(LayerSetup layerSetup, Coordinates center) throws Exception {
		assertNotNull(simulation, "Simulation is not initialized.");

		MapPanel mapPanel = onEdt(() -> {
			MapPanel panel = new MapPanel(new HeadlessUIContext(simulation));
			panel.setSize(new Dimension(WIDTH, HEIGHT));
			panel.setPreferredSize(new Dimension(WIDTH, HEIGHT));
			panel.setBenchmarkSynchronousMode(true);
			layerSetup.configure(panel);
			panel.loadMap(MapDataFactory.DEFAULT_MAP_TYPE, MAP_RESOLUTION);
			return panel;
		});

		waitForMapReady(mapPanel);

		try {
			return onEdt(() -> {
				mapPanel.benchmarkSetView(center, mapPanel.getMap().getRhoDefault());
				BufferedImage output = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
				Graphics2D g2d = output.createGraphics();
				try {
					for (int i = 0; i < WARMUP_FRAMES; i++) {
						mapPanel.paintComponent(g2d);
					}
					mapPanel.paintComponent(g2d);
				}
				finally {
					g2d.dispose();
				}
				return output;
			});
		}
		finally {
			onEdt(() -> {
				mapPanel.destroy();
				return null;
			});
		}
	}

	private void waitForMapReady(MapPanel panel) throws Exception {
		long deadline = System.currentTimeMillis() + MAP_READY_TIMEOUT_MS;
		while (System.currentTimeMillis() < deadline) {
			boolean ready = onEdt(() -> panel.getMap() != null);
			if (ready) {
				return;
			}
			Thread.sleep(25L);
		}
		throw new IllegalStateException("Timed out waiting for map image to load for visual regression test.");
	}

	private void assertMatchesGolden(String snapshotName, BufferedImage actual) throws IOException {
		Files.createDirectories(GOLDEN_DIR);
		Files.createDirectories(REGRESSION_OUTPUT_DIR);

		Path goldenPath = GOLDEN_DIR.resolve(snapshotName + ".png");
		if (UPDATE_GOLDENS) {
			writePng(actual, goldenPath);
			return;
		}

		if (!Files.exists(goldenPath)) {
			Path actualPath = REGRESSION_OUTPUT_DIR.resolve(snapshotName + ".actual.png");
			writePng(actual, actualPath);
			fail("Golden snapshot missing: " + goldenPath.toAbsolutePath()
					+ ". Generated actual snapshot at " + actualPath.toAbsolutePath()
					+ ". Re-run with -Dmars.sim.visual.updateGoldens=true to create goldens.");
		}

		BufferedImage expected = ImageIO.read(goldenPath.toFile());
		assertNotNull(expected, "Unable to read golden snapshot: " + goldenPath.toAbsolutePath());
		assertTrue(expected.getWidth() == actual.getWidth() && expected.getHeight() == actual.getHeight(),
				() -> "Snapshot dimension mismatch for '" + snapshotName + "'. Expected "
						+ expected.getWidth() + "x" + expected.getHeight()
						+ " but got " + actual.getWidth() + "x" + actual.getHeight());

		ComparisonResult result = compareWithTolerance(expected, actual);
		if (result.mismatchRatio > PIXEL_MISMATCH_TOLERANCE) {
			Path actualPath = REGRESSION_OUTPUT_DIR.resolve(snapshotName + ".actual.png");
			Path diffPath = REGRESSION_OUTPUT_DIR.resolve(snapshotName + ".diff.png");
			writePng(actual, actualPath);
			writePng(result.diffImage, diffPath);
			fail("Visual regression for '" + snapshotName + "': mismatch ratio "
					+ String.format("%.4f", result.mismatchRatio)
					+ " exceeds tolerance " + String.format("%.4f", PIXEL_MISMATCH_TOLERANCE)
					+ " (channel tolerance " + CHANNEL_TOLERANCE + ")."
					+ " Actual: " + actualPath.toAbsolutePath()
					+ ", diff: " + diffPath.toAbsolutePath());
		}
	}

	private ComparisonResult compareWithTolerance(BufferedImage expected, BufferedImage actual) {
		int width = expected.getWidth();
		int height = expected.getHeight();
		BufferedImage diff = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

		long mismatched = 0L;
		long total = (long) width * height;

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int e = expected.getRGB(x, y);
				int a = actual.getRGB(x, y);
				if (isPixelWithinTolerance(e, a)) {
					diff.setRGB(x, y, 0x00000000);
				}
				else {
					mismatched++;
					diff.setRGB(x, y, 0xFFFF00FF);
				}
			}
		}

		double mismatchRatio = (total > 0L) ? ((double) mismatched / total) : 0D;
		return new ComparisonResult(mismatchRatio, diff);
	}

	private boolean isPixelWithinTolerance(int expectedArgb, int actualArgb) {
		int ea = (expectedArgb >>> 24) & 0xFF;
		int er = (expectedArgb >>> 16) & 0xFF;
		int eg = (expectedArgb >>> 8) & 0xFF;
		int eb = expectedArgb & 0xFF;

		int aa = (actualArgb >>> 24) & 0xFF;
		int ar = (actualArgb >>> 16) & 0xFF;
		int ag = (actualArgb >>> 8) & 0xFF;
		int ab = actualArgb & 0xFF;

		return Math.abs(ea - aa) <= CHANNEL_TOLERANCE
				&& Math.abs(er - ar) <= CHANNEL_TOLERANCE
				&& Math.abs(eg - ag) <= CHANNEL_TOLERANCE
				&& Math.abs(eb - ab) <= CHANNEL_TOLERANCE;
	}

	private static void writePng(BufferedImage image, Path path) throws IOException {
		Files.createDirectories(path.toAbsolutePath().getParent());
		ImageIO.write(image, "png", path.toFile());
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

	private interface LayerSetup {
		void configure(MapPanel panel);
	}

	private record ComparisonResult(double mismatchRatio, BufferedImage diffImage) {
	}
}
