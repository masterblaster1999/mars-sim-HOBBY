package com.mars_sim.ui.swing.tool.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import com.mars_sim.core.Entity;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.data.Range;
import com.mars_sim.core.map.MapMetaData;
import com.mars_sim.core.map.location.Coordinates;
import com.mars_sim.core.map.location.IntPoint;
import com.mars_sim.ui.swing.ContentPanel;
import com.mars_sim.ui.swing.UIContext;

class MapPanelCacheRefreshTest {

	private static final int WIDTH = 480;
	private static final int HEIGHT = 320;
	private static final Coordinates DEFAULT_CENTER = new Coordinates(Math.PI / 2D, 0D);

	private static final class StubUIContext implements UIContext {
		private static final long serialVersionUID = 1L;

		@Override
		public void showDetails(Entity entity) {
			// No-op for map panel tests.
		}

		@Override
		public ContentPanel openToolWindow(String name) {
			return null;
		}

		@Override
		public Simulation getSimulation() {
			return null;
		}

		@Override
		public JFrame getTopFrame() {
			return null;
		}

		@Override
		public void requestEndSimulation() {
			// No-op for map panel tests.
		}
	}

	private static final class StubMapDisplay implements MapDisplay {
		private final Range rhoRange = new Range(80D, 360D);
		private volatile BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		private volatile double rho = 0D;
		private volatile int pixelWidth = 1;
		private volatile int pixelHeight = 1;
		private final AtomicInteger drawCalls = new AtomicInteger();

		@Override
		public void drawMap(Coordinates newCenter, double rho, Dimension d) {
			double nextRho = (rho == 0D ? getRhoDefault() : rho);
			int width = Math.max(1, d.width);
			int height = Math.max(1, d.height);
			BufferedImage nextImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g2d = nextImage.createGraphics();
			try {
				g2d.setColor(Color.DARK_GRAY);
				g2d.fillRect(0, 0, width, height);
			}
			finally {
				g2d.dispose();
			}

			this.image = nextImage;
			this.rho = nextRho;
			this.pixelWidth = width;
			this.pixelHeight = height;
			drawCalls.incrementAndGet();
		}

		@Override
		public BufferedImage getMapImage(Coordinates newCenter, double rho, Dimension d) {
			drawMap(newCenter, rho, d);
			return image;
		}

		@Override
		public BufferedImage getMapImage() {
			return image;
		}

		@Override
		public double getRho() {
			return rho;
		}

		@Override
		public double getScale() {
			return getRho() / getRhoDefault();
		}

		@Override
		public double getHalfAngle() {
			return MapDisplay.HALF_MAP_ANGLE;
		}

		@Override
		public MapMetaData getMapMetaData() {
			return null;
		}

		@Override
		public int getPixelHeight() {
			return pixelHeight;
		}

		@Override
		public int getPixelWidth() {
			return pixelWidth;
		}

		@Override
		public int getResolution() {
			return 0;
		}

		@Override
		public Range getRhoRange() {
			return rhoRange;
		}

		@Override
		public double getRhoDefault() {
			return 160D;
		}

		int getDrawCalls() {
			return drawCalls.get();
		}
	}

	private static final class TestHotspot extends MapHotspot {
		private TestHotspot(IntPoint center, int radius) {
			super(center, radius);
		}
	}

	private static final class CountingLayer implements MapLayer {
		private final Color color;
		private final AtomicInteger renderCalls = new AtomicInteger();
		private final AtomicInteger hotspotCollections = new AtomicInteger();

		private CountingLayer(Color color) {
			this.color = color;
		}

		@Override
		public List<MapHotspot> displayLayer(Coordinates mapCenter, MapDisplay baseMap, Graphics2D g, Dimension d,
				boolean collectHotspots) {
			if (collectHotspots) {
				hotspotCollections.incrementAndGet();
				return List.of(new TestHotspot(new IntPoint(20, 20), 8));
			}

			renderCalls.incrementAndGet();
			g.setColor(color);
			g.fillRect(0, 0, d.width, d.height);
			return List.of();
		}

		int getRenderCalls() {
			return renderCalls.get();
		}

		int getHotspotCollections() {
			return hotspotCollections.get();
		}
	}

	private record Fixture(MapPanel panel, StubMapDisplay map) {
	}

	@Test
	void shouldInvalidateLayerCachesAndRebuildOnNextPaint() throws Exception {
		CountingLayer baseLayer = new CountingLayer(new Color(0x22, 0x88, 0xCC));
		CountingLayer overlayLayer = new CountingLayer(new Color(0xCC, 0x66, 0x22));
		Fixture fixture = createFixture(true, baseLayer, overlayLayer);
		MapPanel panel = fixture.panel();

		try {
			onEdt(() -> {
				paintOnce(panel);
				return null;
			});

			assertEquals(0, getLayerCacheSnapshot(panel, baseLayer).dirtyTileCount(),
					"Base layer cache should be clean after initial paint.");
			assertEquals(0, getLayerCacheSnapshot(panel, overlayLayer).dirtyTileCount(),
					"Overlay layer cache should be clean after initial paint.");

			panel.invalidateLayer(baseLayer);
			assertTrue(getLayerCacheSnapshot(panel, baseLayer).dirtyTileCount() > 0,
					"Invalidating one layer must mark its cache dirty.");
			assertEquals(0, getLayerCacheSnapshot(panel, overlayLayer).dirtyTileCount(),
					"Other layer caches should remain unchanged.");

			onEdt(() -> {
				paintFrames(panel, 8);
				return null;
			});
			assertEquals(0, getLayerCacheSnapshot(panel, baseLayer).dirtyTileCount(),
					"Dirty cache should be rebuilt on paint.");
			assertEquals(0, getLayerCacheSnapshot(panel, overlayLayer).dirtyTileCount(),
					"Clean cache should remain clean.");

			panel.invalidateAllLayerTiles();
			assertTrue(getLayerCacheSnapshot(panel, baseLayer).dirtyTileCount() > 0,
					"Global invalidation should dirty base cache.");
			assertTrue(getLayerCacheSnapshot(panel, overlayLayer).dirtyTileCount() > 0,
					"Global invalidation should dirty overlay cache.");
		}
		finally {
			onEdt(() -> {
				panel.destroy();
				return null;
			});
		}
	}

	@Test
	void shouldRefreshHotspotsOnRequestAndRefreshCadence() throws Exception {
		CountingLayer hotspotLayer = new CountingLayer(new Color(0x44, 0xAA, 0x44));
		Fixture fixture = createFixture(true, hotspotLayer);
		MapPanel panel = fixture.panel();

		try {
			onEdt(() -> {
				paintOnce(panel);
				return null;
			});
			assertEquals(1, hotspotLayer.getHotspotCollections(), "Initial paint should collect hotspots once.");
			assertEquals(1, panel.getHotspotSnapshot().hotspotCount(), "Expected one hotspot from test layer.");

			onEdt(() -> {
				paintOnce(panel);
				return null;
			});
			assertEquals(1, hotspotLayer.getHotspotCollections(),
					"Without request/timeout, hotspot refresh should be skipped.");

			panel.requestHotspotRefresh();
			onEdt(() -> {
				paintOnce(panel);
				return null;
			});
			assertEquals(2, hotspotLayer.getHotspotCollections(), "Explicit refresh request should force recollect.");

			Thread.sleep(250L);
			onEdt(() -> {
				paintOnce(panel);
				return null;
			});
			assertEquals(3, hotspotLayer.getHotspotCollections(), "Refresh cadence timeout should recollect hotspots.");
		}
		finally {
			onEdt(() -> {
				panel.destroy();
				return null;
			});
		}
	}

	@Test
	void shouldHandleStressUpdateDisplayAndDragEventsWithoutErrors() throws Exception {
		CountingLayer layer = new CountingLayer(new Color(0x99, 0x88, 0x22));
		Fixture fixture = createFixture(false, layer);
		MapPanel panel = fixture.panel();
		StubMapDisplay mapDisplay = fixture.map();
		ExecutorService workers = Executors.newFixedThreadPool(3);

		try {
			onEdt(() -> {
				panel.setMouseDragger();
				paintOnce(panel);
				return null;
			});

			int workerIterations = 220;
			CountDownLatch gate = new CountDownLatch(1);
			List<Future<?>> futures = new ArrayList<>();
			for (int t = 0; t < 3; t++) {
				futures.add(workers.submit(() -> {
					gate.await();
					for (int i = 0; i < workerIterations; i++) {
						panel.updateDisplay();
					}
					return null;
				}));
			}
			gate.countDown();

			onEdt(() -> {
				fireMousePressed(panel, WIDTH / 2, HEIGHT / 2);
				return null;
			});

			int dragIterations = 260;
			for (int i = 0; i < dragIterations; i++) {
				final int x = 30 + (i % (WIDTH - 60));
				final int y = 30 + ((i * 3) % (HEIGHT - 60));
				final int frame = i;
				onEdt(() -> {
					fireMouseDragged(panel, x, y);
					panel.updateDisplay();
					if ((frame % 5) == 0) {
						paintOnce(panel);
					}
					return null;
				});
			}

			for (Future<?> f : futures) {
				f.get(30, TimeUnit.SECONDS);
			}

			onEdt(() -> {
				fireMouseReleased(panel, WIDTH / 2, HEIGHT / 2);
				paintOnce(panel);
				return null;
			});

			awaitTrue(() -> panel.getRenderWorkerSnapshot().isIdle(), Duration.ofSeconds(8));
			onEdt(() -> {
				paintOnce(panel);
				return null;
			});

			assertTrue(mapDisplay.getDrawCalls() > 0, "Map should have been redrawn during stress run.");
			assertTrue(layer.getRenderCalls() > 0, "Layer renderer should be called during stress run.");
			assertFalse(panel.getRenderWorkerSnapshot().mapError(), "MapPanel should not enter error state.");
			assertFalse(panel.isChanging(), "Drag state should be reset after mouse release.");
		}
		finally {
			workers.shutdownNow();
			onEdt(() -> {
				panel.destroy();
				return null;
			});
		}
	}

	private Fixture createFixture(boolean benchmarkSynchronousMode, CountingLayer... layers) throws Exception {
		return onEdt(() -> {
			MapPanel panel = new MapPanel(new StubUIContext());
			panel.setSize(new Dimension(WIDTH, HEIGHT));
			panel.setPreferredSize(new Dimension(WIDTH, HEIGHT));
			panel.setBenchmarkSynchronousMode(benchmarkSynchronousMode);

			StubMapDisplay mapDisplay = new StubMapDisplay();
			setField(panel, "marsMap", mapDisplay);
			setField(panel, "centerCoords", DEFAULT_CENTER);

			for (CountingLayer layer : layers) {
				panel.addMapLayer(layer);
			}

			panel.updateDisplay();
			return new Fixture(panel, mapDisplay);
		});
	}

	private static void paintOnce(MapPanel panel) {
		BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2d = image.createGraphics();
		try {
			panel.paintComponent(g2d);
		}
		finally {
			g2d.dispose();
		}
	}

	private static void paintFrames(MapPanel panel, int frameCount) {
		for (int i = 0; i < frameCount; i++) {
			paintOnce(panel);
		}
	}

	private static void fireMousePressed(MapPanel panel, int x, int y) {
		var event = new java.awt.event.MouseEvent(panel,
				java.awt.event.MouseEvent.MOUSE_PRESSED,
				System.currentTimeMillis(),
				java.awt.event.MouseEvent.BUTTON1_DOWN_MASK,
				x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
		for (var listener : panel.getMouseListeners()) {
			listener.mousePressed(event);
		}
	}

	private static void fireMouseDragged(MapPanel panel, int x, int y) {
		var event = new java.awt.event.MouseEvent(panel,
				java.awt.event.MouseEvent.MOUSE_DRAGGED,
				System.currentTimeMillis(),
				java.awt.event.MouseEvent.BUTTON1_DOWN_MASK,
				x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
		for (var listener : panel.getMouseMotionListeners()) {
			listener.mouseDragged(event);
		}
	}

	private static void fireMouseReleased(MapPanel panel, int x, int y) {
		var event = new java.awt.event.MouseEvent(panel,
				java.awt.event.MouseEvent.MOUSE_RELEASED,
				System.currentTimeMillis(),
				0,
				x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
		for (var listener : panel.getMouseListeners()) {
			listener.mouseReleased(event);
		}
	}

	private static MapPanel.LayerCacheSnapshot getLayerCacheSnapshot(MapPanel panel, MapLayer layer) {
		MapPanel.LayerCacheSnapshot snapshot = panel.getLayerCacheSnapshot(layer);
		assertNotNull(snapshot, "Expected layer cache for " + layer.getClass().getSimpleName());
		return snapshot;
	}

	private static void setField(Object target, String fieldName, Object value) throws Exception {
		Field field = target.getClass().getDeclaredField(fieldName);
		field.setAccessible(true);
		field.set(target, value);
	}

	private static void awaitTrue(CheckedBooleanSupplier condition, Duration timeout) throws Exception {
		long deadline = System.nanoTime() + timeout.toNanos();
		while (System.nanoTime() < deadline) {
			if (condition.getAsBoolean()) {
				return;
			}
			Thread.sleep(20L);
		}
		assertTrue(condition.getAsBoolean(), "Condition not met within " + timeout.toMillis() + " ms.");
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

	@FunctionalInterface
	private interface CheckedBooleanSupplier {
		boolean getAsBoolean() throws Exception;
	}
}
