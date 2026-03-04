package com.mars_sim.ui.swing.tool.performance;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

class PerformanceBudgetQualityGateTest {

	@Test
	void shouldPassWhenAllScenariosStayWithinBudget() {
		var evaluation = PerformanceBudgetQualityGate.evaluate(List.of(
				measurement("map_render", 18D, 24D),
				measurement("monitor_tables", 20D, 30D),
				measurement("settlement_updates", 30D, 40D)));

		assertTrue(evaluation.passed(), "Expected unified gate to pass.");
		assertTrue(evaluation.violations().isEmpty(), "Expected no violations.");
	}

	@Test
	void shouldFailWhenAnyScenarioExceedsBudget() {
		var evaluation = PerformanceBudgetQualityGate.evaluate(List.of(
				measurement("map_render", 26D, 24D),
				measurement("monitor_tables", 20D, 30D),
				measurement("settlement_updates", 30D, 40D)));

		assertFalse(evaluation.passed(), "Expected unified gate to fail.");
		assertTrue(evaluation.violations().stream().anyMatch(v -> v.contains("map_render")),
				"Expected map_render budget violation.");
	}

	private static PerformanceBudgetQualityGate.ScenarioMeasurement measurement(String name, double p95Ms, double maxMs) {
		return new PerformanceBudgetQualityGate.ScenarioMeasurement(name, p95Ms, maxMs, Path.of(name + ".csv"));
	}
}
