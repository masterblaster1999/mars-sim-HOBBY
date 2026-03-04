/*
 * Mars Simulation Project
 * UnitSet.java
 * @date 2022-07-29
 * @author Barry Evans
 */
package com.mars_sim.core.data;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Spliterator;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.stream.Stream;

import com.mars_sim.core.UnitIdentifer;
import com.mars_sim.core.UnitManager;

/**
 * This class holds a set of Unit classes. It has a customised serialization 
 * format that only stores the Unit identifiers. The Unit references are restored
 * after deserialisation via the reinit method.
 * 
 * @param <T> Unit subclass.
 */
public class UnitSet<T extends UnitIdentifer> 
	implements Set<T>, Serializable {

	@Serial
	private static final long serialVersionUID = 1L;
	private static final String PENDING_REINIT_ERROR =
			"UnitSet has pending deserialised IDs. Call UnitSet.reinit(UnitManager) first.";
	 
    // The list of UnitSet that have been deserialised and need initialising
	private static final List<UnitSet<?>> INSTANCES = Collections.synchronizedList(new ArrayList<>());
	
	// The set of Unit references
	private transient Set<T> units;
	
	// This is the transient unit identifiers only used between readObject and reinit.
	private transient int[] ids = null;

	
	public UnitSet() {
		this(0);
	}

	public UnitSet(int expectedSize) {
		super();
		
		this.units = expectedSize > 0 ? new HashSet<>(expectedSize) : new HashSet<>();
	}

	public UnitSet(Collection<? extends T> initialUnits) {
		this(initialUnits == null ? 0 : initialUnits.size());
		if (initialUnits != null) {
			addAll(initialUnits);
		}
	}

	public static <U extends UnitIdentifer> UnitSet<U> copyOf(Collection<? extends U> source) {
		return new UnitSet<>(source);
	}

	private Set<T> liveUnits() {
		if (ids != null) {
			throw new IllegalStateException(PENDING_REINIT_ERROR);
		}
		if (units == null) {
			units = new HashSet<>();
		}
		return units;
	}

	public boolean containsIdentifier(int identifier) {
		for (T unit : liveUnits()) {
			if (unit != null && unit.getIdentifier() == identifier) {
				return true;
			}
		}
		return false;
	}
    
	@Override
	public void forEach(Consumer<? super T> action) {
		liveUnits().forEach(action);
	}

	@Override
	public int size() {
		return liveUnits().size();
	}

	@Override
	public boolean isEmpty() {
		return liveUnits().isEmpty();
	}

	@Override
	public boolean contains(Object o) {
		return liveUnits().contains(o);
	}

	@Override
	public Iterator<T> iterator() {
		return liveUnits().iterator();
	}

	@Override
	public Object[] toArray() {
		return liveUnits().toArray();
	}

	@Override
	public <A> A[] toArray(A[] a) {
		return liveUnits().toArray(a);
	}

	@Override
	public boolean add(T e) {
		return liveUnits().add(Objects.requireNonNull(e, "UnitSet does not support null elements."));
	}

	@Override
	public boolean remove(Object o) {
		return liveUnits().remove(o);
	}

	@Override
	public boolean containsAll(Collection<?> c) {
		return liveUnits().containsAll(c);
	}

	@Override
	public boolean addAll(Collection<? extends T> c) {
		Objects.requireNonNull(c, "Collection cannot be null.");
		if (c.isEmpty()) {
			return false;
		}
		for (T element : c) {
			Objects.requireNonNull(element, "UnitSet does not support null elements.");
		}
		return liveUnits().addAll(c);
	}

	@Override
	public boolean retainAll(Collection<?> c) {
		return liveUnits().retainAll(c);
	}

	@Override
	public boolean removeAll(Collection<?> c) {
		return liveUnits().removeAll(c);
	}

	@Override
	public <A> A[] toArray(IntFunction<A[]> generator) {
		return liveUnits().toArray(generator);
	}

	@Override
	public void clear() {
		liveUnits().clear();
	}

	@Override
	public boolean equals(Object o) {
		return liveUnits().equals(o);
	}

	@Override
	public int hashCode() {
		return liveUnits().hashCode();
	}

	@Override
	public Spliterator<T> spliterator() {
		return liveUnits().spliterator();
	}

	@Override
	public boolean removeIf(Predicate<? super T> filter) {
		return liveUnits().removeIf(filter);
	}

	@Override
	public Stream<T> stream() {
		return liveUnits().stream();
	}

	@Override
	public Stream<T> parallelStream() {
		return liveUnits().parallelStream();
	}
	
	/**
	 * Reads the object which is represented as an array of ints of the Unit
	 * identifiers. This are held in a transient array until the reinit
	 * method is called.
	 * 
	 * @param ois
	 * @throws ClassNotFoundException
	 * @throws IOException
	 */
	@Serial
    private void readObject(ObjectInputStream ois) 
      throws ClassNotFoundException, IOException {
		Object raw = ois.readUnshared();
		if (!(raw instanceof int[] readIds)) {
			throw new IOException("Invalid UnitSet stream format.");
		}
		ids = readIds;
		units = new HashSet<>(Math.max(16, ids.length));
         
        registerInitialisation(this);
    }
    
	/**
	 * Serialises this UnitSet as an array of ints which are the Unit Identifiers
	 * of the set members.
	 * 
	 * @param oos
	 * @throws IOException
	 */
	@Serial
    private void writeObject(ObjectOutputStream oos) 
	      throws IOException {
    	Set<T> current = liveUnits();
        int [] heldIDs = new int[current.size()];
        int i = 0;
        for(UnitIdentifer u : current) {
        	if (u == null) {
        		throw new IOException("Cannot serialise UnitSet containing null Unit references.");
        	}
        	heldIDs[i++] = u.getIdentifier();
        }
         
        // Not shared so trim the effort
        oos.writeUnshared(heldIDs);
	}

	/**
	 * Registers an instance to the global post-serialisation initialisation list.
	 * 
	 * @param i
	 */
	private static void registerInitialisation(UnitSet<?> i) {
		Objects.requireNonNull(i, "UnitSet instance cannot be null.");
		INSTANCES.add(i);
	}
	
	/**
	 * Reinitialises any deserialised UnitSets; this turns the Unit ids into
	 * Unit references.
	 * 
	 * @param mgr
	 */
	public static void reinit(UnitManager mgr) {
		Objects.requireNonNull(mgr, "UnitManager cannot be null.");
		
		List<UnitSet<?>> snapshot;
		synchronized (INSTANCES) {
			if (INSTANCES.isEmpty()) {
				return;
			}
			snapshot = new ArrayList<>(INSTANCES);
			INSTANCES.clear();
		}

		for (UnitSet<?> i : snapshot) {
			i.reload(mgr);
		}
	}
    	
    /**
     * Converts the temp list of Unit identifiers into the Unit references
     * into the internal set.
     * 
     * @param mgr
     */
	@SuppressWarnings("unchecked")
	private void reload(UnitManager mgr) {
		if (ids == null) {
			return;
		}

		Set<T> restored = new HashSet<>(Math.max(16, ids.length));
		for(int id : ids) {
			T found = (T) mgr.getUnitByID(id);
			if (found == null) {
				throw new IllegalStateException("Cannot find Unit for id: " + id);
			}
			restored.add(found);
		}
		units = restored;
		ids = null;
	}
}
