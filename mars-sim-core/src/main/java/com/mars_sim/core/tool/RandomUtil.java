/*
 * Mars Simulation Project
 * RandomUtil.java
 * @date 2025-08-09
 * @author Scott Davis
 */
package com.mars_sim.core.tool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.apache.commons.rng.UniformRandomProvider;
import org.apache.commons.rng.simple.RandomSource;
import org.apache.commons.rng.simple.ThreadLocalRandomSource;

import com.mars_sim.core.replay.SimulationReplayManager;

/**
 * The RandomUtil class is a library of various random-related methods.
 */
public final class RandomUtil {

	// MersenneTwisterFast provides a fast, much "more" random than the linear congruential of the java.util.Random
	// Note 1: it is compatible with standard java.util.Randrom's method and require
	// no mapping
	// See intro at
	// https://cran.r-project.org/web/packages/randtoolbox/vignettes/fullpres.pdf

	// Add XORSHIFT maven artifact
	// May try XorShift1024StarRandom

	// Add two implementation of SIMD-oriented Fast Mersenne Twister PNRG in java.
	// Note 1: they are not compatible with standard java.util.Random's methods,
	// require seeding and re-mapping of methods
	// Note 2: other PRNG in the MT family can be found at
	// https://github.com/zwxadz/SFMT-for-Java

	// See Mersenne Twister in JAVA 
	// at http://www.math.sci.hiroshima-u.ac.jp/m-mat/MT/VERSIONS/JAVA/java.html
	
	// Initiaise the Ramdom with a seed based on current time
//	private static ThreadLocal<Random> random = ThreadLocal.withInitial(() -> new Random(System.currentTimeMillis()));

	private static final SimulationReplayManager replay = SimulationReplayManager.instance();

	// Replay modes share a deterministic generator. In off mode, RNG is thread-local.
	private static volatile UniformRandomProvider rng = createReplayRng();

	// Create the Ziggurat normalized Gaussian sampler
//	private static ZigguratNormalizedGaussianSampler sampler = ZigguratNormalizedGaussianSampler.of(rng);
	
	private RandomUtil() {}

	private static UniformRandomProvider createReplayRng() {
		if (replay.isActive()) {
			return RandomSource.SPLIT_MIX_64.create(replay.getSeed());
		}
		return null;
	}

	private static UniformRandomProvider getRng() {
		UniformRandomProvider current = rng;
		if (current != null) {
			return current;
		}
		return ThreadLocalRandomSource.current(RandomSource.SPLIT_MIX_64);
	}

	/**
	 * Reloads the RNG from the current replay configuration.
	 *
	 * <p>Intended for deterministic integration tests that switch replay mode
	 * in-process.</p>
	 */
	public static synchronized void reloadFromReplayConfig() {
		rng = createReplayRng();
	}

	public static UniformRandomProvider getRNG() {
		return getRng();
	}
	
	/**
	 * Uses Apache Commons RNG library to get a double.
	 * 
	 * @param n
	 * @return
	 */
	private static int getInt(int n) {
		if (n <= 0) {
			throw new IllegalArgumentException("Bound must be positive: " + n);
		}

		if (replay.isReplayMode()) {
			return replay.consumeRandomInt(n);
		}

		int value = getRng().nextInt(n);
		if (replay.isRecordMode()) {
			replay.recordRandomInt(n, value);
		}
		return value;
	}
	
	/**
	 * Uses Apache Commons RNG library to get a double.
	 * 
	 * @return
	 */
	private static double getDouble() {
		if (replay.isReplayMode()) {
			return replay.consumeRandomDouble();
		}

		double value = getRng().nextDouble();
		if (replay.isRecordMode()) {
			replay.recordRandomDouble(value);
		}
		return value;
	}
	
	/**
	 * Returns a random element from a set.
	 * 
	 * @param <E>
	 * @param set
	 * @return
	 */
	@SuppressWarnings("null")
	public static <E> E getARandSet(Set<E> set) {
		if (set == null || set.isEmpty()) {
			return null;
		}

		int selected = getRandomInt(set.size() - 1);
		Iterator<E> iterator = set.iterator();
		for (int i = 0; i < selected && iterator.hasNext(); i++) {
			iterator.next();
		}
		return iterator.hasNext() ? iterator.next() : null;
	}
    
	/**
	 * Gets a random element from a List.
	 * 
	 * @param <E> The element in the lsit
	 * @param collection
	 * @return Element selected at random or a null if the lsit is empty
	 */
	@SuppressWarnings("null")
    public static <E> E getRandomElement(List<E> collection) {
		if (collection != null && !collection.isEmpty()) {
			int selected = RandomUtil.getRandomInt(collection.size() - 1);
			return collection.get(selected);
		}
		return null;
    }
    
	/**
	 * Returns true if given number is less than a random percentage.
	 *
	 * @param randomLimit the random percentage limit
	 * @return true if random percent is less than percentage limit
	 */
	public static boolean lessThanRandPercent(int randomLimit) {
		return chance(randomLimit / 100D);
	}

	/**
	 * Returns true if given number is less than a random percentage.
	 *
	 * @param randomLimit the random percentage limit
	 * @return true if random percent is less than percentage limit
	 */
	public static boolean lessThanRandPercent(double randomLimit) {
		return chance(randomLimit / 100D);
	}

	/**
	 * Returns true if a random draw is lower than the probability.
	 *
	 * @param probability a probability in [0,1].
	 */
	public static boolean chance(double probability) {
		if (Double.isNaN(probability)) {
			throw new IllegalArgumentException("Probability cannot be NaN.");
		}
		double bounded = Math.max(0D, Math.min(1D, probability));
		return getDouble() < bounded;
	}

	/**
	 * Returns a random int number from 0 to (and including) the number given.
	 *
	 * @param ceiling the int limit for the random number
	 * @return the random number
	 */
	public static int getRandomInt(int ceiling) {
		if (ceiling < 0)
			throw new IllegalArgumentException(Msg.getString("RandomUtil.log.ceilingMustBePositive") + ceiling); //$NON-NLS-1$
		return getInt(ceiling + 1);
	}

	/**
	 * Returns a random int number from 0 (inclusive) to ceiling (exclusive).
	 *
	 * @param ceilingExclusive the exclusive upper bound
	 * @return the random number
	 */
	public static int getRandomIntExclusive(int ceilingExclusive) {
		if (ceilingExclusive <= 0) {
			throw new IllegalArgumentException("Exclusive ceiling must be positive: " + ceilingExclusive);
		}
		return getInt(ceilingExclusive);
	}

	/**
	 * Returns a random int number from a given base number to (and including) the
	 * ceiling number given.
	 *
	 * @param base    the minimum number result (can be +ve or -ve)
	 * @param ceiling the maximum number result (can be +ve or -ve)
	 * @return the random number
	 */
	public static int getRandomInt(int base, int ceiling) {
		if (ceiling < base)
			throw new IllegalArgumentException(Msg.getString("RandomUtil.log.ceilingMustGreaterBase")); //$NON-NLS-1$
		return getInt(ceiling - base + 1) + base;
	}

	/**
	 * Returns a random int number from base (inclusive) to ceiling (exclusive).
	 *
	 * @param baseInclusive minimum bound (inclusive)
	 * @param ceilingExclusive maximum bound (exclusive)
	 * @return the random number
	 */
	public static int getRandomIntExclusive(int baseInclusive, int ceilingExclusive) {
		if (ceilingExclusive <= baseInclusive) {
			throw new IllegalArgumentException("Exclusive ceiling must be greater than base.");
		}
		return getInt(ceilingExclusive - baseInclusive) + baseInclusive;
	}

	/**
	 * Returns a random double number from 0 to the ceiling number given.
	 *
	 * @param ceiling the maximum number result
	 * @return the random number
	 */
	public static double getRandomDouble(double ceiling) {
		return getDouble() * ceiling;
	}

	/**
	 * Returns a random double number from base to the ceiling number given.
	 *
	 * @param ceiling the maximum number result
	 * @return the random number
	 */
	public static double getRandomDouble(double base, double ceiling) {
		if (ceiling < base)
			throw new IllegalArgumentException(Msg.getString("RandomUtil.log.ceilingMustGreaterBase")); //$NON-NLS-1$
		// Note: switch from using ThreadLocalRandom.current().nextDouble(base, ceiling)
		return (getDouble() * (ceiling - base)) + base;
	}

	/**
//	 * Returns a random double number (-infi to +infi) under Gaussian ("normally") distributed with
//	 * mean 0.0 and standard deviation 1.0 from this random number generator's
//	 * sequence
//	 *
//	 * @return the random number
//	 */
//	public static double getGaussianDouble() {
//		return getRandom().nextGaussian();
//	}

	/**
	 * Computes a positive gaussian random double number.
	 * 
	 * @param center - the mean (where the average values will cluster around the random number with one variance
	 * @param stdDev - the spread of the gaussian distribution
	 * @return a positive-only random double number.
	 */
	public static double getGaussianPositive(double center, double stdDev) {
		if (stdDev <= 0D) {
			throw new IllegalArgumentException("Standard deviation must be positive.");
		}

		double value = 0D;
		do {
			value = center + (stdDev * getStandardGaussian());
		} while (value <= 0D);

		return value;
	}
	
	/**
	 * Computes a gaussian random double number.
	 * 
	 * @param center - the mean (where the average values will cluster around the random number with one variance
	 * @param stdDev - the spread of the gaussian distribution
	 * @return a positive-only random double number.
	 */
	public static double getGaussian(double center, double stdDev) {
		if (stdDev <= 0D) {
			throw new IllegalArgumentException("Standard deviation must be positive.");
		}
		return center + (stdDev * getStandardGaussian());
	}

	/**
	 * Generates a standard normal variate using replay-aware uniform samples.
	 */
	private static double getStandardGaussian() {
		double u1;
		do {
			u1 = getDouble();
		} while (u1 <= 0D);
		double u2 = getDouble();
		return Math.sqrt(-2D * Math.log(u1)) * Math.cos(2D * Math.PI * u2);
	}
	
	
	/**
	 * Returns a random integer from 1 to the given integer. 1 has twice the chance
	 * of being chosen than 2 and so forth to the given integer.
	 *
	 * @param ceiling the maximum integer result (ceiling > 0)
	 * @return the random integer
	 */
	public static int getRandomRegressionInteger(int ceiling) {
		if (ceiling <= 0) {
			throw new IllegalArgumentException("Ceiling must be positive.");
		}

		double totalWeight = 0D;
		double weight = 1D;

		for (int x = 0; x < ceiling; x++) {
			totalWeight += weight;
			weight /= 2D;
		}

		double randWeight = getRandomDouble(totalWeight);

		totalWeight = 0D;
		weight = 1D;
		int result = 0;

		for (int x = 0; x < ceiling; x++) {
			totalWeight += weight;
			weight /= 2D;
			if (randWeight < totalWeight) {
				result = x + 1;
				break;
			}
		}

		return result;
	}

	/**
	 * Returns a random integer from the base to the ceiling. Note: the [base] has
	 * twice the chance of being chosen than [the base + 1] and so forth to the
	 * given integer.
	 *
	 * @param base    the minimum number result
	 * @param ceiling the maximum integer result, ( ceiling > 0 )
	 * @return the random integer
	 */
	public static int getRandomRegressionInteger(int base, int ceiling) {
		if (ceiling < base) {
			throw new IllegalArgumentException(Msg.getString("RandomUtil.log.ceilingMustGreaterBase")); //$NON-NLS-1$
		}

		double totalWeight = 0D;
		double weight = 1D;

		for (int x = base; x <= ceiling; x++) {
			totalWeight += weight;
			weight /= 2D;
		}

		double randWeight = getRandomDouble(totalWeight);

		totalWeight = 0D;
		weight = 1D;
		int result = 0;
		for (int x = base; x <= ceiling; x++) {
			totalWeight += weight;
			weight /= 2D;
			if (randWeight < totalWeight) {
				result = x;
				break;
			}
		}

		return result;
	}

	/**
	 * Gets the average value returned from the getRandomRegressionInteger method.
	 *
	 * @param ceiling the maximum integer result, (ceiling > 0)
	 * @return average value.
	 */
	public static double getIntegerAverageValue(int ceiling) {

		if (ceiling < 1) {
			throw new IllegalArgumentException("Ceiling must be positive");
		}
		double totalProbability = 0D;
		double totalValue = 0D;

		double probability = 1D;
		for (int x = 1; x <= ceiling; x++) {
			totalValue += x * probability;
			totalProbability += probability;
			probability /= 2D;
		}
		if (totalProbability > 0)
			return totalValue / totalProbability;
		else
			return totalValue;
	}

	/**
	 * Shuffles a list in-place using replay-aware random draws.
	 *
	 * @param list list to shuffle
	 */
	public static <E> void shuffle(List<E> list) {
		Objects.requireNonNull(list, "List cannot be null.");
		for (int i = list.size() - 1; i > 0; i--) {
			int j = getRandomInt(i);
			Collections.swap(list, i, j);
		}
	}

	/**
	 * Returns a shuffled copy of a source list.
	 *
	 * @param source list to copy and shuffle
	 * @return shuffled copy
	 */
	public static <E> List<E> shuffledCopy(List<E> source) {
		Objects.requireNonNull(source, "Source list cannot be null.");
		List<E> copy = new ArrayList<>(source);
		shuffle(copy);
		return copy;
	}

	/**
	 * Picks up to {@code count} unique elements without replacement.
	 *
	 * @param source source list
	 * @param count requested sample size
	 * @return sampled elements in random order
	 */
	public static <E> List<E> sampleWithoutReplacement(List<E> source, int count) {
		Objects.requireNonNull(source, "Source list cannot be null.");
		if (count < 0) {
			throw new IllegalArgumentException("Sample count cannot be negative.");
		}
		if (source.isEmpty() || count == 0) {
			return List.of();
		}

		List<E> copy = shuffledCopy(source);
		int sampleSize = Math.min(count, copy.size());
		return List.copyOf(copy.subList(0, sampleSize));
	}

	/**
	 * Gets a random weighted object from a map.
	 *
	 * @param weightedMap a map of objects and their weights as Double values.
	 * @return randomly selected object from the list (or null if empty map).
	 */
	@SuppressWarnings("null")
	public static <T extends Object> T getWeightedRandomObject(Map<T, Double> weightedMap) {
		if (weightedMap == null) {
			throw new IllegalArgumentException("Weighted map argument cannot be null");
		}

		double minimumWeight = 0D;
		for (double weight : weightedMap.values()) {
			if (weight < minimumWeight) {
				minimumWeight = weight;
			}
		}

		double shift = (minimumWeight < 0D) ? -minimumWeight : 0D;
		double totalWeight = 0D;
		for (double weight : weightedMap.values()) {
			double adjusted = weight + shift;
			if (adjusted > 0D) {
				totalWeight += adjusted;
			}
		}

		if (totalWeight <= 0D) {
			return null;
		}

		double randWeight = getRandomDouble(totalWeight);
		T fallback = null;
		for (var entry : weightedMap.entrySet()) {
			double adjusted = entry.getValue() + shift;
			if (adjusted <= 0D) {
				continue;
			}
			fallback = entry.getKey();
			if (randWeight < adjusted) {
				return entry.getKey();
			}
			randWeight -= adjusted;
		}

		// Defensive fallback for floating-point edge cases.
		return fallback;
	}
	
	/**
	 * Gets a random weighted integer object from a map.
	 *
	 * @param weightedMap a map of objects and their weights as Double values.
	 * @return randomly selected object from the list (or null if empty map).
	 */
	@SuppressWarnings("null")
	public static <T extends Object> T getWeightedIntegerRandomObject(Map<T, Integer> weightedMap) {
		if (weightedMap == null) {
			throw new IllegalArgumentException(Msg.getString("RandomUtil.log.weightMapIsNull")); //$NON-NLS-1$
		}

		int totalWeight = 0;
		for (int weight : weightedMap.values()) {
			if (weight > 0) {
				totalWeight += weight;
			}
		}

		if (totalWeight <= 0) {
			return null;
		}

		int randWeight = getRandomIntExclusive(totalWeight);
		T fallback = null;
		for (var entry : weightedMap.entrySet()) {
			int weight = entry.getValue();
			if (weight <= 0) {
				continue;
			}
			fallback = entry.getKey();
			if (randWeight < weight) {
				return entry.getKey();
			}
			randWeight -= weight;
		}

		// Defensive fallback for rare edge cases after iteration.
		return fallback;
	}
}
