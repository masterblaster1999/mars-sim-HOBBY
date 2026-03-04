/*
 * Mars Simulation Project
 * SurfaceManager.java
 * @date 2024-10-02
 * @author Barry Evans
 */
package com.mars_sim.core.map.location;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * This class manages a collection of SurfaceFeatures on the surface of Mars.
 * These are held in a tiled internal structure based on the Coordinates
 * giving it optimised lookup on Coordinate.
 */
public class SurfaceManager<T extends SurfacePOI> implements Serializable {
	private static final long serialVersionUID = 1L;
    private static final int LATITUDE_SLICES = 6;
    private static final double LATITUDE_RANGE = Math.PI/LATITUDE_SLICES;

    @SuppressWarnings("unchecked")
    private List<T>[] slices = new List[LATITUDE_SLICES];

    public SurfaceManager() {
        Arrays.setAll(slices, element -> new ArrayList<>());
    }

    public void addFeature(T newFeature) {
        T checkedFeature = Objects.requireNonNull(newFeature, "newFeature");
        // select the best collection 
        int subId = getSlice(checkedFeature.getCoordinates().getPhi());
        slices[subId].add(checkedFeature);
    }

    /**
     * Selects the best slicer based on the coordinate. This is based on the Latitude (phi).
     * 
     * @param phi Latitude phi value
     * @return
     */
    private int getSlice(double phi) {
        int idx = (int)(phi/LATITUDE_RANGE);
        if (idx < 0) {
            return 0;
        }
        else if (idx >= slices.length) {
            return slices.length-1;
        }
        return idx;
    }

    /**
     * Gets a feature at a specific location.
     * 
     * @param newLocation
     * @return
     */
    @SuppressWarnings("null")
    public T getFeature(Coordinates newLocation) {
        var top = getSlice(newLocation.getPhi());
        for (T feature : slices[top]) {
            if (feature != null && feature.getCoordinates().equals(newLocation)) {
                return feature;
            }
        }
        return null;
    }

    /**
     * Finds all features within a range from a center location.
     * 
     * @param center Center point
     * @param arcAngle 
     * @return
     */
    public List<T> getFeatures(Coordinates center, double arcAngle) {
        // Find the source the sublists based on the 4 points
        var top = getSlice(center.getPhi() + arcAngle);
        var bottom = getSlice(center.getPhi() - arcAngle);

        List<T> result = new ArrayList<>();
        for(int i = bottom; i <= top; i++) {
            for (T feature : slices[i]) {
                if (feature != null && center.getAngle(feature.getCoordinates()) <= arcAngle) {
                    result.add(feature);
                }
            }
        }

        return result;
    }

    /**
     * Gets the distribution of details per slice. 
     * 
     * @return Array of the number of items in each slice
     */
    public int[] getStats() {
        int[] result = new int[slices.length];
        for(int i = 0; i < slices.length; i++) {
            result[i] = slices[i].size();
        }
        return result;
    }
}
