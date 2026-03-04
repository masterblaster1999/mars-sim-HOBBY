/*
 * Mars Simulation Project
 * SimulationReplayManager.java
 * @date 2026-02-25
 */
package com.mars_sim.core.replay;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import com.mars_sim.core.logging.SimLogger;

/**
 * Core deterministic simulation replay manager.
 *
 * <p>Modes are configured using system properties:</p>
 * <ul>
 * <li>{@code marssim.replay.mode} = {@code off|record|replay}</li>
 * <li>{@code marssim.replay.file} = path to replay log</li>
 * <li>{@code marssim.replay.seed} = seed used for deterministic RNG</li>
 * <li>{@code marssim.replay.strict} = {@code true|false} (default false)</li>
 * </ul>
 *
 * <p>Random calls and decisions are recorded as compact line events.</p>
 */
public final class SimulationReplayManager {

	public enum Mode {
		OFF,
		RECORD,
		REPLAY
	}

	private static final SimLogger logger = SimLogger.getLogger(SimulationReplayManager.class.getName());

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";

	private static final String DEFAULT_FILE = "replay/sim-replay.log";

	private static final class RandomEvent {
		private final long index;
		private final String op;
		private final String arg;
		private final String value;

		private RandomEvent(long index, String op, String arg, String value) {
			this.index = index;
			this.op = op;
			this.arg = arg;
			this.value = value;
		}
	}

	private static final class DecisionEvent {
		private final String source;
		private final String action;
		private final String payload;

		private DecisionEvent(String source, String action, String payload) {
			this.source = source;
			this.action = action;
			this.payload = payload;
		}
	}

	private static final SimulationReplayManager INSTANCE = new SimulationReplayManager();

	private volatile Mode mode;
	private volatile Path replayFile;
	private volatile long seed;
	private volatile boolean strict;

	private BufferedWriter writer;
	private long recordRandomIndex = 0L;
	private long replayRandomIndex = 0L;
	private int replayDecisionIndex = 0;
	private List<RandomEvent> replayRandomEvents = List.of();
	private List<DecisionEvent> replayDecisionEvents = List.of();
	private boolean closeHookRegistered;

	private SimulationReplayManager() {
		reloadFromSystemProperties();
	}

	public static SimulationReplayManager instance() {
		return INSTANCE;
	}

	/**
	 * Reloads replay configuration from system properties.
	 *
	 * <p>Intended for deterministic integration tests that need to switch between
	 * record and replay in the same JVM.</p>
	 */
	public synchronized void reloadFromSystemProperties() {
		closeQuietly();

		mode = parseMode(System.getProperty(PROP_MODE, "off"));
		replayFile = Paths.get(System.getProperty(PROP_FILE, DEFAULT_FILE));
		strict = Boolean.parseBoolean(System.getProperty(PROP_STRICT, "false"));
		seed = resolveSeed(System.getProperty(PROP_SEED));

		recordRandomIndex = 0L;
		replayRandomIndex = 0L;
		replayDecisionIndex = 0;
		replayRandomEvents = List.of();
		replayDecisionEvents = List.of();

		if (mode == Mode.RECORD) {
			initRecord();
		}
		else if (mode == Mode.REPLAY) {
			initReplay();
		}
	}

	public Mode getMode() {
		return mode;
	}

	public boolean isRecordMode() {
		return mode == Mode.RECORD;
	}

	public boolean isReplayMode() {
		return mode == Mode.REPLAY;
	}

	public boolean isActive() {
		return mode != Mode.OFF;
	}

	public long getSeed() {
		return seed;
	}

	public synchronized void recordRandomInt(int bound, int value) {
		if (!isRecordMode()) {
			return;
		}
		writeLine("R|" + recordRandomIndex++ + "|I|" + bound + "|" + value);
	}

	public synchronized void recordRandomDouble(double value) {
		if (!isRecordMode()) {
			return;
		}
		writeLine("R|" + recordRandomIndex++ + "|D||" + Double.toString(value));
	}

	public synchronized int consumeRandomInt(int bound) {
		RandomEvent event = getReplayRandomEvent("I");
		if (event == null) {
			throw new IllegalStateException("Replay exhausted while reading random int bound=" + bound);
		}

		int recordedBound = Integer.parseInt(event.arg);
		if (recordedBound != bound) {
			String msg = "Replay random-int bound mismatch at #" + event.index + ": expected "
					+ bound + ", recorded " + recordedBound;
			if (strict) {
				throw new IllegalStateException(msg);
			}
			logger.warning(msg);
		}
		return Integer.parseInt(event.value);
	}

	public synchronized double consumeRandomDouble() {
		RandomEvent event = getReplayRandomEvent("D");
		if (event == null) {
			throw new IllegalStateException("Replay exhausted while reading random double");
		}
		return Double.parseDouble(event.value);
	}

	/**
	 * Records a player/system decision event in compact form.
	 */
	public synchronized void recordDecision(String source, String action, String payload) {
		String src = safeText(source);
		String act = safeText(action);
		String data = safeText(payload);

		if (isRecordMode()) {
			String encodedPayload = Base64.getUrlEncoder().withoutPadding()
					.encodeToString(data.getBytes(StandardCharsets.UTF_8));
			writeLine("D|" + src + "|" + act + "|" + encodedPayload);
		}
		else if (isReplayMode()) {
			verifyDecision(src, act, data);
		}
	}

	private void verifyDecision(String source, String action, String payload) {
		if (replayDecisionEvents.isEmpty()) {
			return;
		}
		if (replayDecisionIndex >= replayDecisionEvents.size()) {
			if (strict) {
				throw new IllegalStateException("No replay decision left for " + source + "/" + action);
			}
			return;
		}

		DecisionEvent expected = replayDecisionEvents.get(replayDecisionIndex);
		boolean matches = expected.source.equals(source)
				&& expected.action.equals(action)
				&& expected.payload.equals(payload);

		if (matches) {
			replayDecisionIndex++;
			return;
		}

		String msg = "Replay decision mismatch at #" + replayDecisionIndex
				+ ": expected " + expected.source + "/" + expected.action
				+ ", got " + source + "/" + action;
		if (strict) {
			throw new IllegalStateException(msg);
		}
		logger.warning(msg);
		replayDecisionIndex++;
	}

	private RandomEvent getReplayRandomEvent(String expectedOp) {
		if (!isReplayMode()) {
			return null;
		}
		if (replayRandomIndex >= replayRandomEvents.size()) {
			return null;
		}

		RandomEvent event = replayRandomEvents.get((int) replayRandomIndex++);
		if (!event.op.equals(expectedOp)) {
			String msg = "Replay op mismatch at #" + event.index + ": expected " + expectedOp
					+ ", recorded " + event.op;
			if (strict) {
				throw new IllegalStateException(msg);
			}
			logger.warning(msg);
		}
		return event;
	}

	private void initRecord() {
		try {
			Path parent = replayFile.toAbsolutePath().getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}

			writer = Files.newBufferedWriter(replayFile,
					StandardCharsets.UTF_8,
					StandardOpenOption.CREATE,
					StandardOpenOption.TRUNCATE_EXISTING,
					StandardOpenOption.WRITE);
			writeLine("S|" + seed);
			writeLine("M|record");
			logger.info("Replay record enabled at " + replayFile.toAbsolutePath() + " seed=" + seed);

			if (!closeHookRegistered) {
				Runtime.getRuntime().addShutdownHook(new Thread(this::closeQuietly, "sim-replay-close"));
				closeHookRegistered = true;
			}
		}
		catch (IOException ioe) {
			throw new IllegalStateException("Cannot initialize replay record file " + replayFile, ioe);
		}
	}

	private void initReplay() {
		if (!Files.exists(replayFile)) {
			throw new IllegalStateException("Replay file not found: " + replayFile.toAbsolutePath());
		}

		List<RandomEvent> randomEvents = new ArrayList<>();
		List<DecisionEvent> decisionEvents = new ArrayList<>();
		long maxRandomIndex = -1L;
		Long fileSeed = null;

		try {
			List<String> lines = Files.readAllLines(replayFile, StandardCharsets.UTF_8);
			for (String line : lines) {
				if ((line == null) || line.isBlank()) {
					continue;
				}

				String[] parts = line.split("\\|", 5);
				if (parts.length <= 0) {
					continue;
				}

				switch (parts[0]) {
					case "S" -> {
						if (parts.length >= 2) {
							try {
								fileSeed = Long.parseLong(parts[1]);
							}
							catch (NumberFormatException nfe) {
								// ignore malformed seed header
							}
						}
					}
					case "R" -> {
						if (parts.length < 5) {
							continue;
						}
						long idx = Long.parseLong(parts[1]);
						randomEvents.add(new RandomEvent(idx, parts[2], parts[3], parts[4]));
						if (idx > maxRandomIndex) {
							maxRandomIndex = idx;
						}
					}
					case "D" -> {
						if (parts.length < 4) {
							continue;
						}
						String payloadEncoded = (parts.length >= 4 ? parts[3] : "");
						String payload = decodePayload(payloadEncoded);
						decisionEvents.add(new DecisionEvent(parts[1], parts[2], payload));
					}
					default -> {
						// ignore future event versions
					}
				}
			}
		}
		catch (IOException ioe) {
			throw new IllegalStateException("Cannot read replay file " + replayFile.toAbsolutePath(), ioe);
		}

		replayRandomEvents = randomEvents;
		replayDecisionEvents = decisionEvents;
		recordRandomIndex = maxRandomIndex + 1;
		verifyFileSeed(fileSeed);

		logger.info("Replay mode enabled from " + replayFile.toAbsolutePath()
				+ " randomEvents=" + replayRandomEvents.size()
				+ " decisions=" + replayDecisionEvents.size()
				+ " seed=" + seed);
	}

	private synchronized void writeLine(String line) {
		if (writer == null) {
			return;
		}
		try {
			writer.write(line);
			writer.newLine();
			writer.flush();
		}
		catch (IOException ioe) {
			throw new IllegalStateException("Cannot write replay event", ioe);
		}
	}

	private synchronized void closeQuietly() {
		if (writer == null) {
			return;
		}
		try {
			writer.flush();
			writer.close();
		}
		catch (IOException ioe) {
			logger.warning("Could not close replay writer: " + ioe.getMessage());
		}
		finally {
			writer = null;
		}
	}

	private static String decodePayload(String encoded) {
		if ((encoded == null) || encoded.isEmpty()) {
			return "";
		}
		try {
			byte[] decoded = Base64.getUrlDecoder().decode(encoded);
			return new String(decoded, StandardCharsets.UTF_8);
		}
		catch (IllegalArgumentException iae) {
			return "";
		}
	}

	private static String safeText(String value) {
		if (value == null) {
			return "";
		}
		return value.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
	}

	private static Mode parseMode(String raw) {
		if (raw == null) {
			return Mode.OFF;
		}
		String v = raw.trim().toLowerCase();
		return switch (v) {
			case "record" -> Mode.RECORD;
			case "replay" -> Mode.REPLAY;
			default -> Mode.OFF;
		};
	}

	private static long parseSeed(String raw, long defaultSeed) {
		if (raw == null || raw.isBlank()) {
			return defaultSeed;
		}
		try {
			return Long.parseLong(raw.trim());
		}
		catch (NumberFormatException nfe) {
			return defaultSeed;
		}
	}

	private long resolveSeed(String rawSeed) {
		if (rawSeed != null && !rawSeed.isBlank()) {
			return parseSeed(rawSeed, System.nanoTime());
		}

		if (mode == Mode.REPLAY) {
			Long headerSeed = readSeedHeader();
			if (headerSeed != null) {
				return headerSeed.longValue();
			}
			return 1L;
		}

		return System.nanoTime();
	}

	private Long readSeedHeader() {
		if (!Files.exists(replayFile)) {
			return null;
		}

		try {
			for (String line : Files.readAllLines(replayFile, StandardCharsets.UTF_8)) {
				if (line == null || line.isBlank()) {
					continue;
				}
				if (line.startsWith("S|")) {
					String[] parts = line.split("\\|", 2);
					if (parts.length >= 2) {
						try {
							return Long.valueOf(parts[1]);
						}
						catch (NumberFormatException nfe) {
							return null;
						}
					}
				}
			}
		}
		catch (IOException ioe) {
			logger.warning("Could not read replay seed header: " + ioe.getMessage());
		}

		return null;
	}

	private void verifyFileSeed(Long fileSeed) {
		if (fileSeed == null) {
			return;
		}

		if (fileSeed.longValue() == seed) {
			return;
		}

		String msg = "Replay seed mismatch: file seed=" + fileSeed + ", active seed=" + seed;
		if (strict) {
			throw new IllegalStateException(msg);
		}
		logger.warning(msg);
	}
}
