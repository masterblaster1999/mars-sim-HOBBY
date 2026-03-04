/*
 * Mars Simulation Project
 * NameGenerator.java
 * @date 2025-12-06
 * @author Barry Evans
 */
package com.mars_sim.core.authority;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import com.mars_sim.core.tool.RandomUtil;

/**
 * Generates names from a list of potential names.
 * It allows names to be excluded from the potential list.
 */
public class NameGenerator {
    private static final String FALLBACK_PREFIX = "Unnamed";
    private final List<String> potentials;
    
    NameGenerator(List<String> potentials) {
        this.potentials = (potentials == null) ? Collections.emptyList() : sanitizePotentials(potentials);
	}

	private static List<String> sanitizePotentials(List<String> potentials) {
		return potentials.stream()
				.filter(Objects::nonNull)
				.map(String::trim)
				.filter(name -> !name.isEmpty())
				.distinct()
				.toList();
    }

    /**
     * Get the list of potential names.
     * @return
     */
    public List<String> getPotentials() {
        return potentials;
    }

    /**
     * Generate a random name from the list of potential names.
     * Some namaes are excluded.
     * @param excluded Names excluded.
     * @return
     */
    public String generateName(Collection<String> excluded) {
		Collection<String> excludedNames = (excluded == null) ? Collections.emptySet() : excluded;
		Set<String> excludedNormalized = normalizedExclusions(excludedNames);
		if (potentials.isEmpty()) {
			return generateFallbackName(excludedNormalized);
		}

		if (excludedNames.isEmpty()) {
			return RandomUtil.getRandomElement(potentials);
		}

		List<String> candidateNames = new ArrayList<>();
		for (String candidate : potentials) {
			if (!excludedNormalized.contains(candidate.toLowerCase(Locale.ROOT))) {
				candidateNames.add(candidate);
			}
		}
		String selected = RandomUtil.getRandomElement(candidateNames);
		if (selected != null) {
			return selected;
		}

		return generateFallbackName(excludedNormalized);
    }

	private String generateFallbackName(Set<String> excluded) {
		String base = RandomUtil.getRandomElement(new ArrayList<>(potentials));
		String fallback = base != null ? base : FALLBACK_PREFIX;
		if (excluded.isEmpty()) {
			return fallback;
		}
		for (int suffix = 1; suffix <= 20_000; suffix++) {
			if (suffix == 1) {
				// First pass keeps original base for readability.
				if (!excluded.contains(fallback.toLowerCase(Locale.ROOT))) {
					return fallback;
				}
			}
			else {
				String candidate = fallback + "-" + suffix;
				if (!excluded.contains(candidate.toLowerCase(Locale.ROOT))) {
					return candidate;
				}
			}
		}

		return FALLBACK_PREFIX + "-" + RandomUtil.getRandomInt(1_000_000);
	}

	private static Set<String> normalizedExclusions(Collection<String> excluded) {
		return excluded.stream()
				.filter(Objects::nonNull)
				.map(String::trim)
				.filter(name -> !name.isEmpty())
				.map(name -> name.toLowerCase(Locale.ROOT))
				.collect(java.util.stream.Collectors.toSet());
	}
}
