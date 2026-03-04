package com.mars_sim.core.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class RandomUtilTest {
  
    @Test
    void testGaussianPositive() {
    	for (int i=0; i< 100; i++) {
    		double rand = RandomUtil.getGaussianPositive(100, 5);
            assertTrue(rand >= 0, "Positive");
    	}
    }
    
    @Test
    void testRandomDouble() {
    	for (int i=0; i< 100; i++) {
    		double rand = RandomUtil.getRandomDouble(1);
            assertTrue(rand >= 0 && rand <= 1, "Positive");
    	}
    }
    
    @Test
    void testRandomInt() {
    	for (int i=0; i< 100; i++) {
    		int rand = RandomUtil.getRandomInt(2, 10);
            assertTrue(rand >= 2 && rand <= 10, "Within range");
    	}
    }

	@Test
	void testRandomIntExclusive() {
		for (int i = 0; i < 100; i++) {
			int rand = RandomUtil.getRandomIntExclusive(10);
			assertTrue(rand >= 0 && rand < 10, "Within exclusive range");
		}
	}

	@Test
	void testChanceBoundaries() {
		for (int i = 0; i < 100; i++) {
			assertFalse(RandomUtil.chance(0D), "Zero probability should never trigger");
			assertTrue(RandomUtil.chance(1D), "One probability should always trigger");
		}
	}

	@Test
	void testChanceRejectsNaN() {
		assertThrows(IllegalArgumentException.class, () -> RandomUtil.chance(Double.NaN));
	}

	@Test
	void testRegressionRangeIncludesBase() {
		int base = 4;
		int ceiling = 9;
		boolean seenBase = false;

		for (int i = 0; i < 1_000; i++) {
			int rand = RandomUtil.getRandomRegressionInteger(base, ceiling);
			assertTrue(rand >= base && rand <= ceiling, "Within inclusive range");
			if (rand == base) {
				seenBase = true;
			}
		}

		assertTrue(seenBase, "Regression generator should include the base value.");
	}

	@Test
	void testWeightedDoubleSelectionDoesNotMutateMap() {
		Map<String, Double> weighted = new LinkedHashMap<>();
		weighted.put("a", -2D);
		weighted.put("b", 1D);
		weighted.put("c", 3D);

		Map<String, Double> original = new LinkedHashMap<>(weighted);
		RandomUtil.getWeightedRandomObject(weighted);

		assertEquals(original, weighted, "Selection must not mutate caller's weights.");
	}

	@Test
	void testWeightedDoubleSelectionReturnsNullWhenNoPositiveAdjustedWeight() {
		Map<String, Double> weighted = new LinkedHashMap<>();
		weighted.put("a", 0D);
		weighted.put("b", 0D);

		assertNull(RandomUtil.getWeightedRandomObject(weighted));
	}

	@Test
	void testWeightedIntegerSelectionSingleEntry() {
		Map<String, Integer> weighted = new LinkedHashMap<>();
		weighted.put("a", 5);

		for (int i = 0; i < 100; i++) {
			assertEquals("a", RandomUtil.getWeightedIntegerRandomObject(weighted));
		}
	}

	@Test
	void testWeightedIntegerSelectionReturnsNullWhenNoPositiveWeight() {
		Map<String, Integer> weighted = new LinkedHashMap<>();
		weighted.put("a", 0);
		weighted.put("b", -1);

		assertNull(RandomUtil.getWeightedIntegerRandomObject(weighted));
	}

	@Test
	void testShuffledCopyAndSampleWithoutReplacement() {
		List<Integer> source = List.of(1, 2, 3, 4, 5);
		List<Integer> shuffled = RandomUtil.shuffledCopy(source);

		assertNotSame(source, shuffled);
		assertEquals(source.size(), shuffled.size());
		assertTrue(new HashSet<>(shuffled).containsAll(source));

		List<Integer> sample = RandomUtil.sampleWithoutReplacement(source, 3);
		assertEquals(3, sample.size());
		assertEquals(new HashSet<>(sample).size(), sample.size(), "Sample elements must be unique.");
		assertTrue(source.containsAll(sample));
	}

	@Test
	void testSampleWithoutReplacementInvalidCount() {
		assertThrows(IllegalArgumentException.class,
				() -> RandomUtil.sampleWithoutReplacement(List.of(1, 2, 3), -1));
	}
}
