/*
 * Mars Simulation Project
 * DeterministicLongRunSoakRunner.java
 * @date 2026-02-27
 */

package com.mars_sim.core;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.RandomUtil;

/**
 * Deterministic long-run soak runner for stability gates.
 *
 * <p>Runs headless for a fixed pulse budget and fails fast on:</p>
 * <ul>
 * <li>Deadlocked JVM threads</li>
 * <li>Pulse progression stalls</li>
 * <li>Abnormal heap growth across the run</li>
 * </ul>
 */
public final class DeterministicLongRunSoakRunner {

	private static final String PROP_MODE = "marssim.replay.mode";
	private static final String PROP_FILE = "marssim.replay.file";
	private static final String PROP_SEED = "marssim.replay.seed";
	private static final String PROP_STRICT = "marssim.replay.strict";

	private static final Duration POLL_INTERVAL = Duration.ofMillis(50);
	private static final Duration DEADLOCK_CHECK_INTERVAL = Duration.ofSeconds(2);
	private static final long BYTES_PER_MIB = 1024L * 1024L;

	private DeterministicLongRunSoakRunner() {
	}

	/**
	 * Runs a deterministic long-run soak cycle with runtime safety checks.
	 */
	public static SoakResult run(String soakId, SimulationBuilder builder, Path outputDir,
			long seed, long pulseBudget, Duration stallTimeout, Duration maxRuntime,
			int memorySamplePulseInterval, long maxHeapGrowthBytes, Consumer<String> statusConsumer)
			throws IOException, InterruptedException {

		Objects.requireNonNull(soakId, "soakId");
		Objects.requireNonNull(builder, "builder");
		Objects.requireNonNull(outputDir, "outputDir");
		Objects.requireNonNull(stallTimeout, "stallTimeout");
		Objects.requireNonNull(maxRuntime, "maxRuntime");
		if (seed < 0L) {
			throw new IllegalArgumentException("Seed must be non-negative.");
		}
		if (pulseBudget <= 0L) {
			throw new IllegalArgumentException("Pulse budget must be > 0.");
		}
		if (memorySamplePulseInterval <= 0) {
			throw new IllegalArgumentException("Memory sample pulse interval must be > 0.");
		}
		if (maxHeapGrowthBytes < 0L) {
			throw new IllegalArgumentException("Max heap growth bytes must be >= 0.");
		}

		String oldMode = System.getProperty(PROP_MODE);
		String oldFile = System.getProperty(PROP_FILE);
		String oldSeed = System.getProperty(PROP_SEED);
		String oldStrict = System.getProperty(PROP_STRICT);

		Path soakDir = outputDir.toAbsolutePath();
		Files.createDirectories(soakDir);
		Path replayFile = soakDir.resolve(soakId + "-seed-" + seed + ".replay");
		Path metricsFile = soakDir.resolve(soakId + "-seed-" + seed + ".metrics.properties");

		try {
			Files.deleteIfExists(replayFile);
			Files.deleteIfExists(metricsFile);

			configureReplayRecord(seed, replayFile);

			Simulation sim = builder.start(statusConsumer);
			try {
				requireLoadedPopulation(sim);
				return monitorSoak(sim, pulseBudget, stallTimeout, maxRuntime, memorySamplePulseInterval,
						maxHeapGrowthBytes, statusConsumer, replayFile, metricsFile, seed);
			}
			finally {
				sim.stop();
				sim.endSimulation();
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

	private static SoakResult monitorSoak(Simulation sim, long pulseBudget, Duration stallTimeout, Duration maxRuntime,
			int memorySamplePulseInterval, long maxHeapGrowthBytes, Consumer<String> statusConsumer,
			Path replayFile, Path metricsFile, long seed) throws InterruptedException, IOException {

		MasterClock clock = sim.getMasterClock();
		ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
		MemorySampler memorySampler = new MemorySampler();
		GcSnapshot gcStart = GcSnapshot.capture();

		long startPulse = clock.getTotalPulses();
		long targetPulse = startPulse + pulseBudget;
		long lastPulse = startPulse;
		long nextMemorySamplePulse = startPulse;

		long startNanos = System.nanoTime();
		long lastProgressNanos = startNanos;
		long nextDeadlockCheckNanos = startNanos;
		long completedPulseCount = startPulse;

		memorySampler.addSample();
		emitStatus(statusConsumer, "Soak started at pulse " + startPulse + ", target pulse " + targetPulse + ".");
		sim.startClock(false);
		try {
			while (completedPulseCount < targetPulse) {
				long now = System.nanoTime();
				completedPulseCount = clock.getTotalPulses();

				if (completedPulseCount > lastPulse) {
					lastPulse = completedPulseCount;
					lastProgressNanos = now;
				}
				else if ((now - lastProgressNanos) > stallTimeout.toNanos()) {
					throw new IllegalStateException("Pulse progression stalled for more than " + stallTimeout
							+ " at pulse " + completedPulseCount + ".");
				}

				if ((now - startNanos) > maxRuntime.toNanos()) {
					throw new IllegalStateException("Soak exceeded max runtime " + maxRuntime
							+ " before reaching pulse target. Current pulse=" + completedPulseCount
							+ ", target=" + targetPulse + ".");
				}

				if (now >= nextDeadlockCheckNanos) {
					assertNoDeadlocks(threadMXBean);
					nextDeadlockCheckNanos = now + DEADLOCK_CHECK_INTERVAL.toNanos();
				}

				if (completedPulseCount >= nextMemorySamplePulse) {
					memorySampler.addSample();
					nextMemorySamplePulse = completedPulseCount + memorySamplePulseInterval;
				}

				TimeUnit.MILLISECONDS.sleep(POLL_INTERVAL.toMillis());
			}
		}
		finally {
			clock.stop();
			sim.stop();
		}

		long endNanos = System.nanoTime();
		long finalPulse = clock.getTotalPulses();
		memorySampler.addSample();
		MemorySummary summary = memorySampler.summarize();
		GcSnapshot gcEnd = GcSnapshot.capture();

		if (summary.growthBytes() > maxHeapGrowthBytes) {
			throw new IllegalStateException("Abnormal heap growth detected. Growth="
					+ formatMiB(summary.growthBytes()) + " MiB, limit="
					+ formatMiB(maxHeapGrowthBytes) + " MiB.");
		}

		long durationMillis = TimeUnit.NANOSECONDS.toMillis(endNanos - startNanos);
		long completedPulses = Math.max(0L, finalPulse - startPulse);
		double pulsesPerSecond = computePulsesPerSecond(completedPulses, durationMillis);
		long gcCollectionCount = Math.max(0L, gcEnd.totalCollections() - gcStart.totalCollections());
		long gcPauseMillis = Math.max(0L, gcEnd.totalCollectionTimeMillis() - gcStart.totalCollectionTimeMillis());

		SoakResult result = new SoakResult(
				replayFile,
				metricsFile,
				seed,
				startPulse,
				targetPulse,
				finalPulse,
				durationMillis,
				completedPulses,
				pulsesPerSecond,
				summary.startBytes(),
				summary.endBytes(),
				summary.peakBytes(),
				summary.growthBytes(),
				summary.samples(),
				gcCollectionCount,
				gcPauseMillis);
		writeMetricsFile(metricsFile, result);

		emitStatus(statusConsumer, "Soak completed at pulse " + finalPulse + " in "
				+ result.durationMillis() + " ms. Throughput="
				+ result.pulsesPerSecond() + " pulses/s, GC pause="
				+ result.gcPauseMillis() + " ms, heap growth="
				+ formatMiB(result.heapGrowthBytes()) + " MiB.");
		return result;
	}

	private static void requireLoadedPopulation(Simulation sim) {
		if (sim.getUnitManager().getSettlements().isEmpty()) {
			throw new IllegalStateException("Soak simulation has no settlements.");
		}
		if (sim.getUnitManager().getPeople().isEmpty()) {
			throw new IllegalStateException("Soak simulation has no people.");
		}
	}

	private static void assertNoDeadlocks(ThreadMXBean threadMXBean) {
		long[] deadlocked = threadMXBean.findDeadlockedThreads();
		if ((deadlocked == null) || (deadlocked.length == 0)) {
			return;
		}

		ThreadInfo[] infos = threadMXBean.getThreadInfo(deadlocked, Integer.MAX_VALUE);
		StringBuilder names = new StringBuilder();
		for (ThreadInfo info : infos) {
			if (info == null) {
				continue;
			}
			if (names.length() > 0) {
				names.append(", ");
			}
			names.append(info.getThreadName());
		}
		throw new IllegalStateException("Detected JVM deadlock threads: " + names);
	}

	private static void writeMetricsFile(Path metricsFile, SoakResult result) throws IOException {
		List<String> lines = new ArrayList<>();
		lines.add("created.utc=" + Instant.now());
		lines.add("seed=" + result.seed());
		lines.add("start.pulse=" + result.startPulse());
		lines.add("target.pulse=" + result.targetPulse());
		lines.add("final.pulse=" + result.finalPulse());
		lines.add("pulses.completed=" + result.completedPulses());
		lines.add("duration.millis=" + result.durationMillis());
		lines.add("throughput.pulses.per.second=" + result.pulsesPerSecond());
		lines.add("heap.start.bytes=" + result.heapStartBytes());
		lines.add("heap.end.bytes=" + result.heapEndBytes());
		lines.add("heap.peak.bytes=" + result.heapPeakBytes());
		lines.add("heap.growth.bytes=" + result.heapGrowthBytes());
		lines.add("heap.growth.mib=" + formatMiB(result.heapGrowthBytes()));
		lines.add("heap.samples=" + result.memorySamples());
		lines.add("gc.collection.count=" + result.gcCollectionCount());
		lines.add("gc.pause.millis=" + result.gcPauseMillis());
		lines.add("replay.file=" + result.replayFile().toAbsolutePath());

		Files.write(metricsFile, lines, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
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

	private static double formatMiB(long bytes) {
		return ((double) bytes) / BYTES_PER_MIB;
	}

	private static double computePulsesPerSecond(long completedPulses, long durationMillis) {
		if ((completedPulses <= 0L) || (durationMillis <= 0L)) {
			return 0D;
		}
		return completedPulses / (durationMillis / 1_000D);
	}

	private static void emitStatus(Consumer<String> consumer, String message) {
		if ((consumer != null) && (message != null) && !message.isBlank()) {
			consumer.accept(message);
		}
	}

	/**
	 * Summary for CI logs and artifacts.
	 */
	public record SoakResult(Path replayFile, Path metricsFile, long seed,
			long startPulse, long targetPulse, long finalPulse, long durationMillis, long completedPulses,
			double pulsesPerSecond,
			long heapStartBytes, long heapEndBytes, long heapPeakBytes,
			long heapGrowthBytes, int memorySamples, long gcCollectionCount, long gcPauseMillis) {
	}

	private record MemorySummary(long startBytes, long endBytes, long peakBytes, long growthBytes, int samples) {
	}

	private record GcSnapshot(long totalCollections, long totalCollectionTimeMillis) {
		private static GcSnapshot capture() {
			long totalCollections = 0L;
			long totalCollectionTimeMillis = 0L;

			for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
				if (gcBean == null) {
					continue;
				}

				long collectionCount = gcBean.getCollectionCount();
				if (collectionCount > 0L) {
					totalCollections += collectionCount;
				}

				long collectionTime = gcBean.getCollectionTime();
				if (collectionTime > 0L) {
					totalCollectionTimeMillis += collectionTime;
				}
			}

			return new GcSnapshot(totalCollections, totalCollectionTimeMillis);
		}
	}

	private static final class MemorySampler {
		private final MemoryMXBean mxBean = ManagementFactory.getMemoryMXBean();
		private final List<Long> samples = new ArrayList<>();
		private long peak = Long.MIN_VALUE;

		private void addSample() {
			long used = mxBean.getHeapMemoryUsage().getUsed();
			samples.add(used);
			if (used > peak) {
				peak = used;
			}
		}

		private MemorySummary summarize() {
			if (samples.isEmpty()) {
				return new MemorySummary(0L, 0L, 0L, 0L, 0);
			}

			long start = samples.get(0);
			long end = samples.get(samples.size() - 1);
			long smoothGrowth = computeSmoothedGrowth(samples);
			return new MemorySummary(start, end, peak, smoothGrowth, samples.size());
		}

		private static long computeSmoothedGrowth(List<Long> samples) {
			if (samples.size() < 2) {
				return 0L;
			}

			int window = Math.max(1, samples.size() / 5);
			long startAvg = average(samples, 0, window);
			long endAvg = average(samples, samples.size() - window, samples.size());
			return Math.max(0L, endAvg - startAvg);
		}

		private static long average(List<Long> values, int start, int end) {
			long sum = 0L;
			int count = 0;
			for (int i = start; i < end; i++) {
				sum += values.get(i);
				count++;
			}
			return (count == 0 ? 0L : (sum / count));
		}
	}
}
