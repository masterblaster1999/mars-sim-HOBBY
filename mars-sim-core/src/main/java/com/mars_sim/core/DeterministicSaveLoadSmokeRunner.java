/*
 * Mars Simulation Project
 * DeterministicSaveLoadSmokeRunner.java
 * @date 2026-02-27
 */

package com.mars_sim.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.RandomUtil;

/**
 * Shared deterministic smoke runner for exercising new -> save -> load flows.
 */
public final class DeterministicSaveLoadSmokeRunner {

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";

	private static final Duration SAVE_TIMEOUT = Duration.ofSeconds(90);

	private DeterministicSaveLoadSmokeRunner() {
	}

	/**
	 * Runs a deterministic smoke cycle:
	 * 1) start a new sim with the supplied builder,
	 * 2) advance fixed pulses,
	 * 3) save to fixture,
	 * 4) load fixture through SimulationBuilder load path,
	 * 5) verify core invariants.
	 */
	public static SmokeResult run(String smokeId, SimulationBuilder bootstrapBuilder, Path outputDir,
			long seed, long pulseBudget, Duration pulseAdvanceTimeout, Consumer<String> statusConsumer)
			throws IOException, InterruptedException {

		Objects.requireNonNull(smokeId, "smokeId");
		Objects.requireNonNull(bootstrapBuilder, "bootstrapBuilder");
		Objects.requireNonNull(outputDir, "outputDir");
		Objects.requireNonNull(pulseAdvanceTimeout, "pulseAdvanceTimeout");
		if (seed < 0L) {
			throw new IllegalArgumentException("Seed must be non-negative.");
		}
		if (pulseBudget < 0L) {
			throw new IllegalArgumentException("Pulse budget must be non-negative.");
		}

		String oldMode = System.getProperty(PROP_MODE);
		String oldFile = System.getProperty(PROP_FILE);
		String oldSeed = System.getProperty(PROP_SEED);
		String oldStrict = System.getProperty(PROP_STRICT);

		Path fixtureDir = outputDir.toAbsolutePath();
		Files.createDirectories(fixtureDir);
		Path saveFile = fixtureDir.resolve(smokeId + "-seed-" + seed + ".sim");
		Path replayFile = fixtureDir.resolve(smokeId + "-seed-" + seed + ".replay");

		try {
			Files.deleteIfExists(saveFile);
			Files.deleteIfExists(replayFile);

			configureReplayRecord(seed, replayFile);

			Simulation bootstrap = bootstrapBuilder.start(statusConsumer);
			Snapshot baseline;
			try {
				requireLoadedPopulation("bootstrap", bootstrap);
				advancePulses(bootstrap, pulseBudget, pulseAdvanceTimeout);
				baseline = captureSnapshot(bootstrap);
				saveSimulation(bootstrap, saveFile, SAVE_TIMEOUT);
			}
			finally {
				bootstrap.stop();
				bootstrap.endSimulation();
			}

			configureReplayOff();
			Simulation.instance().stop();
			Simulation.instance().endSimulation();

			SimulationBuilder loadBuilder = new SimulationBuilder();
			loadBuilder.setSimFile(saveFile.toString());
			Simulation loaded = loadBuilder.start(statusConsumer);
			try {
				requireLoadedPopulation("loaded", loaded);
				Snapshot loadedSnapshot = captureSnapshot(loaded);

				if (baseline.totalPulses != loadedSnapshot.totalPulses) {
					throw new IllegalStateException("Loaded total pulses mismatch. Expected "
							+ baseline.totalPulses + " but found " + loadedSnapshot.totalPulses + ".");
				}
				if (baseline.settlementCount != loadedSnapshot.settlementCount) {
					throw new IllegalStateException("Loaded settlement count mismatch. Expected "
							+ baseline.settlementCount + " but found " + loadedSnapshot.settlementCount + ".");
				}
				if (baseline.peopleCount != loadedSnapshot.peopleCount) {
					throw new IllegalStateException("Loaded people count mismatch. Expected "
							+ baseline.peopleCount + " but found " + loadedSnapshot.peopleCount + ".");
				}
				if (baseline.robotCount != loadedSnapshot.robotCount) {
					throw new IllegalStateException("Loaded robot count mismatch. Expected "
							+ baseline.robotCount + " but found " + loadedSnapshot.robotCount + ".");
				}

				return new SmokeResult(saveFile, replayFile, loadedSnapshot.totalPulses,
						loadedSnapshot.settlementCount, loadedSnapshot.peopleCount, loadedSnapshot.robotCount);
			}
			finally {
				loaded.stop();
				loaded.endSimulation();
			}
		}
		finally {
			restoreProperty(PROP_MODE, oldMode);
			restoreProperty(PROP_FILE, oldFile);
			restoreProperty(PROP_SEED, oldSeed);
			restoreProperty(PROP_STRICT, oldStrict);
			SimulationReplayManager.instance().reloadFromSystemProperties();
			RandomUtil.reloadFromReplayConfig();
		}
	}

	private static void saveSimulation(Simulation sim, Path file, Duration timeout) throws InterruptedException {
		SaveListener callback = new SaveListener();
		sim.saveSimulation(Simulation.SaveType.SAVE_AS, file.toFile(), callback);

		String result = callback.await(timeout);
		if (!SimulationListener.SAVE_COMPLETED.equals(result)) {
			throw new IllegalStateException("Simulation save failed with status: " + result);
		}
	}

	private static Snapshot captureSnapshot(Simulation sim) {
		return new Snapshot(
				sim.getMasterClock().getTotalPulses(),
				sim.getUnitManager().getSettlements().size(),
				sim.getUnitManager().getPeople().size(),
				sim.getUnitManager().getRobots().size());
	}

	private static void requireLoadedPopulation(String stage, Simulation sim) {
		if (sim.getUnitManager().getSettlements().isEmpty()) {
			throw new IllegalStateException(stage + " simulation has no settlements.");
		}
		if (sim.getUnitManager().getPeople().isEmpty()) {
			throw new IllegalStateException(stage + " simulation has no people.");
		}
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

	/**
	 * A concise summary for CI logs.
	 */
	public record SmokeResult(Path saveFile, Path replayFile, long totalPulses,
			int settlementCount, int peopleCount, int robotCount) {
	}

	private record Snapshot(long totalPulses, int settlementCount, int peopleCount, int robotCount) {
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
