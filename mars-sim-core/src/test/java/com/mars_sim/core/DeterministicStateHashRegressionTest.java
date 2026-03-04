package com.mars_sim.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import com.mars_sim.core.building.BuildingManager;
import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.RandomUtil;

class DeterministicStateHashRegressionTest {

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";
	private static final String UPDATE_FIXTURE_PROP = "marssim.state.hash.update";

	private static final String FIXTURE_RESOURCE = "state-hash/single-settlement-seed-640111-p80.txt";
	private static final long FIXTURE_SEED = 640_111L;
	private static final int SAMPLE_INTERVAL_PULSES = 80;
	private static final int SAMPLE_COUNT = 2;
	private static final Duration PULSE_ADVANCE_TIMEOUT = Duration.ofSeconds(120);
	private static final Duration SAVE_TIMEOUT = Duration.ofSeconds(90);
	private static final Path OUTPUT_DIR = Path.of("target", "deterministic-sim-fixtures", "state-hash");
	private static final Path ACTUAL_TRACE_FILE = OUTPUT_DIR.resolve("single-settlement-seed-640111-p80.actual.txt");
	private static final Path REPLAY_FILE = OUTPUT_DIR.resolve("single-settlement-seed-640111-p80.replay");

	@Test
	void shouldMatchCanonicalStateHashesAtFixedPulseIntervals() throws Exception {
		String oldMode = System.getProperty(PROP_MODE);
		String oldFile = System.getProperty(PROP_FILE);
		String oldSeed = System.getProperty(PROP_SEED);
		String oldStrict = System.getProperty(PROP_STRICT);
		String oldDataDir = SimulationRuntime.getDataDir();
		LogConfigSnapshot logSnapshot = suppressNoisyLogs();

		try {
			Path localDataDir = OUTPUT_DIR.resolve("sim-data").toAbsolutePath();
			Files.createDirectories(localDataDir);
			SimulationRuntime.setDataDir(localDataDir.toString());
			Files.createDirectories(OUTPUT_DIR);

			configureReplayRecord(FIXTURE_SEED, REPLAY_FILE);
			Map<Integer, String> actualTrace = collectStateHashTrace();
			writeTrace(ACTUAL_TRACE_FILE, actualTrace, "actual");

			if (Boolean.getBoolean(UPDATE_FIXTURE_PROP)) {
				return;
			}

			Map<Integer, String> expectedTrace = loadExpectedTrace(FIXTURE_RESOURCE);
			assertFalse(expectedTrace.isEmpty(), "Expected state-hash fixture is empty: " + FIXTURE_RESOURCE);
			assertEquals(expectedTrace.keySet(), actualTrace.keySet(),
					"State-hash sampled pulse offsets changed. Inspect "
							+ ACTUAL_TRACE_FILE.toAbsolutePath() + ".");

			List<String> drifts = new ArrayList<>();
			for (Map.Entry<Integer, String> expected : expectedTrace.entrySet()) {
				String actual = actualTrace.get(expected.getKey());
				if (!expected.getValue().equals(actual)) {
					drifts.add("offset=" + expected.getKey()
							+ " expected=" + expected.getValue()
							+ " actual=" + actual);
				}
			}

			if (!drifts.isEmpty()) {
				fail("Deterministic state-hash drift detected (" + drifts.size()
						+ " sample(s)). Inspect " + ACTUAL_TRACE_FILE.toAbsolutePath()
						+ " and update fixture only for intentional behavior changes.\n"
						+ String.join("\n", drifts));
			}
		}
		finally {
			Simulation.instance().stop();
			Simulation.instance().endSimulation();
			restoreProperty(PROP_MODE, oldMode);
			restoreProperty(PROP_FILE, oldFile);
			restoreProperty(PROP_SEED, oldSeed);
			restoreProperty(PROP_STRICT, oldStrict);
			if (oldDataDir != null) {
				SimulationRuntime.setDataDir(oldDataDir);
			}
			SimulationReplayManager.instance().reloadFromSystemProperties();
			RandomUtil.reloadFromReplayConfig();
			restoreLogs(logSnapshot);
		}
	}

	private static Map<Integer, String> collectStateHashTrace() throws Exception {
		SimulationBuilder builder = new SimulationBuilder();
		builder.setScenarioName("Single Settlement");

		Simulation sim = builder.start(null);
		try {
			assertNotNull(sim.getUnitManager(), "Simulation should have a unit manager.");
			assertTrue(sim.getUnitManager().getSettlements().size() > 0, "Simulation should have settlements.");
			assertTrue(sim.getUnitManager().getPeople().size() > 0, "Simulation should have people.");

			Map<Integer, String> trace = new LinkedHashMap<>();
			long startPulse = sim.getMasterClock().getTotalPulses();

			for (int i = 0; i < SAMPLE_COUNT; i++) {
				int offset = i * SAMPLE_INTERVAL_PULSES;
				long targetPulse = startPulse + offset;
				advanceToPulse(sim, targetPulse, PULSE_ADVANCE_TIMEOUT);

				Path snapshotFile = OUTPUT_DIR.resolve("single-settlement-seed-" + FIXTURE_SEED
						+ "-sample-" + offset + ".sim");
				saveSimulation(sim, snapshotFile, SAVE_TIMEOUT);
				sim.stop();
				sim.endSimulation();

				SimulationBuilder loadBuilder = new SimulationBuilder();
				loadBuilder.setSimFile(snapshotFile.toAbsolutePath().toString());
				sim = loadBuilder.start(null);

				String canonical = buildCanonicalState(sim);
				trace.put(offset, sha256Hex(canonical));
			}

			return trace;
		}
		finally {
			sim.stop();
			sim.endSimulation();
		}
	}

	private static String buildCanonicalState(Simulation sim) {
		StringBuilder out = new StringBuilder(16_384);
		var unitManager = sim.getUnitManager();

		List<Settlement> settlements = unitManager.getSettlements().stream()
				.sorted(Comparator.comparing(Settlement::getName).thenComparingInt(Settlement::getIdentifier))
				.toList();

		out.append("settlements=").append(settlements.size())
				.append("|people=").append(unitManager.getPeople().size())
				.append("|robots=").append(unitManager.getRobots().size())
				.append('\n');

		for (Settlement settlement : settlements) {
			BuildingManager bm = settlement.getBuildingManager();
			int buildingCount = (bm == null ? 0 : bm.getNumBuildings());

			out.append("settlement|id=").append(settlement.getIdentifier())
					.append("|name=").append(normalizeText(settlement.getName()))
					.append("|citizens=").append(settlement.getNumCitizens())
					.append("|buildings=").append(buildingCount);
			out.append('\n');
		}

		return out.toString();
	}

	private static void advanceToPulse(Simulation sim, long targetPulse, Duration timeout) throws InterruptedException {
		MasterClock clock = sim.getMasterClock();
		long current = clock.getTotalPulses();
		if (targetPulse <= current) {
			return;
		}

		long deadlineNanos = System.nanoTime() + timeout.toNanos();
		sim.startClock(false);
		try {
			while (clock.getTotalPulses() < targetPulse) {
				if (System.nanoTime() > deadlineNanos) {
					throw new IllegalStateException("Timed out waiting for pulse " + targetPulse
							+ " (current=" + clock.getTotalPulses() + ").");
				}
				TimeUnit.MILLISECONDS.sleep(25L);
			}
		}
		finally {
			clock.stop();
			sim.stop();
		}
	}

	private static String sha256Hex(String payload) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest(payload.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder(digest.length * 2);
			for (byte b : digest) {
				hex.append(String.format(Locale.ROOT, "%02x", b));
			}
			return hex.toString();
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 algorithm not available.", e);
		}
	}

	private static String normalizeText(String value) {
		if ((value == null) || value.isBlank()) {
			return "n/a";
		}
		String compact = value.trim().replaceAll("\\s+", " ");
		return compact.replace('|', '/');
	}

	private static void saveSimulation(Simulation sim, Path file, Duration timeout) throws InterruptedException, IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		Files.deleteIfExists(file);

		SaveListener callback = new SaveListener();
		sim.saveSimulation(Simulation.SaveType.SAVE_AS, file.toFile(), callback);

		String result = callback.await(timeout);
		if (!SimulationListener.SAVE_COMPLETED.equals(result)) {
			throw new IllegalStateException("State hash snapshot save failed: " + result);
		}
	}

	private static Map<Integer, String> loadExpectedTrace(String resourcePath) throws IOException {
		Map<Integer, String> trace = new LinkedHashMap<>();
		try (InputStream stream = DeterministicStateHashRegressionTest.class.getClassLoader()
				.getResourceAsStream(resourcePath)) {
			assertNotNull(stream, "Missing state-hash fixture resource: " + resourcePath);
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
				String line;
				int lineNumber = 0;
				while ((line = reader.readLine()) != null) {
					lineNumber++;
					String trimmed = line.trim();
					if (trimmed.isEmpty() || trimmed.startsWith("#")) {
						continue;
					}
					String[] parts = trimmed.split("\\|");
					if (parts.length != 2) {
						throw new IllegalArgumentException("Invalid state-hash fixture line " + lineNumber
								+ " in " + resourcePath + ". Expected 2 columns (offset|hash).");
					}
					trace.put(Integer.parseInt(parts[0].trim()), parts[1].trim());
				}
			}
		}
		return trace;
	}

	private static void writeTrace(Path file, Map<Integer, String> trace, String type) throws IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		List<String> lines = new ArrayList<>();
		lines.add("# Deterministic state-hash trace (" + type + ")");
		lines.add("# generated.utc=" + Instant.now());
		lines.add("# seed=" + FIXTURE_SEED);
		lines.add("# sample.interval.pulses=" + SAMPLE_INTERVAL_PULSES);
		lines.add("# sample.count=" + SAMPLE_COUNT);
		for (Map.Entry<Integer, String> entry : trace.entrySet()) {
			lines.add(entry.getKey() + "|" + entry.getValue());
		}
		Files.write(file, lines, StandardCharsets.UTF_8);
	}

	private static void configureReplayRecord(long seed, Path replayPath) throws IOException {
		Files.createDirectories(replayPath.toAbsolutePath().getParent());
		Files.deleteIfExists(replayPath);

		System.setProperty(PROP_MODE, "record");
		System.setProperty(PROP_FILE, replayPath.toAbsolutePath().toString());
		System.setProperty(PROP_SEED, Long.toString(seed));
		System.setProperty(PROP_STRICT, "true");

		SimulationReplayManager.instance().reloadFromSystemProperties();
		RandomUtil.reloadFromReplayConfig();
	}

	private static void restoreProperty(String key, String value) {
		if (value == null) {
			System.clearProperty(key);
		}
		else {
			System.setProperty(key, value);
		}
	}

	private static LogConfigSnapshot suppressNoisyLogs() {
		Logger root = Logger.getLogger("");
		Level rootLevel = root.getLevel();
		List<Level> handlerLevels = new ArrayList<>();
		for (Handler handler : root.getHandlers()) {
			handlerLevels.add(handler.getLevel());
		}

		root.setLevel(Level.SEVERE);
		for (Handler handler : root.getHandlers()) {
			handler.setLevel(Level.SEVERE);
		}
		return new LogConfigSnapshot(rootLevel, handlerLevels);
	}

	private static void restoreLogs(LogConfigSnapshot snapshot) {
		if (snapshot == null) {
			return;
		}
		Logger root = Logger.getLogger("");
		root.setLevel(snapshot.rootLevel());
		Handler[] handlers = root.getHandlers();
		for (int i = 0; i < handlers.length && i < snapshot.handlerLevels().size(); i++) {
			handlers[i].setLevel(snapshot.handlerLevels().get(i));
		}
	}

	private record LogConfigSnapshot(Level rootLevel, List<Level> handlerLevels) {
	}

	private static final class SaveListener implements SimulationListener {
		private final CountDownLatch latch = new CountDownLatch(1);
		private volatile String action;

		@Override
		public void eventPerformed(String action) {
			this.action = action;
			latch.countDown();
		}

		private String await(Duration timeout) throws InterruptedException {
			boolean completed = latch.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
			return completed ? action : "SAVE_TIMEOUT";
		}
	}
}
