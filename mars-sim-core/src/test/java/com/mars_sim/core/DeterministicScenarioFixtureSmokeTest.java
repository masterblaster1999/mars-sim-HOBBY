package com.mars_sim.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.configuration.Scenario;
import com.mars_sim.core.configuration.ScenarioConfig;
import com.mars_sim.core.structure.SettlementBuilder;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.RandomUtil;

class DeterministicScenarioFixtureSmokeTest {

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";

	private static final Path FIXTURE_DIR = Path.of("target", "deterministic-sim-fixtures");
	private static final Path REPLAY_DIR = FIXTURE_DIR.resolve("replay");
	private static final Duration PULSE_ADVANCE_TIMEOUT = Duration.ofSeconds(45);
	private static final long FIXTURE_SEED = 640_111L;

	private enum Stage {
		EARLY("early", 0L),
		MID("mid", 80L),
		LATE("late", 220L);

		private final String id;
		private final long cumulativePulseBudget;

		Stage(String id, long cumulativePulseBudget) {
			this.id = id;
			this.cumulativePulseBudget = cumulativePulseBudget;
		}

		private String fileName() {
			return "single-settlement-" + id + "-seed-" + FIXTURE_SEED + ".sim";
		}
	}

	@Test
	void shouldCreateAndLoadDeterministicScenarioFixtures() throws Exception {
		String oldMode = System.getProperty(PROP_MODE);
		String oldFile = System.getProperty(PROP_FILE);
		String oldSeed = System.getProperty(PROP_SEED);
		String oldStrict = System.getProperty(PROP_STRICT);
		String oldDataDir = SimulationRuntime.getDataDir();
		LogConfigSnapshot logSnapshot = suppressNoisyLogs();

		try {
			Path localDataDir = Path.of("target", "sim-data").toAbsolutePath();
			Files.createDirectories(localDataDir);
			SimulationRuntime.setDataDir(localDataDir.toString());

			Files.createDirectories(FIXTURE_DIR);
			Files.createDirectories(REPLAY_DIR);

			configureReplayRecord(FIXTURE_SEED,
					REPLAY_DIR.resolve("single-settlement-seed-" + FIXTURE_SEED + ".replay"));

			Simulation sim = startSingleSettlementScenario();
			List<FixtureSnapshot> snapshots = new ArrayList<>();
			try {
				long previousBudget = 0L;
				for (Stage stage : Stage.values()) {
					long delta = stage.cumulativePulseBudget - previousBudget;
					if (delta > 0L) {
						advancePulses(sim, delta, PULSE_ADVANCE_TIMEOUT);
					}
					snapshots.add(saveFixture(sim, stage));
					previousBudget = stage.cumulativePulseBudget;
				}
			}
			finally {
				sim.stop();
			}

			// The fixture generation loop should reflect early -> mid -> late progression.
			assertTrue(snapshots.get(0).savedPulseCount() < snapshots.get(1).savedPulseCount(),
					"Expected MID fixture to have progressed beyond EARLY.");
			assertTrue(snapshots.get(1).savedPulseCount() < snapshots.get(2).savedPulseCount(),
					"Expected LATE fixture to have progressed beyond MID.");

			configureReplayOff();
			for (FixtureSnapshot snapshot : snapshots) {
				LoadedSnapshot loaded = loadFixture(snapshot.path());
				assertFixtureSmoke(snapshot, loaded);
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

	private FixtureSnapshot saveFixture(Simulation sim, Stage stage) throws Exception {
		Path path = FIXTURE_DIR.resolve(stage.fileName()).toAbsolutePath();
		Files.createDirectories(path.getParent());
		Files.deleteIfExists(path);

		int settlementCount = sim.getUnitManager().getSettlements().size();
		int peopleCount = sim.getUnitManager().getPeople().size();
		int robotCount = sim.getUnitManager().getRobots().size();
		long savedPulseCount = sim.getMasterClock().getTotalPulses();

		SaveCallback callback = new SaveCallback();
		sim.saveSimulation(Simulation.SaveType.SAVE_AS, path.toFile(), callback);
		assertEquals(SimulationListener.SAVE_COMPLETED, callback.result(),
				"Fixture save failed for stage " + stage.id + ".");

		assertTrue(Files.exists(path), "Fixture file missing for stage " + stage.id + ".");
		assertTrue(Files.size(path) > 0L, "Fixture file is empty for stage " + stage.id + ".");

		// saveSimulation() always restarts the clock; keep fixture creation deterministic.
		sim.stop();

		return new FixtureSnapshot(stage, path, savedPulseCount, settlementCount, peopleCount, robotCount);
	}

	private LoadedSnapshot loadFixture(Path fixturePath) {
		Simulation sim = Simulation.instance();
		sim.stop();
		sim.recreateSomeInstances(64);
		sim.loadSimulation(fixturePath.toFile());
		try {
			assertNotNull(sim.getUnitManager(), "Loaded simulation should have a unit manager.");
			assertNotNull(sim.getMasterClock(), "Loaded simulation should have a master clock.");
			return new LoadedSnapshot(sim.getMasterClock().getTotalPulses(),
					sim.getUnitManager().getSettlements().size(),
					sim.getUnitManager().getPeople().size(),
					sim.getUnitManager().getRobots().size(),
					sim.getMasterClock().isPaused());
		}
		finally {
			sim.stop();
		}
	}

	private static void assertFixtureSmoke(FixtureSnapshot expected, LoadedSnapshot actual) {
		assertEquals(expected.savedPulseCount(), actual.totalPulses(),
				"Loaded pulse count mismatch for " + expected.stage().id + ".");
		assertEquals(expected.settlementCount(), actual.settlementCount(),
				"Loaded settlement count mismatch for " + expected.stage().id + ".");
		assertEquals(expected.peopleCount(), actual.peopleCount(),
				"Loaded people count mismatch for " + expected.stage().id + ".");
		assertEquals(expected.robotCount(), actual.robotCount(),
				"Loaded robot count mismatch for " + expected.stage().id + ".");

		assertTrue(actual.settlementCount() > 0, "Smoke invariant: at least one settlement.");
		assertTrue(actual.peopleCount() > 0, "Smoke invariant: at least one person.");
		assertFalse(actual.paused(), "Loaded master clock should be resumable.");
	}

	private static Simulation startSingleSettlementScenario() {
		SimulationConfig simConfig = SimulationConfig.loadConfig();
		Simulation sim = Simulation.instance();
		sim.createNewSimulation(64);

		SettlementBuilder builder = new SettlementBuilder(sim, simConfig, null);
		ScenarioConfig config = new ScenarioConfig(simConfig);
		Scenario bootstrap = config.getItem("Single Settlement");
		builder.createInitialSettlements(bootstrap);
		return sim;
	}

	private static void advancePulses(Simulation sim, long pulseBudget, Duration timeout) throws InterruptedException {
		if (pulseBudget <= 0L) {
			return;
		}

		MasterClock clock = sim.getMasterClock();
		long startPulse = clock.getTotalPulses();
		long targetPulse = startPulse + pulseBudget;
		long deadlineNanos = System.nanoTime() + timeout.toNanos();

		sim.startClock(false);
		try {
			while (clock.getTotalPulses() < targetPulse) {
				if (System.nanoTime() > deadlineNanos) {
					throw new IllegalStateException("Timed out waiting to advance pulses to " + targetPulse
							+ " (currently at " + clock.getTotalPulses() + ").");
				}
				TimeUnit.MILLISECONDS.sleep(25L);
			}
		}
		finally {
			clock.stop();
			sim.stop();
		}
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

	private static void configureReplayOff() {
		System.setProperty(PROP_MODE, "off");
		System.clearProperty(PROP_FILE);
		System.clearProperty(PROP_SEED);
		System.clearProperty(PROP_STRICT);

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

	private record FixtureSnapshot(Stage stage, Path path, long savedPulseCount, int settlementCount,
			int peopleCount, int robotCount) {
	}

	private record LoadedSnapshot(long totalPulses, int settlementCount, int peopleCount, int robotCount,
			boolean paused) {
	}

	private record LogConfigSnapshot(Level rootLevel, List<Level> handlerLevels) {
	}

	private static final class SaveCallback implements SimulationListener {
		private volatile String result;

		@Override
		public void eventPerformed(String action) {
			result = action;
		}

		private String result() {
			return result;
		}
	}
}
