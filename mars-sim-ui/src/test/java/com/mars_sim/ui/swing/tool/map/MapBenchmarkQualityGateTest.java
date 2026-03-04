package com.mars_sim.ui.swing.tool.map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class MapBenchmarkQualityGateTest {

	@Test
	void shouldPassWhenMetricsStayWithinThresholds() {
		var baseline = row("base", 60D, 18D, 0.95D);
		var current = row("head", 57D, 19.4D, 0.93D);
		var thresholds = new MapBenchmarkQualityGate.GateThresholds(0.10D, 0.10D, 0.03D);

		var evaluation = MapBenchmarkQualityGate.evaluate(baseline, current, thresholds);

		assertTrue(evaluation.passed(), "Expected quality gate to pass.");
		assertTrue(evaluation.violations().isEmpty(), "Expected no violations.");
	}

	@Test
	void shouldFailWhenAnyMetricExceedsThreshold() {
		var baseline = row("base", 60D, 18D, 0.95D);
		var current = row("head", 50D, 22D, 0.90D);
		var thresholds = new MapBenchmarkQualityGate.GateThresholds(0.10D, 0.10D, 0.03D);

		var evaluation = MapBenchmarkQualityGate.evaluate(baseline, current, thresholds);

		assertFalse(evaluation.passed(), "Expected quality gate to fail.");
		assertTrue(evaluation.violations().stream().anyMatch(v -> v.contains("FPS")),
				"Expected FPS regression violation.");
		assertTrue(evaluation.violations().stream().anyMatch(v -> v.contains("frame_time_p95_ms")),
				"Expected frame-time regression violation.");
		assertTrue(evaluation.violations().stream().anyMatch(v -> v.contains("cache_hit_rate")),
				"Expected cache-hit-rate regression violation.");
	}

	@Test
	void shouldFailWhenBenchmarkScenariosDoNotMatch() {
		var baseline = new MapBenchmarkQualityGate.BenchmarkRow("base", "vikingMDIM", 0, 1024, 768, 60D, 18D, 0.95D,
				Path.of("baseline.csv"));
		var current = new MapBenchmarkQualityGate.BenchmarkRow("head", "vikingMDIM", 1, 1024, 768, 60D, 18D, 0.95D,
				Path.of("current.csv"));
		var thresholds = new MapBenchmarkQualityGate.GateThresholds(0.10D, 0.10D, 0.03D);

		var evaluation = MapBenchmarkQualityGate.evaluate(baseline, current, thresholds);

		assertFalse(evaluation.passed(), "Expected quality gate to fail on scenario mismatch.");
		assertTrue(evaluation.violations().stream().anyMatch(v -> v.contains("scenario mismatch")),
				"Expected scenario mismatch violation.");
	}

	private static MapBenchmarkQualityGate.BenchmarkRow row(String commit, double fps, double p95Ms, double cacheRate) {
		return new MapBenchmarkQualityGate.BenchmarkRow(commit, "vikingMDIM", 0, 1024, 768, fps, p95Ms, cacheRate,
				Path.of(commit + ".csv"));
	}
}
