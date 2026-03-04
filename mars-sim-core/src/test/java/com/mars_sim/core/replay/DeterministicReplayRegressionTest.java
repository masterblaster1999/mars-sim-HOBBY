package com.mars_sim.core.replay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mars_sim.core.tool.RandomUtil;

class DeterministicReplayRegressionTest {

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";

	@TempDir
	Path tempDir;

	@Test
	void shouldReplayShortScenarioWithIdenticalOutputs() throws IOException {
		String oldMode = System.getProperty(PROP_MODE);
		String oldFile = System.getProperty(PROP_FILE);
		String oldSeed = System.getProperty(PROP_SEED);
		String oldStrict = System.getProperty(PROP_STRICT);

		try {
			Path replayFile = tempDir.resolve("short-scenario.replay");
			SimulationReplayManager.instance().reloadFromSystemProperties();
			RandomUtil.reloadFromReplayConfig();

			configureReplay("record", replayFile, "147258369", true);
			ScenarioSnapshot recorded = runShortScenario();

			assertTrue(Files.exists(replayFile), "Replay file created");
			List<String> replayLines = Files.readAllLines(replayFile);
			assertTrue(replayLines.stream().anyMatch(l -> l.startsWith("R|")), "Random events recorded");
			assertTrue(replayLines.stream().anyMatch(l -> l.startsWith("D|")), "Decision events recorded");

			configureReplay("replay", replayFile, null, true);
			ScenarioSnapshot replayed = runShortScenario();

			assertEquals(recorded.energyTrace, replayed.energyTrace, "Energy trace");
			assertEquals(recorded.approvedMissions, replayed.approvedMissions, "Approved mission count");
			assertEquals(recorded.finalEnergyBuffer, replayed.finalEnergyBuffer, "Final energy buffer");
			assertEquals(recorded.moraleTrace.size(), replayed.moraleTrace.size(), "Morale sample count");
			for (int i = 0; i < recorded.moraleTrace.size(); i++) {
				double expected = recorded.moraleTrace.get(i);
				double actual = replayed.moraleTrace.get(i);
				assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual),
						"Morale sample #" + i);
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

	private static ScenarioSnapshot runShortScenario() {
		SimulationReplayManager replay = SimulationReplayManager.instance();

		replay.recordDecision("Commander", "staffingPolicy", "rotationSols=3,leaveCap=8");
		replay.recordDecision("Commander", "queueReprioritization", "manufacturingBonus=25");

		int energyBuffer = 80;
		double morale = .62D;
		int approvedMissions = 0;
		List<Integer> energyTrace = new ArrayList<>();
		List<Double> moraleTrace = new ArrayList<>();

		for (int sol = 1; sol <= 8; sol++) {
			int generatedPower = 10 + RandomUtil.getRandomInt(8);
			int demandPower = 8 + RandomUtil.getRandomInt(6);
			double maintenanceLoad = RandomUtil.getRandomDouble(.4D, 1.8D);
			double moraleDrift = RandomUtil.getGaussian(0D, .1D);

			energyBuffer += generatedPower - demandPower - (int) Math.round(maintenanceLoad);
			boolean approveMission = (energyBuffer > 75) && (morale > .5D);
			if (approveMission) {
				approvedMissions++;
			}
			replay.recordDecision("Commander", "missionApproval",
					"sol=" + sol + ",approve=" + approveMission);

			morale = clamp01(morale + moraleDrift - (maintenanceLoad * .01D)
					+ (approveMission ? .01D : -.015D));

			energyTrace.add(energyBuffer);
			moraleTrace.add(morale);
		}

		return new ScenarioSnapshot(energyTrace, moraleTrace, approvedMissions, energyBuffer);
	}

	private static double clamp01(double value) {
		if (value < 0D) {
			return 0D;
		}
		if (value > 1D) {
			return 1D;
		}
		return value;
	}

	private static void configureReplay(String mode, Path replayFile, String seed, boolean strict) {
		System.setProperty(PROP_MODE, mode);
		System.setProperty(PROP_FILE, replayFile.toString());
		System.setProperty(PROP_STRICT, Boolean.toString(strict));
		restoreProperty(PROP_SEED, seed);

		SimulationReplayManager.instance().reloadFromSystemProperties();
		RandomUtil.reloadFromReplayConfig();
	}

	private static void restoreProperty(String name, String value) {
		if (value == null) {
			System.clearProperty(name);
		}
		else {
			System.setProperty(name, value);
		}
	}

	private record ScenarioSnapshot(List<Integer> energyTrace, List<Double> moraleTrace,
			int approvedMissions, int finalEnergyBuffer) {
	}
}
