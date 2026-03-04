/*
 * Mars Simulation Project
 * UXDiagnostics.java
 * @date 2026-02-27
 * @author MarsSim
 */

package com.mars_sim.ui.swing;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Lightweight diagnostics logging for Swing startup and interaction responsiveness.
 */
public final class UXDiagnostics {

	private static final Logger logger = Logger.getLogger(UXDiagnostics.class.getName());
	private static final boolean ENABLED = Boolean.parseBoolean(
			System.getProperty("mars.sim.ui.diagnostics.enabled", "true"));
	private static final long SESSION_START_NANOS = System.nanoTime();
	private static final Set<String> onceKeys = ConcurrentHashMap.newKeySet();

	private UXDiagnostics() {
	}

	/**
	 * Is diagnostics logging enabled?
	 *
	 * @return true if enabled.
	 */
	public static boolean isEnabled() {
		return ENABLED;
	}

	/**
	 * Captures a monotonic start timestamp.
	 *
	 * @return start nanos.
	 */
	public static long startTimer() {
		return System.nanoTime();
	}

	/**
	 * Logs an event with elapsed milliseconds since session start.
	 *
	 * @param eventName event key.
	 */
	public static void mark(String eventName) {
		mark(eventName, null);
	}

	/**
	 * Logs an event with elapsed milliseconds since session start.
	 *
	 * @param eventName event key.
	 * @param detail    optional detail text.
	 */
	public static void mark(String eventName, String detail) {
		if (!ENABLED) {
			return;
		}

		double sinceStartMs = elapsedMs(SESSION_START_NANOS);
		if ((detail == null) || detail.isBlank()) {
			logger.info("[ui-diag] event=" + eventName + ", since_start_ms=" + fmt(sinceStartMs));
		}
		else {
			logger.info("[ui-diag] event=" + eventName + ", since_start_ms=" + fmt(sinceStartMs)
					+ ", " + detail);
		}
	}

	/**
	 * Logs an event only once per unique key.
	 *
	 * @param onceKey   uniqueness key.
	 * @param eventName event key.
	 * @param detail    optional detail text.
	 */
	public static void markOnce(String onceKey, String eventName, String detail) {
		if (!ENABLED) {
			return;
		}
		if (onceKeys.add(onceKey)) {
			mark(eventName, detail);
		}
	}

	/**
	 * Logs an event with duration from a captured timer start.
	 *
	 * @param eventName  event key.
	 * @param startNanos monotonic timer start.
	 * @param detail     optional detail text.
	 */
	public static void markDuration(String eventName, long startNanos, String detail) {
		if (!ENABLED) {
			return;
		}

		double durationMs = elapsedMs(startNanos);
		String duration = "duration_ms=" + fmt(durationMs);
		if ((detail == null) || detail.isBlank()) {
			mark(eventName, duration);
		}
		else {
			mark(eventName, duration + ", " + detail);
		}
	}

	private static double elapsedMs(long startNanos) {
		return (System.nanoTime() - startNanos) / 1_000_000D;
	}

	private static String fmt(double value) {
		return String.format(java.util.Locale.US, "%.2f", value);
	}
}
