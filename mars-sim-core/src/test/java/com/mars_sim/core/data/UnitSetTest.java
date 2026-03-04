package com.mars_sim.core.data;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.mars_sim.core.Unit;
import com.mars_sim.core.UnitManager;
import com.mars_sim.core.UnitType;

class UnitSetTest {

	private static class TestUnit extends Unit {
		@Serial
		private static final long serialVersionUID = 1L;

		private final UnitType type;

		private TestUnit(String name, int identifier, UnitType type) {
			super(name, identifier);
			this.type = type;
		}

		@Override
		public UnitType getUnitType() {
			return type;
		}

		@Override
		public String getContext() {
			return "test";
		}
	}

	private static class StubUnitManager extends UnitManager {
		@Serial
		private static final long serialVersionUID = 1L;

		private final Map<Integer, Unit> byId = new HashMap<>();

		void register(Unit unit) {
			byId.put(unit.getIdentifier(), unit);
		}

		@Override
		public Unit getUnitByID(Integer id) {
			return byId.get(id);
		}
	}

	@Test
	void testCopyAndIdentifierLookup() {
		TestUnit u1 = new TestUnit("u1", 101, UnitType.PERSON);
		TestUnit u2 = new TestUnit("u2", 202, UnitType.PERSON);

		UnitSet<Unit> set = UnitSet.copyOf(List.of(u1, u2));
		assertEquals(2, set.size());
		assertTrue(set.containsIdentifier(101));
		assertFalse(set.containsIdentifier(999));
	}

	@Test
	void testAddRejectsNull() {
		UnitSet<Unit> set = new UnitSet<>();
		assertThrows(NullPointerException.class, () -> set.add(null));
	}

	@Test
	void testSerializationRoundTripRequiresReinit() throws IOException, ClassNotFoundException {
		TestUnit u1 = new TestUnit("u1", 111, UnitType.PERSON);
		TestUnit u2 = new TestUnit("u2", 222, UnitType.PERSON);

		UnitSet<Unit> original = new UnitSet<>();
		original.add(u1);
		original.add(u2);

		UnitSet<Unit> restored = deserialize(serialize(original));
		assertThrows(IllegalStateException.class, restored::size);

		StubUnitManager mgr = new StubUnitManager();
		mgr.register(u1);
		mgr.register(u2);
		UnitSet.reinit(mgr);

		assertEquals(2, restored.size());
		assertTrue(restored.contains(u1));
		assertTrue(restored.contains(u2));
	}

	@Test
	void testReinitFailureDoesNotLeakPendingEntries() throws IOException, ClassNotFoundException {
		TestUnit unit = new TestUnit("u1", 333, UnitType.PERSON);
		UnitSet<Unit> restored = deserialize(serialize(UnitSet.copyOf(List.of(unit))));

		StubUnitManager mgr = new StubUnitManager();
		assertThrows(IllegalStateException.class, () -> UnitSet.reinit(mgr));

		// Pending list should already be drained even on failure.
		assertDoesNotThrow(() -> UnitSet.reinit(mgr));

		// Set is still pending as reinit failed for this object.
		assertThrows(IllegalStateException.class, restored::size);
	}

	private static byte[] serialize(UnitSet<Unit> value) throws IOException {
		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
			 ObjectOutputStream oos = new ObjectOutputStream(baos)) {
			oos.writeObject(value);
			oos.flush();
			return baos.toByteArray();
		}
	}

	@SuppressWarnings("unchecked")
	private static UnitSet<Unit> deserialize(byte[] data) throws IOException, ClassNotFoundException {
		try (ByteArrayInputStream bais = new ByteArrayInputStream(data);
			 ObjectInputStream ois = new ObjectInputStream(bais)) {
			return (UnitSet<Unit>) ois.readObject();
		}
	}
}
