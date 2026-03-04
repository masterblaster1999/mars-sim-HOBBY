/*
 * Mars Simulation Project
 * MapMetaData.java
 * @date 2023-08-02
 * @author Barry Evans
 */

package com.mars_sim.core.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.mars_sim.core.map.common.FileLocator;

/**
 * Represents the meta data associated with a type of map. It contains a "stack" of different 
 * resolution images.
 */
public class MapMetaData {
    private class Resolution{
        private boolean locallyAvailable;
        private String filename;

        Resolution(String filename, boolean locallyAvailable) {
            this.filename = filename;
            this.locallyAvailable = locallyAvailable;
        }

        void setLocal() {
            locallyAvailable = true;
        }

        String getFilename() {
            return filename;
        }

        boolean isLocal() {
            return locallyAvailable;
        }
    }

    private boolean colourful = true;
	private String id;
    private String description;
    
    private List<Resolution> listOfMaps;
    private Map<Integer, MapData> dataCache = new HashMap<>();
    private Map<Integer, List<Consumer<MapData>>> pendingCallbacks = new HashMap<>();
    
    MapMetaData(String id, String description, boolean colourful, List<String> array) {

        this.id = id;
        this.description = description;
        this.colourful = colourful;
        this.listOfMaps = new ArrayList<>();
        for(var a : array) {
            var locally = FileLocator.isLocallyAvailable(MapDataFactory.MAPS_FOLDER + a);
            listOfMaps.add(new Resolution(a, locally));
        }
    }
    
    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Gets the available number of level of resolution.
     * 
     * @return
     */
    public int getNumLevel() {
    	return listOfMaps.size();
    }
    
    /**
     * Is this a color map ? 
     * 
     * @return
     */
    public boolean isColourful() {
        return colourful;
    }

    /**
     * Callback from the MapData that is is not loaded locally
     * @param res
     */
    void setLocallyAvailable(int res) {
        listOfMaps.get(res).setLocal();
    }

    /**
     * Is the resolution loaded locally
     * @param newRes
     * @return
     */
    public boolean isLocal(int newRes) {
        return listOfMaps.get(newRes).isLocal();
    }

    /**
     * Gets the map data associate with a particular resolution. This may load async.
     * 
     * @param newRes the resolution level for the map data on thos "family"
     * @param callback the callback to notify when the map data is loaded
     * @return
     */
    public MapData getData(int newRes, Consumer<MapData> callback) {
        MapData cachedData;
        synchronized (this) {
            cachedData = dataCache.get(newRes);
            if (cachedData != null) {
                if (callback != null) {
                    if (cachedData.getStatus() == MapData.MapState.PENDING) {
                        pendingCallbacks.computeIfAbsent(newRes, r -> new ArrayList<>()).add(callback);
                    }
                    else {
                        callback.accept(cachedData);
                    }
                }
                return cachedData;
            }

            if (callback != null) {
                pendingCallbacks.computeIfAbsent(newRes, r -> new ArrayList<>()).add(callback);
            }
        }

        var filename = listOfMaps.get(newRes).getFilename();
        MapData loadedData = MapDataFactory.loadMapData(this, newRes, filename,
                data -> onDataReady(newRes, data));

        synchronized (this) {
            if (loadedData != null) {
                dataCache.put(newRes, loadedData);
            }
        }

        if ((loadedData != null) && (loadedData.getStatus() != MapData.MapState.PENDING)) {
            onDataReady(newRes, loadedData);
        }
        return loadedData;
    }

    private void onDataReady(int resolution, MapData data) {
        List<Consumer<MapData>> callbacks;
        synchronized (this) {
            callbacks = pendingCallbacks.remove(resolution);
        }

        if (callbacks == null) {
            return;
        }

        for (Consumer<MapData> callback : callbacks) {
            callback.accept(data);
        }
    }
    
	/**
	 * Compares if an object is the same as this unit
	 *
	 * @param obj
	 */
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (this.getClass() != obj.getClass())
			return false;
		return this.id == ((MapMetaData)obj).getId();
	}

	/**
	 * Gets the hash code for this object.
	 *
	 * @return hash code.
	 */
	public int hashCode() {
		return description.hashCode() * id.hashCode();
	}
}
