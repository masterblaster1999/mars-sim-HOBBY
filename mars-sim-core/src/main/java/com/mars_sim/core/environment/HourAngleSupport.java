/**
 * Utility helpers for hour-angle calculations in orbit lighting logic.
 */
package com.mars_sim.core.environment;

/**
 * Small, focused helper for polar-edge and numeric tolerance handling.
 */
final class HourAngleSupport {

	private static final double HOUR_ANGLE_EPSILON = 1E-9;

	static final double POLAR_NIGHT_HOUR_ANGLE = -10D;
	static final double POLAR_DAY_HOUR_ANGLE = 10D;

	private HourAngleSupport() {
		// prevent construction
	}

	static boolean isApprox(double lhs, double rhs) {
		return Math.abs(lhs - rhs) <= HOUR_ANGLE_EPSILON;
	}

	static boolean isPolarNight(double angle) {
		return angle < -1D - HOUR_ANGLE_EPSILON;
	}

	static boolean isPolarDay(double angle) {
		return angle > 1D + HOUR_ANGLE_EPSILON;
	}

	static boolean isHorizon(double angle) {
		return Math.abs(Math.abs(angle) - 1D) <= HOUR_ANGLE_EPSILON;
	}

	static boolean isInstantHorizon(double omega) {
		return isApprox(omega, 0D) || isApprox(Math.abs(omega), Math.PI);
	}

	static double clampForAcos(double angle) {
		if (angle > 1D)
			return 1D;
		if (angle < -1D)
			return -1D;
		return angle;
	}
}
