/*
 * Mars Simulation Project
 * SettlementUpdateBenchmarkRunner.java
 * @date 2026-02-28
 */

package com.mars_sim.core.structure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

import com.mars_sim.core.Simulation;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.MarsTime;
import com.mars_sim.core.time.MasterClock;

/**
 * Runs a deterministic benchmark for settlement pulse update cost.
 */
public final class SettlementUpdateBenchmarkRunner {

	/**
	 * Benchmark input options.
	 */
	public record BenchmarkOptions(String commitRef, int warmupPulses, int measuredPulses, double elapsedMillisols,
			Path csvOutput) {
	}

	/**
	 * Benchmark output row.
	 */
	public record BenchmarkResult(Instant timestampUtc, String commitRef, String settlementName, int warmupPulses,
			int measuredPulses, double pulseTimeP95Ms, double pulseTimeAverageMs) {
	}

	private record PulseState(MarsTime time, int lastSol, int lastIntMillisol, double lastMillisol, long nextPulseId) {
	}

	private static final Logger logger = Logger.getLogger(SettlementUpdateBenchmarkRunner.class.getName());
	private static final DateTimeFormatter CSV_TIME_FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC);
	private static final String CSV_HEADER = "timestamp_utc,commit,settlement,warmup_pulses,measured_pulses,pulse_time_p95_ms,pulse_time_avg_ms";
	private static final String DEFAULT_CSV = "benchmark/settlement-update-benchmark.csv";

	private SettlementUpdateBenchmarkRunner() {
	}

	/**
	 * Runs the benchmark and appends one CSV row.
	 *
	 * @param simulation Active simulation instance.
	 * @param options benchmark configuration.
	 * @return benchmark result row.
	 * @throws IOException on CSV write failures.
	 */
	public static BenchmarkResult run(Simulation simulation, BenchmarkOptions options) throws IOException {
		if (simulation == null) {
			throw new IllegalArgumentException("simulation is null");
		}
		if (options == null) {
			throw new IllegalArgumentException("options is null");
		}

		BenchmarkOptions normalized = validate(options);
		MasterClock masterClock = simulation.getMasterClock();
		Settlement settlement = simulation.getUnitManager().getSettlements().stream()
				.sorted(Comparator.comparing(Settlement::getName))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException("Settlement benchmark requires at least one settlement."));

		PulseState state = new PulseState(
				masterClock.getMarsTime(),
				masterClock.getMarsTime().getMissionSol(),
				masterClock.getMarsTime().getMillisolInt(),
				masterClock.getMarsTime().getMillisol(),
				Math.max(1L, masterClock.getNextPulse()));

		for (int i = 0; i < normalized.warmupPulses(); i++) {
			state = runPulse(settlement, masterClock, state, normalized.elapsedMillisols(), null);
		}

		List<Double> measured = new ArrayList<>(normalized.measuredPulses());
		for (int i = 0; i < normalized.measuredPulses(); i++) {
			state = runPulse(settlement, masterClock, state, normalized.elapsedMillisols(), measured);
		}

		double avgMs = average(measured);
		double p95Ms = percentile(measured, .95D);
		BenchmarkResult result = new BenchmarkResult(
				Instant.now(),
				normalized.commitRef(),
				settlement.getName(),
				normalized.warmupPulses(),
				normalized.measuredPulses(),
				p95Ms,
				avgMs);
		writeCsv(normalized.csvOutput(), result);

		logger.info("Settlement benchmark complete: settlement=" + result.settlementName()
				+ ", p95=" + fmt(result.pulseTimeP95Ms()) + "ms"
				+ ", avg=" + fmt(result.pulseTimeAverageMs()) + "ms"
				+ ", commit=" + result.commitRef()
				+ ", csv=" + normalized.csvOutput().toAbsolutePath());
		return result;
	}

	private static BenchmarkOptions validate(BenchmarkOptions options) {
		String commitRef = normalizeText(options.commitRef(), normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
		int warmup = requireNonNegative(options.warmupPulses(), "warmupPulses");
		int measured = requirePositive(options.measuredPulses(), "measuredPulses");
		double elapsed = requirePositive(options.elapsedMillisols(), "elapsedMillisols");
		Path csvPath = (options.csvOutput() != null) ? options.csvOutput() : Path.of(DEFAULT_CSV);
		return new BenchmarkOptions(commitRef, warmup, measured, elapsed, csvPath);
	}

	private static PulseState runPulse(Settlement settlement, MasterClock masterClock, PulseState state,
			double elapsedMillisols, List<Double> measurements) {
		MarsTime nextTime = state.time().addTime(elapsedMillisols);
		int currentSol = nextTime.getMissionSol();
		int currentIntMillisol = nextTime.getMillisolInt();
		double currentMillisol = nextTime.getMillisol();

		boolean isNewSol = (currentSol != state.lastSol());
		boolean isNewHalfSol = isNewSol || ((state.lastMillisol() < 500D) && (currentMillisol >= 500D));
		boolean isNewIntMillisol = (currentIntMillisol != state.lastIntMillisol());
		boolean isNewHalfMillisol;
		if (isNewIntMillisol) {
			isNewHalfMillisol = true;
		}
		else {
			double decimalPartLast = state.lastMillisol() - Math.floor(state.lastMillisol());
			double decimalPartCurrent = currentMillisol - Math.floor(currentMillisol);
			isNewHalfMillisol = (decimalPartLast < .5D) && (decimalPartCurrent >= .5D);
		}

		ClockPulse pulse = new ClockPulse(state.nextPulseId(), elapsedMillisols, nextTime, masterClock,
				isNewSol, isNewHalfSol, isNewIntMillisol, isNewHalfMillisol);
		long startNanos = System.nanoTime();
		boolean accepted = settlement.timePassing(pulse);
		double elapsedMs = (System.nanoTime() - startNanos) / 1_000_000D;
		if (!accepted) {
			throw new IllegalStateException("Settlement rejected pulse #" + state.nextPulseId() + ".");
		}
		if (measurements != null) {
			measurements.add(elapsedMs);
		}

		return new PulseState(nextTime, currentSol, currentIntMillisol, currentMillisol, state.nextPulseId() + 1L);
	}

	private static double average(List<Double> values) {
		if ((values == null) || values.isEmpty()) {
			return 0D;
		}
		double sum = 0D;
		for (double v : values) {
			sum += v;
		}
		return sum / values.size();
	}

	private static double percentile(List<Double> values, double percentile) {
		if ((values == null) || values.isEmpty()) {
			return 0D;
		}

		List<Double> sorted = new ArrayList<>(values);
		Collections.sort(sorted);
		int index = (int) Math.ceil(percentile * sorted.size()) - 1;
		index = Math.max(0, Math.min(index, sorted.size() - 1));
		return sorted.get(index);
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
				.append(csv(result.settlementName())).append(',')
				.append(result.warmupPulses()).append(',')
				.append(result.measuredPulses()).append(',')
				.append(fmt(result.pulseTimeP95Ms())).append(',')
				.append(fmt(result.pulseTimeAverageMs()))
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

	private static double requirePositive(double value, String label) {
		if (!Double.isFinite(value) || (value <= 0D)) {
			throw new IllegalArgumentException(label + " must be a finite value > 0 (was " + value + ")");
		}
		return value;
	}

	private static String normalizeText(String value, String fallback) {
		if ((value == null) || value.isBlank()) {
			return fallback;
		}
		return value.trim();
	}

	private static String fmt(double value) {
		return String.format(Locale.US, "%.4f", value);
	}
}
