package com.mars_sim.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class SaveFileCompatibilityRegressionTest {

	private static final String FIXTURE_ROOT = "save-compat/";
	private static final String MANIFEST_RESOURCE = FIXTURE_ROOT + "fixtures.txt";
	private static final String ROUNDTRIP_PROP = "marssim.save.compat.roundtrip";
	private static final Duration SAVE_TIMEOUT = Duration.ofSeconds(90);

	@Test
	void shouldLoadVersionedFixturesAndRoundTripWithoutDataLoss() throws Exception {
		String oldDataDir = SimulationRuntime.getDataDir();

		try {
			Path outputRoot = Path.of("target", "save-compat").toAbsolutePath();
			Files.createDirectories(outputRoot);

			Path localDataDir = outputRoot.resolve("sim-data");
			Files.createDirectories(localDataDir);
			SimulationRuntime.setDataDir(localDataDir.toString());

			List<FixtureDescriptor> fixtures = loadFixtureManifest();
			assertFalse(fixtures.isEmpty(), "No save compatibility fixtures defined.");

			boolean runRoundTrip = Boolean.parseBoolean(System.getProperty(ROUNDTRIP_PROP, "true"));

			for (FixtureDescriptor fixture : fixtures) {
				validateFixture(fixture, outputRoot, runRoundTrip);
			}
		}
		finally {
			Simulation.instance().stop();
			Simulation.instance().endSimulation();
			if (oldDataDir != null) {
				SimulationRuntime.setDataDir(oldDataDir);
			}
		}
	}

	private static void validateFixture(FixtureDescriptor fixture, Path outputRoot, boolean runRoundTrip)
			throws Exception {

		Path fixtureFile = materializeFixture(fixture, outputRoot);
		Snapshot loaded = loadSnapshot(fixtureFile);

		assertEquals(fixture.expectedSettlements(), loaded.settlementCount(),
				"Settlement count mismatch for fixture " + fixture.id() + " (source " + fixture.sourceVersion() + ").");
		assertEquals(fixture.expectedPeople(), loaded.peopleCount(),
				"People count mismatch for fixture " + fixture.id() + " (source " + fixture.sourceVersion() + ").");
		assertEquals(fixture.expectedRobots(), loaded.robotCount(),
				"Robot count mismatch for fixture " + fixture.id() + " (source " + fixture.sourceVersion() + ").");
		assertTrue(loaded.totalPulses() > 0L, "Loaded pulses should be > 0 for fixture " + fixture.id() + ".");

		if (!runRoundTrip) {
			return;
		}

		Path roundTripFile = outputRoot.resolve("roundtrip")
				.resolve(fixture.id() + "-roundtrip.sim");
		Snapshot roundTripped = roundTripSnapshot(fixtureFile, roundTripFile);

		assertTrue(Files.exists(roundTripFile), "Round-trip save file missing for fixture " + fixture.id() + ".");
		assertTrue(Files.size(roundTripFile) > 0L, "Round-trip save file is empty for fixture " + fixture.id() + ".");

		assertEquals(loaded.settlementCount(), roundTripped.settlementCount(),
				"Round-trip settlement mismatch for fixture " + fixture.id() + ".");
		assertEquals(loaded.peopleCount(), roundTripped.peopleCount(),
				"Round-trip people mismatch for fixture " + fixture.id() + ".");
		assertEquals(loaded.robotCount(), roundTripped.robotCount(),
				"Round-trip robot mismatch for fixture " + fixture.id() + ".");
		assertTrue(roundTripped.totalPulses() > 0L,
				"Round-trip pulses should be > 0 for fixture " + fixture.id() + ".");
	}

	private static Snapshot loadSnapshot(Path saveFile) {
		Simulation sim = loadSimulation(saveFile);
		try {
			return snapshot(sim);
		}
		finally {
			sim.stop();
			sim.endSimulation();
		}
	}

	private static Snapshot roundTripSnapshot(Path originalSaveFile, Path roundTripFile) throws Exception {
		Simulation sim = loadSimulation(originalSaveFile);
		try {
			saveSimulation(sim, roundTripFile);
		}
		finally {
			sim.stop();
			sim.endSimulation();
		}

		return loadSnapshot(roundTripFile);
	}

	private static Simulation loadSimulation(Path saveFile) {
		Simulation.instance().stop();
		Simulation.instance().endSimulation();

		SimulationBuilder builder = new SimulationBuilder();
		builder.setSimFile(saveFile.toAbsolutePath().toString());
		return builder.start(null);
	}

	private static void saveSimulation(Simulation sim, Path saveFile) throws Exception {
		Files.createDirectories(saveFile.getParent());
		Files.deleteIfExists(saveFile);

		SaveListener callback = new SaveListener();
		sim.saveSimulation(Simulation.SaveType.SAVE_AS, saveFile.toFile(), callback);

		String result = callback.await(SAVE_TIMEOUT);
		assertEquals(SimulationListener.SAVE_COMPLETED, result,
				"Round-trip save failed for " + saveFile.getFileName() + ".");
	}

	private static Snapshot snapshot(Simulation sim) {
		return new Snapshot(
				sim.getMasterClock().getTotalPulses(),
				sim.getUnitManager().getSettlements().size(),
				sim.getUnitManager().getPeople().size(),
				sim.getUnitManager().getRobots().size());
	}

	private static List<FixtureDescriptor> loadFixtureManifest() throws IOException {
		List<FixtureDescriptor> descriptors = new ArrayList<>();

		try (InputStream stream = SaveFileCompatibilityRegressionTest.class.getClassLoader()
				.getResourceAsStream(MANIFEST_RESOURCE)) {
			assertNotNull(stream, "Missing fixture manifest resource: " + MANIFEST_RESOURCE);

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
					if (parts.length != 6) {
						throw new IllegalArgumentException("Invalid fixture manifest entry at line " + lineNumber
								+ ". Expected 6 columns but found " + parts.length + ".");
					}

					descriptors.add(new FixtureDescriptor(
							parts[0].trim(),
							parts[1].trim(),
							parts[2].trim(),
							Integer.parseInt(parts[3].trim()),
							Integer.parseInt(parts[4].trim()),
							Integer.parseInt(parts[5].trim())));
				}
			}
		}

		return descriptors;
	}

	private static Path materializeFixture(FixtureDescriptor fixture, Path outputRoot) throws IOException {
		String resource = FIXTURE_ROOT + fixture.resourcePath();
		try (InputStream stream = SaveFileCompatibilityRegressionTest.class.getClassLoader()
				.getResourceAsStream(resource)) {
			assertNotNull(stream, "Missing fixture resource: " + resource);

			Path target = outputRoot.resolve("fixtures").resolve(fixture.id() + ".sim");
			Files.createDirectories(target.getParent());
			Files.copy(stream, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			return target;
		}
	}

	private record FixtureDescriptor(String id, String resourcePath, String sourceVersion,
			int expectedSettlements, int expectedPeople, int expectedRobots) {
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
