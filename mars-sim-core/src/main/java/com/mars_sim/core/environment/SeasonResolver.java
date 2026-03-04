/**
 * Season resolution utilities used by OrbitInfo.
 */
package com.mars_sim.core.environment;

/**
 * Resolves Mars season labels from areocentric longitude and hemisphere.
 */
final class SeasonResolver {

	private static final String EARLY = "Early ";
	private static final String MID = "Mid ";
	private static final String LATE = "Late ";
	private static final String SPRING = "Spring";
	private static final String SUMMER = "Summer";
	private static final String AUTUMN = "Autumn";
	private static final String WINTER = "Winter";
	private static final String UNKNOWN = "Unknown";

	private static final int NORTHERN_HEMISPHERE = 1;

	private SeasonResolver() {
		// utility
	}

	static String getSeason(double sunAreoLongitude, int hemisphere) {
		int phaseId = (int) sunAreoLongitude / 30;

		StringBuilder season = new StringBuilder();
		season.append(getSeasonPhase(phaseId % 3));

		if (sunAreoLongitude < 90 || sunAreoLongitude == 360) {
			season.append(hemisphere == NORTHERN_HEMISPHERE ? SPRING : AUTUMN);
		}
		else if (sunAreoLongitude < 180) {
			season.append(hemisphere == NORTHERN_HEMISPHERE ? SUMMER : WINTER);
		}
		else if (sunAreoLongitude < 270) {
			season.append(hemisphere == NORTHERN_HEMISPHERE ? AUTUMN : SPRING);
		}
		else {
			season.append(hemisphere == NORTHERN_HEMISPHERE ? WINTER : SUMMER);
		}

		return season.toString();
	}

	private static String getSeasonPhase(int phaseId) {
		return switch (phaseId) {
			case 0 -> EARLY;
			case 1 -> MID;
			case 2 -> LATE;
			default -> UNKNOWN;
		};
	}
}
