/*
 * Mars Simulation Project
 * MapBenchmarkQualityGate.java
 * @date 2026-02-27
 * @author MarsSim
 */

package com.mars_sim.ui.swing.tool.map;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Compares map benchmark CSV outputs and enforces regression thresholds.
 */
public final class MapBenchmarkQualityGate {

	private static final String BASELINE_CSV = "--baseline-csv";
	private static final String CURRENT_CSV = "--current-csv";
	private static final String MAX_FPS_DROP_RATIO = "--max-fps-drop-ratio";
	private static final String MAX_FRAME_TIME_P95_INCREASE_RATIO = "--max-frame-time-p95-increase-ratio";
	private static final String MAX_CACHE_HIT_RATE_DROP_ABSOLUTE = "--max-cache-hit-rate-drop-absolute";
	private static final String HELP = "--help";

	private static final String COL_COMMIT = "commit";
	private static final String COL_MAP_TYPE = "map_type";
	private static final String COL_RESOLUTION = "resolution";
	private static final String COL_WIDTH = "width";
	private static final String COL_HEIGHT = "height";
	private static final String COL_FPS = "fps";
	private static final String COL_FRAME_TIME_P95_MS = "frame_time_p95_ms";
	private static final String COL_CACHE_HIT_RATE = "cache_hit_rate";

	private MapBenchmarkQualityGate() {
	}

	/**
	 * Parsed benchmark row used for comparisons.
	 */
	public record BenchmarkRow(String commitRef, String mapType, int resolution, int width, int height, double fps,
			double frameTimeP95Ms, double cacheHitRate, Path sourceCsv) {
	}

	/**
	 * Regression thresholds.
	 */
	public record GateThresholds(double maxFpsDropRatio, double maxFrameTimeP95IncreaseRatio,
			double maxCacheHitRateDropAbsolute) {

		public GateThresholds {
			requireNonNegative(maxFpsDropRatio, "maxFpsDropRatio");
			requireNonNegative(maxFrameTimeP95IncreaseRatio, "maxFrameTimeP95IncreaseRatio");
			requireNonNegative(maxCacheHitRateDropAbsolute, "maxCacheHitRateDropAbsolute");
		}
	}

	/**
	 * Gate evaluation result.
	 */
	public record GateEvaluation(boolean passed, double fpsDropRatio, double frameTimeP95IncreaseRatio,
			double cacheHitRateDropAbsolute, List<String> violations) {
	}

	public static void main(String[] args) {
		int code;
		try {
			code = run(args);
		}
		catch (Exception e) {
			System.err.println("Benchmark quality gate error: " + e.getMessage());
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

		Path baselineCsv = requiredPath(options, BASELINE_CSV);
		Path currentCsv = requiredPath(options, CURRENT_CSV);
		GateThresholds thresholds = new GateThresholds(
				doubleOption(options, MAX_FPS_DROP_RATIO, "mars.sim.benchmark.max.fps.drop.ratio", 0.08D),
				doubleOption(options, MAX_FRAME_TIME_P95_INCREASE_RATIO,
						"mars.sim.benchmark.max.frame.time.p95.increase.ratio", 0.12D),
				doubleOption(options, MAX_CACHE_HIT_RATE_DROP_ABSOLUTE,
						"mars.sim.benchmark.max.cache.hit.rate.drop.absolute", 0.03D));

		BenchmarkRow baseline = readLastRow(baselineCsv);
		BenchmarkRow current = readLastRow(currentCsv);
		GateEvaluation evaluation = evaluate(baseline, current, thresholds);

		printSummary(baseline, current, thresholds, evaluation);
		return evaluation.passed() ? 0 : 2;
	}

	static GateEvaluation evaluate(BenchmarkRow baseline, BenchmarkRow current, GateThresholds thresholds) {
		Objects.requireNonNull(baseline, "baseline");
		Objects.requireNonNull(current, "current");
		Objects.requireNonNull(thresholds, "thresholds");

		List<String> violations = new ArrayList<>();

		if (!Objects.equals(baseline.mapType(), current.mapType())
				|| (baseline.resolution() != current.resolution())
				|| (baseline.width() != current.width())
				|| (baseline.height() != current.height())) {
			violations.add("Benchmark scenario mismatch between baseline and current CSV rows.");
		}

		double fpsDropRatio = 0D;
		if (baseline.fps() <= 0D) {
			violations.add("Baseline fps must be > 0 (was " + fmt(baseline.fps()) + ").");
		}
		else {
			fpsDropRatio = (baseline.fps() - current.fps()) / baseline.fps();
			if (fpsDropRatio > thresholds.maxFpsDropRatio()) {
				violations.add("FPS regressed by " + pct(fpsDropRatio)
						+ " (baseline " + fmt(baseline.fps())
						+ ", current " + fmt(current.fps())
						+ ", allowed drop " + pct(thresholds.maxFpsDropRatio()) + ").");
			}
		}

		double frameTimeP95IncreaseRatio = 0D;
		if (baseline.frameTimeP95Ms() <= 0D) {
			violations.add("Baseline frame_time_p95_ms must be > 0 (was " + fmt(baseline.frameTimeP95Ms()) + ").");
		}
		else {
			frameTimeP95IncreaseRatio = (current.frameTimeP95Ms() - baseline.frameTimeP95Ms())
					/ baseline.frameTimeP95Ms();
			if (frameTimeP95IncreaseRatio > thresholds.maxFrameTimeP95IncreaseRatio()) {
				violations.add("frame_time_p95_ms regressed by " + pct(frameTimeP95IncreaseRatio)
						+ " (baseline " + fmt(baseline.frameTimeP95Ms()) + "ms"
						+ ", current " + fmt(current.frameTimeP95Ms()) + "ms"
						+ ", allowed increase " + pct(thresholds.maxFrameTimeP95IncreaseRatio()) + ").");
			}
		}

		double cacheHitRateDropAbsolute = baseline.cacheHitRate() - current.cacheHitRate();
		if (cacheHitRateDropAbsolute > thresholds.maxCacheHitRateDropAbsolute()) {
			violations.add("cache_hit_rate regressed by " + pct(cacheHitRateDropAbsolute)
					+ " (baseline " + pct(baseline.cacheHitRate())
					+ ", current " + pct(current.cacheHitRate())
					+ ", allowed drop " + pct(thresholds.maxCacheHitRateDropAbsolute()) + ").");
		}

		return new GateEvaluation(violations.isEmpty(), fpsDropRatio, frameTimeP95IncreaseRatio,
				cacheHitRateDropAbsolute, List.copyOf(violations));
	}

	static BenchmarkRow readLastRow(Path csvPath) throws IOException {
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

		String commit = readString(values, columnIndex, COL_COMMIT);
		String mapType = readString(values, columnIndex, COL_MAP_TYPE);
		int resolution = readInt(values, columnIndex, COL_RESOLUTION);
		int width = readInt(values, columnIndex, COL_WIDTH);
		int height = readInt(values, columnIndex, COL_HEIGHT);
		double fps = readDouble(values, columnIndex, COL_FPS);
		double frameTimeP95Ms = readDouble(values, columnIndex, COL_FRAME_TIME_P95_MS);
		double cacheHitRate = readDouble(values, columnIndex, COL_CACHE_HIT_RATE);

		return new BenchmarkRow(commit, mapType, resolution, width, height, fps, frameTimeP95Ms, cacheHitRate,
				csvPath.toAbsolutePath());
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

	private static double doubleOption(Map<String, String> options, String key, String propertyName,
			double fallback) {
		String raw = options.get(key);
		if ((raw == null) || raw.isBlank()) {
			raw = System.getProperty(propertyName);
		}
		if ((raw == null) || raw.isBlank()) {
			return fallback;
		}
		try {
			double parsed = Double.parseDouble(raw.trim());
			requireNonNegative(parsed, key);
			return parsed;
		}
		catch (NumberFormatException e) {
			throw new IllegalArgumentException("Invalid numeric value for " + key + ": " + raw, e);
		}
	}

	private static String readString(List<String> values, Map<String, Integer> columnIndex, String columnName) {
		int index = requiredColumnIndex(columnIndex, columnName);
		if (index >= values.size()) {
			throw new IllegalArgumentException("CSV row missing value for column '" + columnName + "'.");
		}
		return values.get(index).trim();
	}

	private static int readInt(List<String> values, Map<String, Integer> columnIndex, String columnName) {
		String raw = readString(values, columnIndex, columnName);
		try {
			return Integer.parseInt(raw);
		}
		catch (NumberFormatException e) {
			throw new IllegalArgumentException("Invalid integer in column '" + columnName + "': " + raw, e);
		}
	}

	private static double readDouble(List<String> values, Map<String, Integer> columnIndex, String columnName) {
		String raw = readString(values, columnIndex, columnName);
		try {
			return Double.parseDouble(raw);
		}
		catch (NumberFormatException e) {
			throw new IllegalArgumentException("Invalid numeric value in column '" + columnName + "': " + raw, e);
		}
	}

	private static int requiredColumnIndex(Map<String, Integer> columnIndex, String columnName) {
		Integer idx = columnIndex.get(columnName);
		if (idx == null) {
			throw new IllegalArgumentException("CSV header missing required column '" + columnName + "'.");
		}
		return idx;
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

	private static void printSummary(BenchmarkRow baseline, BenchmarkRow current, GateThresholds thresholds,
			GateEvaluation evaluation) {
		String baselineLabel = baseline.commitRef().isBlank() ? "<unknown>" : baseline.commitRef();
		String currentLabel = current.commitRef().isBlank() ? "<unknown>" : current.commitRef();

		System.out.println("Map benchmark quality gate:");
		System.out.println("  baseline commit: " + baselineLabel + " (" + baseline.sourceCsv() + ")");
		System.out.println("  current commit : " + currentLabel + " (" + current.sourceCsv() + ")");
		System.out.println("  scenario       : map=" + baseline.mapType()
				+ ", resolution=" + baseline.resolution()
				+ ", size=" + baseline.width() + "x" + baseline.height());
		System.out.println("  metrics        : fps " + fmt(baseline.fps()) + " -> " + fmt(current.fps())
				+ ", p95 " + fmt(baseline.frameTimeP95Ms()) + "ms -> " + fmt(current.frameTimeP95Ms()) + "ms"
				+ ", cache_hit_rate " + pct(baseline.cacheHitRate()) + " -> " + pct(current.cacheHitRate()));
		System.out.println("  thresholds     : fps drop <= " + pct(thresholds.maxFpsDropRatio())
				+ ", p95 increase <= " + pct(thresholds.maxFrameTimeP95IncreaseRatio())
				+ ", cache_hit_rate drop <= " + pct(thresholds.maxCacheHitRateDropAbsolute()));

		if (evaluation.passed()) {
			System.out.println("  result         : PASS");
		}
		else {
			System.err.println("  result         : FAIL");
			for (String violation : evaluation.violations()) {
				System.err.println("    - " + violation);
			}
		}
	}

	private static void printUsage() {
		System.out.println("Usage: MapBenchmarkQualityGate "
				+ "--baseline-csv <path> --current-csv <path> "
				+ "[--max-fps-drop-ratio <double>] "
				+ "[--max-frame-time-p95-increase-ratio <double>] "
				+ "[--max-cache-hit-rate-drop-absolute <double>]");
	}

	private static void requireNonNegative(double value, String label) {
		if (value < 0D) {
			throw new IllegalArgumentException(label + " must be >= 0 (was " + value + ")");
		}
	}

	private static String fmt(double value) {
		return String.format(Locale.US, "%.4f", value);
	}

	private static String pct(double ratio) {
		return String.format(Locale.US, "%.2f%%", ratio * 100D);
	}
}
