/*
 * Mars Simulation Project
 * MonitorTableBenchmarkRunner.java
 * @date 2026-02-28
 */

package com.mars_sim.ui.swing.tool.monitor;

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
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

import com.mars_sim.core.Simulation;
import com.mars_sim.core.structure.Settlement;

/**
 * Runs a deterministic benchmark cycle across monitor table models.
 */
public final class MonitorTableBenchmarkRunner {

	/**
	 * Benchmark input options.
	 */
	public record BenchmarkOptions(String commitRef, int warmupIterations, int measuredIterations, Path csvOutput) {
	}

	/**
	 * Benchmark output row.
	 */
	public record BenchmarkResult(Instant timestampUtc, String commitRef, int warmupIterations, int measuredIterations,
			int tablesBenchmarked, int totalRows, int totalColumns, double frameTimeP95Ms, double frameTimeAverageMs) {
	}

	private record FrameSample(double frameMs, int totalRows, int totalColumns) {
	}

	private static final Logger logger = Logger.getLogger(MonitorTableBenchmarkRunner.class.getName());
	private static final DateTimeFormatter CSV_TIME_FORMATTER = DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneOffset.UTC);
	private static final String CSV_HEADER = "timestamp_utc,commit,warmup_iterations,measured_iterations,tables,total_rows,total_columns,frame_time_p95_ms,frame_time_avg_ms";
	private static final String DEFAULT_CSV = "benchmark/monitor-table-benchmark.csv";

	private MonitorTableBenchmarkRunner() {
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
		Set<Settlement> settlements = Set.copyOf(simulation.getUnitManager().getSettlements());
		if (settlements.isEmpty()) {
			throw new IllegalStateException("Monitor benchmark requires at least one settlement.");
		}

		List<EntityMonitorModel<?>> models = createModels();
		try {
			int totalRows = 0;
			int totalColumns = 0;
			for (int i = 0; i < normalized.warmupIterations(); i++) {
				FrameSample sample = runFrame(models, settlements);
				totalRows = sample.totalRows();
				totalColumns = sample.totalColumns();
			}

			List<Double> frameTimes = new ArrayList<>(normalized.measuredIterations());
			for (int i = 0; i < normalized.measuredIterations(); i++) {
				FrameSample sample = runFrame(models, settlements);
				frameTimes.add(sample.frameMs());
				totalRows = sample.totalRows();
				totalColumns = sample.totalColumns();
			}

			double avgMs = average(frameTimes);
			double p95Ms = percentile(frameTimes, .95D);
			BenchmarkResult result = new BenchmarkResult(
					Instant.now(),
					normalized.commitRef(),
					normalized.warmupIterations(),
					normalized.measuredIterations(),
					models.size(),
					totalRows,
					totalColumns,
					p95Ms,
					avgMs);
			writeCsv(normalized.csvOutput(), result);

			logger.info("Monitor benchmark complete: p95=" + fmt(result.frameTimeP95Ms()) + "ms"
					+ ", avg=" + fmt(result.frameTimeAverageMs()) + "ms"
					+ ", tables=" + result.tablesBenchmarked()
					+ ", rows=" + result.totalRows()
					+ ", commit=" + result.commitRef()
					+ ", csv=" + normalized.csvOutput().toAbsolutePath());
			return result;
		}
		finally {
			for (EntityMonitorModel<?> model : models) {
				model.destroy();
			}
		}
	}

	private static BenchmarkOptions validate(BenchmarkOptions options) {
		String commitRef = normalizeText(options.commitRef(), normalizeText(System.getenv("GIT_COMMIT"), "unknown"));
		int warmup = requireNonNegative(options.warmupIterations(), "warmupIterations");
		int measured = requirePositive(options.measuredIterations(), "measuredIterations");
		Path csvPath = (options.csvOutput() != null) ? options.csvOutput() : Path.of(DEFAULT_CSV);
		return new BenchmarkOptions(commitRef, warmup, measured, csvPath);
	}

	private static List<EntityMonitorModel<?>> createModels() {
		List<EntityMonitorModel<?>> models = new ArrayList<>();
		models.add(new SettlementTableModel());
		models.add(new PersonTableModel());
		models.add(new BuildingTableModel());
		return models;
	}

	private static FrameSample runFrame(List<EntityMonitorModel<?>> models, Set<Settlement> settlements) {
		long startNanos = System.nanoTime();
		int totalRows = 0;
		int totalColumns = 0;

		for (EntityMonitorModel<?> model : models) {
			model.setSettlementFilter(settlements);

			int rows = model.getRowCount();
			int columns = model.getColumnCount();
			totalRows += rows;
			totalColumns += columns;

			for (int row = 0; row < rows; row++) {
				for (int col = 0; col < columns; col++) {
					model.getValueAt(row, col);
				}
			}
		}

		double frameMs = (System.nanoTime() - startNanos) / 1_000_000D;
		return new FrameSample(frameMs, totalRows, totalColumns);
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
				.append(result.warmupIterations()).append(',')
				.append(result.measuredIterations()).append(',')
				.append(result.tablesBenchmarked()).append(',')
				.append(result.totalRows()).append(',')
				.append(result.totalColumns()).append(',')
				.append(fmt(result.frameTimeP95Ms())).append(',')
				.append(fmt(result.frameTimeAverageMs()))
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
