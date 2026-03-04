/*
 * Mars Simulation Project
 * PerformanceBudgetQualityGate.java
 * @date 2026-02-28
 */

package com.mars_sim.ui.swing.tool.performance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Enforces strict p95 budget thresholds for map, monitor, and settlement benchmarks.
 */
public final class PerformanceBudgetQualityGate {

	private static final String MAP_CSV = "--map-csv";
	private static final String MONITOR_CSV = "--monitor-csv";
	private static final String SETTLEMENT_CSV = "--settlement-csv";
	private static final String MAX_MAP_FRAME_TIME_P95_MS = "--max-map-frame-time-p95-ms";
	private static final String MAX_MONITOR_FRAME_TIME_P95_MS = "--max-monitor-frame-time-p95-ms";
	private static final String MAX_SETTLEMENT_PULSE_TIME_P95_MS = "--max-settlement-pulse-time-p95-ms";
	private static final String HELP = "--help";

	private static final String MAP_P95_COLUMN = "frame_time_p95_ms";
	private static final String MONITOR_P95_COLUMN = "frame_time_p95_ms";
	private static final String SETTLEMENT_P95_COLUMN = "pulse_time_p95_ms";

	private PerformanceBudgetQualityGate() {
	}

	/**
	 * Parsed measurement for one benchmark scenario.
	 */
	public record ScenarioMeasurement(String name, double p95Ms, double maxP95Ms, Path sourceCsv) {
	}

	/**
	 * Gate evaluation output.
	 */
	public record GateEvaluation(boolean passed, List<ScenarioMeasurement> measurements, List<String> violations) {
	}

	public static void main(String[] args) {
		int code;
		try {
			code = run(args);
		}
		catch (Exception e) {
			System.err.println("Performance budget gate error: " + e.getMessage());
			e.printStackTrace(System.err);
			code = 2;
		}

		if (code != 0) {
			System.exit(code);
		}
	}

	static int run(String[] args) throws IOException {
		Map<String, String> options = parseArgs(args);
		if (options.containsKey(HELP)) {
			printUsage();
			return 0;
		}

		Path mapCsv = requiredPath(options, MAP_CSV);
		Path monitorCsv = requiredPath(options, MONITOR_CSV);
		Path settlementCsv = requiredPath(options, SETTLEMENT_CSV);

		double maxMapP95 = doubleOption(options, MAX_MAP_FRAME_TIME_P95_MS,
				"mars.sim.benchmark.max.map.frame.p95.ms", 28D);
		double maxMonitorP95 = doubleOption(options, MAX_MONITOR_FRAME_TIME_P95_MS,
				"mars.sim.benchmark.max.monitor.frame.p95.ms", 35D);
		double maxSettlementP95 = doubleOption(options, MAX_SETTLEMENT_PULSE_TIME_P95_MS,
				"mars.sim.benchmark.max.settlement.pulse.p95.ms", 55D);

		List<ScenarioMeasurement> measurements = List.of(
				readMeasurement("map_render", mapCsv, MAP_P95_COLUMN, maxMapP95),
				readMeasurement("monitor_tables", monitorCsv, MONITOR_P95_COLUMN, maxMonitorP95),
				readMeasurement("settlement_updates", settlementCsv, SETTLEMENT_P95_COLUMN, maxSettlementP95));

		GateEvaluation evaluation = evaluate(measurements);
		printSummary(evaluation);
		return evaluation.passed() ? 0 : 2;
	}

	static GateEvaluation evaluate(List<ScenarioMeasurement> measurements) {
		if ((measurements == null) || measurements.isEmpty()) {
			throw new IllegalArgumentException("measurements must not be empty");
		}

		List<String> violations = new ArrayList<>();
		for (ScenarioMeasurement measurement : measurements) {
			if (measurement == null) {
				continue;
			}
			if (measurement.p95Ms() > measurement.maxP95Ms()) {
				violations.add(measurement.name() + " p95=" + fmt(measurement.p95Ms()) + "ms exceeds budget="
						+ fmt(measurement.maxP95Ms()) + "ms.");
			}
		}

		return new GateEvaluation(violations.isEmpty(), List.copyOf(measurements), List.copyOf(violations));
	}

	private static ScenarioMeasurement readMeasurement(String name, Path csvPath, String p95Column, double maxP95Ms)
			throws IOException {
		CsvRow row = readLastRow(csvPath);
		double p95 = row.requiredDouble(p95Column);
		return new ScenarioMeasurement(name, p95, maxP95Ms, csvPath.toAbsolutePath());
	}

	private static CsvRow readLastRow(Path csvPath) throws IOException {
		if (csvPath == null) {
			throw new IllegalArgumentException("csvPath is null");
		}
		if (!Files.exists(csvPath)) {
			throw new IllegalArgumentException("CSV file does not exist: " + csvPath.toAbsolutePath());
		}

		List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
		String headerLine = null;
		String dataLine = null;
		for (String raw : lines) {
			if (raw == null) {
				continue;
			}

			String line = raw.trim();
			if (line.isEmpty()) {
				continue;
			}
			if (headerLine == null) {
				headerLine = line;
			}
			else {
				dataLine = line;
			}
		}

		if (headerLine == null) {
			throw new IllegalArgumentException("CSV file is empty: " + csvPath.toAbsolutePath());
		}
		if (dataLine == null) {
			throw new IllegalArgumentException("CSV file contains no benchmark rows: " + csvPath.toAbsolutePath());
		}

		List<String> headers = parseCsvLine(headerLine);
		List<String> values = parseCsvLine(dataLine);
		Map<String, Integer> columnIndex = new HashMap<>();
		for (int i = 0; i < headers.size(); i++) {
			columnIndex.put(headers.get(i).trim(), i);
		}
		return new CsvRow(values, columnIndex);
	}

	private static Map<String, String> parseArgs(String[] args) {
		Map<String, String> options = new HashMap<>();
		if ((args == null) || (args.length == 0)) {
			return options;
		}

		for (int i = 0; i < args.length; i++) {
			String option = args[i];
			if (!option.startsWith("--")) {
				throw new IllegalArgumentException("Unexpected argument: " + option);
			}
			if (HELP.equals(option)) {
				options.put(HELP, "true");
				continue;
			}

			if ((i + 1) >= args.length) {
				throw new IllegalArgumentException("Missing value for option " + option);
			}
			String value = args[++i];
			options.put(option, value);
		}
		return options;
	}

	private static Path requiredPath(Map<String, String> options, String key) {
		String raw = options.get(key);
		if ((raw == null) || raw.isBlank()) {
			throw new IllegalArgumentException("Missing required option " + key);
		}
		return Path.of(raw.trim());
	}

	private static double doubleOption(Map<String, String> options, String key, String propertyName, double fallback) {
		String raw = options.get(key);
		if ((raw == null) || raw.isBlank()) {
			raw = System.getProperty(propertyName);
		}
		if ((raw == null) || raw.isBlank()) {
			return fallback;
		}
		try {
			double parsed = Double.parseDouble(raw.trim());
			if ((parsed <= 0D) || !Double.isFinite(parsed)) {
				throw new IllegalArgumentException(key + " must be finite and > 0 (was " + parsed + ")");
			}
			return parsed;
		}
		catch (NumberFormatException e) {
			throw new IllegalArgumentException("Invalid numeric value for " + key + ": " + raw, e);
		}
	}

	private static List<String> parseCsvLine(String line) {
		List<String> values = new ArrayList<>();
		if (line == null) {
			return values;
		}

		StringBuilder token = new StringBuilder();
		boolean inQuotes = false;
		for (int i = 0; i < line.length(); i++) {
			char c = line.charAt(i);
			if (inQuotes) {
				if (c == '"') {
					if ((i + 1) < line.length() && line.charAt(i + 1) == '"') {
						token.append('"');
						i++;
					}
					else {
						inQuotes = false;
					}
				}
				else {
					token.append(c);
				}
			}
			else {
				if (c == ',') {
					values.add(token.toString());
					token.setLength(0);
				}
				else if (c == '"') {
					inQuotes = true;
				}
				else {
					token.append(c);
				}
			}
		}
		values.add(token.toString());
		return values;
	}

	private static void printSummary(GateEvaluation evaluation) {
		System.out.println("Unified performance budget gate:");
		for (ScenarioMeasurement measurement : evaluation.measurements()) {
			System.out.println("  " + measurement.name() + ": p95=" + fmt(measurement.p95Ms())
					+ "ms, budget<=" + fmt(measurement.maxP95Ms()) + "ms"
					+ " (" + measurement.sourceCsv() + ")");
		}

		if (evaluation.passed()) {
			System.out.println("  result: PASS");
		}
		else {
			System.err.println("  result: FAIL");
			for (String violation : evaluation.violations()) {
				System.err.println("    - " + violation);
			}
		}
	}

	private static void printUsage() {
		System.out.println("Usage: PerformanceBudgetQualityGate "
				+ "--map-csv <path> --monitor-csv <path> --settlement-csv <path> "
				+ "[--max-map-frame-time-p95-ms <double>] "
				+ "[--max-monitor-frame-time-p95-ms <double>] "
				+ "[--max-settlement-pulse-time-p95-ms <double>]");
	}

	private static String fmt(double value) {
		return String.format(Locale.US, "%.4f", value);
	}

	private record CsvRow(List<String> values, Map<String, Integer> columnIndex) {

		private double requiredDouble(String column) {
			Integer idx = columnIndex.get(column);
			if (idx == null) {
				throw new IllegalArgumentException("CSV header missing required column '" + column + "'.");
			}
			if (idx >= values.size()) {
				throw new IllegalArgumentException("CSV row missing required value for column '" + column + "'.");
			}
			String raw = values.get(idx).trim();
			try {
				return Double.parseDouble(raw);
			}
			catch (NumberFormatException e) {
				throw new IllegalArgumentException("Invalid numeric value in column '" + column + "': " + raw, e);
			}
		}
	}
}
