/*
 * Mars Simulation Project
 * Building.java
 * @date 2025-09-01
 * @author Scott Davis
 */
package com.mars_sim.core.building;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;

import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationConfig;
import com.mars_sim.core.EntityEventType;
import com.mars_sim.core.UnitType;
import com.mars_sim.core.air.AirComposition;
import com.mars_sim.core.building.config.BuildingSpec;
import com.mars_sim.core.building.config.FunctionSpec;
import com.mars_sim.core.building.connection.InsidePathLocation;
import com.mars_sim.core.building.function.Administration;
import com.mars_sim.core.building.function.AstronomicalObservation;
import com.mars_sim.core.building.function.BuildingConnection;
import com.mars_sim.core.building.function.Communication;
import com.mars_sim.core.building.function.Computation;
import com.mars_sim.core.building.function.EVA;
import com.mars_sim.core.building.function.EarthReturn;
import com.mars_sim.core.building.function.Exercise;
import com.mars_sim.core.building.function.FoodProduction;
import com.mars_sim.core.building.function.Function;
import com.mars_sim.core.building.function.FunctionType;
import com.mars_sim.core.building.function.LifeSupport;
import com.mars_sim.core.building.function.LivingAccommodation;
import com.mars_sim.core.building.function.Management;
import com.mars_sim.core.building.function.Manufacture;
import com.mars_sim.core.building.function.MedicalCare;
import com.mars_sim.core.building.function.Recreation;
import com.mars_sim.core.building.function.Research;
import com.mars_sim.core.building.function.ResourceProcessing;
import com.mars_sim.core.building.function.RoboticStation;
import com.mars_sim.core.building.function.Storage;
import com.mars_sim.core.building.function.VehicleMaintenance;
import com.mars_sim.core.building.function.WasteProcessing;
import com.mars_sim.core.building.function.cooking.Cooking;
import com.mars_sim.core.building.function.cooking.Dining;
import com.mars_sim.core.building.function.farming.AlgaeFarming;
import com.mars_sim.core.building.function.farming.Farming;
import com.mars_sim.core.building.function.farming.Fishery;
import com.mars_sim.core.building.task.MaintainBuilding;
import com.mars_sim.core.building.utility.heating.ThermalGeneration;
import com.mars_sim.core.building.utility.power.PowerGeneration;
import com.mars_sim.core.building.utility.power.PowerGrid;
import com.mars_sim.core.building.utility.power.PowerMode;
import com.mars_sim.core.building.utility.power.PowerStorage;
import com.mars_sim.core.environment.MeteoriteImpactProperty;
import com.mars_sim.core.equipment.ItemHolder;
import com.mars_sim.core.equipment.ResourceHolder;
import com.mars_sim.core.events.HistoricalEvent;

import com.mars_sim.core.events.HistoricalEventManager;
import com.mars_sim.core.events.HistoricalEventType;
import com.mars_sim.core.logging.SimLogger;
import com.mars_sim.core.malfunction.Malfunction;
import com.mars_sim.core.malfunction.MalfunctionFactory;
import com.mars_sim.core.malfunction.MalfunctionManager;
import com.mars_sim.core.malfunction.Malfunctionable;
import com.mars_sim.core.malfunction.task.Repair;
import com.mars_sim.core.map.location.BoundedObject;
import com.mars_sim.core.map.location.LocalPosition;
import com.mars_sim.core.person.Person;
import com.mars_sim.core.person.PhysicalCondition;
import com.mars_sim.core.person.ai.NaturalAttributeType;
import com.mars_sim.core.person.ai.task.util.Task;
import com.mars_sim.core.robot.Robot;
import com.mars_sim.core.science.ScienceType;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.Temporal;
import com.mars_sim.core.tool.RandomUtil;
import com.mars_sim.core.unit.FixedUnit;
import com.mars_sim.core.unit.UnitHolder;

/**
 * The Building class is a settlement's building.
 */
public class Building extends FixedUnit implements Malfunctionable,
	 InsidePathLocation, Temporal, ResourceHolder, UnitHolder, ItemHolder {

	/** default serial id. */
	private static final long serialVersionUID = 1L;
	// default logger.
	private static final SimLogger logger = SimLogger.getLogger(Building.class.getName());

	private static final String _HAB = " hab";
	private static final String _HUB = " hub";
		
	/** The height of an airlock in meters */
	// Assume an uniform height of 2.5 meters in all buildings
	private static final double HEIGHT = 2.5;
	/** 500 W heater for use during EVA ingress */
	private static final double EVA_HEATER_KW = .5D;
	// Assuming 20% chance for each person to witness or be conscious of the
	// meteorite impact in an affected building
	private static final double METEORITE_IMPACT_PROBABILITY_AFFECTED = 20;

	// Data members
	/** The flag to track if the impact is immientnt for the current sol. */
	boolean isImpactImminent = false;
	/** Checked by getAllImmovableBoundedObjectsAtLocation() in LocalAreaUtil */
	boolean inTransportMode = true;
	
	private int momentOfImpact = 999;
	/** The designated zone where this building is located at. */
	private int zone;
	/** The base level for this building. -1 for in-ground, 0 for above-ground. */
	private int baseLevel;

	/** Default : 22.5 deg celsius. */
	private double presetTemperature = 0; //22.5D
	private double width;
	// Q: how to handle the indefinite length of hallway/tunnel ?
	// "-1" if it doesn't exist.
	private double length;
	private double floorArea;
	private double areaFactor;
	private double facing;
	private double baseFullPowerRequirement;
	private double baseLowPowerRequirement;
	private double powerNeededForEVAHeater;
	
	/** Unique template id assigned for the settlement template of this building belong. */
	private String templateID;
	/** Type of building. */
	private String buildingType;

	/** The MalfunctionManager instance. */
	protected MalfunctionManager malfunctionManager;

	private EVA eva;
	private LifeSupport lifeSupport;
	private ThermalGeneration furnace;
	private Recreation rec;
	private Research lab;
	private RoboticStation roboticStation;
	private PowerGeneration generator;

	private PowerMode powerModeCache;
	private BuildingCategory category;
	private ConstructionType constructionType;
	/** The x and y location of this building. */
	private LocalPosition loc;

	/** A map of functions for this building. */
	private final EnumMap<FunctionType, Function> functionMap =
			new EnumMap<>(FunctionType.values()[0].getDeclaringClass());
	/** Cached immutable snapshot of function map values. */
	private transient List<Function> functionSnapshotCache;
	
	private static HistoricalEventManager eventManager;
	
	private static SimulationConfig simulationConfig = SimulationConfig.instance();

	/**
	 * Factory method to create from a building template
	 *
	 * @param spec the building 
	 * @param owner The owning Settlement
	 */
	public static Building createBuilding(BuildingTemplate template, Settlement owner) {
		Objects.requireNonNull(template, "Building template is required.");
		Objects.requireNonNull(owner, "Owner settlement is required.");

		String templateType = template.getBuildingType();
		var spec = BuildingManager.getBuildingConfig().getBuildingSpec(templateType);
		if (spec == null) {
			throw new IllegalArgumentException("No building specification configured for type '" + templateType + "'.");
		}

		return new Building(owner, template.getID(), template.getZone(), template.getBuildingName(),
							template.getBounds(), spec);
	}

	/**
	 * Constructor 1: the mandatory properties. 
	 *
	 * @param id           the building's unique ID number.
	 * @param buildingType the building Type.
	 * @param name         the building's name.
	 * @param bounds       the physical position of this Building
	 */
	public Building(Settlement owner, String id, int zone, String name,
					BoundedObject bounds, String buildingType, BuildingCategory category) {
		super(name, owner);

		Objects.requireNonNull(bounds, "Building bounds are required.");

		this.templateID = Objects.requireNonNull(id, "Building template id is required.");
		this.zone = zone;
		this.buildingType = Objects.requireNonNull(buildingType, "Building type is required.");
		this.category = Objects.requireNonNull(category, "Building category is required.");

		this.loc = bounds.getPosition();
		this.facing = bounds.getFacing();
		this.width = bounds.getWidth();
		this.length = bounds.getLength();

		this.powerModeCache = PowerMode.FULL_POWER;

		String normalizedName = name.toLowerCase(Locale.ROOT);
		if (normalizedName.contains(_HAB) || normalizedName.contains(_HUB)) {
			// For Habs and Hubs that have a circular footprint
			this.floorArea = Math.PI * (.5 * length) * (.5 * length);
		}
		else
			this.floorArea = length * width;
		
		areaFactor = Math.sqrt(floorArea) / 2;
				
		if (floorArea <= 0) {
			throw new IllegalArgumentException("Floor area cannot be -ve (w=" + width + ", l=" + length + ").");
		}
	}

	/**
	 * Constructor 2 : Constructs a Building object.
	 * Called by Constructor 1 and ConstructionSite's createBuilding().
	 *
	 * @param id           the building's unique ID number.
	 * @param buildingType the building Type.
	 * @param name         the building's name.
	 * @param bounds       the physical position of this Building
	 * @param manager      the building's building manager.
	 * @throws BuildingException if building can not be created.
	 */
	public Building(Settlement owner, String id, int zone, String name, BoundedObject bounds,
						BuildingSpec buildingSpec) {
		this(owner, id, zone, name,
				requireBuildingSpec(buildingSpec).getValidBounds(bounds),
				requireBuildingSpec(buildingSpec).getName(),
				requireBuildingSpec(buildingSpec).getCategory());
		buildingSpec = requireBuildingSpec(buildingSpec);
		
		constructionType = buildingSpec.getConstruction();

		baseLevel = buildingSpec.getBaseLevel();
		setDescription(buildingSpec.getDescription());

		// Get base power requirements.
		baseFullPowerRequirement = buildingSpec.getBasePowerRequirement();
		baseLowPowerRequirement = buildingSpec.getBasePowerDownPowerRequirement();

		// Set room temperature
		presetTemperature = buildingSpec.getPresetTemperature();
		
		// Determine total maintenance time.
		double totalMaintenanceTime = buildingSpec.getMaintenanceTime() / 3D;

		// Set up the function map
		for (FunctionType supported : buildingSpec.getFunctionSupported()) {
			FunctionSpec functionSpec = buildingSpec.getFunctionSpec(supported);
			if (functionSpec == null) {
				logger.warning(this, "Building spec '" + buildingSpec.getName()
						+ "' missing function configuration for " + supported + ".");
				continue;
			}
			totalMaintenanceTime += addFunction(functionSpec).getMaintenanceTime();
		}

		// Set up malfunction manager.
		malfunctionManager = new MalfunctionManager(this, buildingSpec.getWearLifeTime(), totalMaintenanceTime);
	
		malfunctionManager.addScopeString(buildingSpec.getName());
		
		// Add building type to the part scope
		simulationConfig.getPartConfiguration().addScopes(buildingSpec.getName());
				
		// Add each function to the malfunction scope.
		for (Function sfunction : getFunctionSnapshot()) {
			if (sfunction == null) {
				continue;
			}

			Set<String> scopes = sfunction.getMalfunctionScopeStrings();
			if (scopes == null || scopes.isEmpty()) {
				continue;
			}

			for (String scope : scopes) {
				malfunctionManager.addScopeString(scope);
			}
		}
	
		// Transfer all system scopes from BuildingSpec to malfunction manager.
		malfunctionManager.addScopeString(buildingSpec.getSystemScopes());
					
		// If no life support then no internal repairs.
		malfunctionManager.setSupportInsideRepair(hasFunction(FunctionType.LIFE_SUPPORT));
		
		// Initialize the scope map.
		malfunctionManager.initScopes();
	}

	private static BuildingSpec requireBuildingSpec(BuildingSpec spec) {
		return Objects.requireNonNull(spec, "Building specification is required.");
	}

	/**
	 * Gets the category of this building.
	 */
	public BuildingCategory getCategory() {
		return category;
	}

	/**
	 * Gets the preset temperature of a building.
	 *
	 * @return temperature (deg C)
	 */
	public double getPresetTemperature() {
		return presetTemperature;
	}

	public Administration getAdministration() {
		return getFunction(FunctionType.ADMINISTRATION);
	}

	public AlgaeFarming getAlgae() {
		return getFunction(FunctionType.ALGAE_FARMING);
	}
	
	public AstronomicalObservation getAstronomicalObservation() {
		return getFunction(FunctionType.ASTRONOMICAL_OBSERVATION);
	}

	public Dining getDining() {
		return getFunction(FunctionType.DINING);
	}

	public LifeSupport getLifeSupport() {
		if (lifeSupport == null) {
			lifeSupport = getFunction(FunctionType.LIFE_SUPPORT);
		}
		return lifeSupport;
	}

	public Farming getFarming() {
		return getFunction(FunctionType.FARMING);
	}

	public Fishery getFishery() {
		return getFunction(FunctionType.FISHERY);
	}

	public Communication getComm() {
		return getFunction(FunctionType.COMMUNICATION);
	}

	public Cooking getCooking() {
		return getFunction(FunctionType.COOKING);
	}

	public Exercise getExercise() {
		return getFunction(FunctionType.EXERCISE);
	}

	public EVA getEVA() {
		if (eva == null) {
			eva = getFunction(FunctionType.EVA);
		}
		return eva;
	}

	public EarthReturn getEarthReturn() {
		return getFunction(FunctionType.EARTH_RETURN);
	}

	public FoodProduction getFoodProduction() {
		return getFunction(FunctionType.FOOD_PRODUCTION);
	}

	public VehicleMaintenance getVehicleParking() {
		return getFunction(FunctionType.VEHICLE_MAINTENANCE);
	}

	public LivingAccommodation getLivingAccommodation() {
		return getFunction(FunctionType.LIVING_ACCOMMODATION);
	}

	public Management getManagement() {
		return getFunction(FunctionType.MANAGEMENT);
	}

	public Manufacture getManufacture() {
		return getFunction(FunctionType.MANUFACTURE);
	}

	public MedicalCare getMedical() {
		return getFunction(FunctionType.MEDICAL_CARE);
	}

	public PowerGeneration getPowerGeneration() {
		if (generator == null) {
			generator = getFunction(FunctionType.POWER_GENERATION);
		}
		return generator;
	}

	public Computation getComputation() {
		return getFunction(FunctionType.COMPUTATION);
	}

	public PowerStorage getPowerStorage() {
		return getFunction(FunctionType.POWER_STORAGE);
	}

	public Recreation getRecreation() {
		if (rec == null) {
			rec = getFunction(FunctionType.RECREATION);
		}
		return rec;
	}

	public Research getResearch() {
		if (lab == null) {
			lab = getFunction(FunctionType.RESEARCH);
		}
		return lab;
	}

	public ResourceProcessing getResourceProcessing() {
		return getFunction(FunctionType.RESOURCE_PROCESSING);
	}
	
	public RoboticStation getRoboticStation() {
		if (roboticStation == null) {
			roboticStation = getFunction(FunctionType.ROBOTIC_STATION);
		}
		return roboticStation;
	}

	public ThermalGeneration getThermalGeneration() {
		if (furnace == null) {
			furnace = getFunction(FunctionType.THERMAL_GENERATION);
		}
		return furnace;
	}

	public Storage getStorage() {
		return getFunction(FunctionType.STORAGE);
	}

	public VehicleMaintenance getVehicleMaintenance() {
		return getFunction(FunctionType.VEHICLE_MAINTENANCE);
	}

	public WasteProcessing getWasteProcessing() {
		return getFunction(FunctionType.WASTE_PROCESSING);
	}
	
	/**
	 * Gets the temperature of a building.
	 *
	 * @return temperature (deg C)
	 */
	public double getCurrentTemperature() {
		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			return furnace.getHeating().getCurrentTemperature();
	
		return presetTemperature;
	}

	/**
	 * Gets a function type that has with openly available (empty) activity spot.
	 *
	 * @return FunctionType
	 */
	public FunctionType getEmptyActivitySpotFunctionType() {
		Function f = getEmptyActivitySpotFunction();
		if (f != null)
			return f.getFunctionType();
		else
			return null;
	}

	/**
	 * Gets a function that has with openly available (or empty) activity spot.
	 *
	 * @return Function
	 */
	public Function getEmptyActivitySpotFunction() {
		List<Function> goodFunctions = new ArrayList<>();

		// First, use recreation function's empty activity spot if available
		Recreation recreation = getRecreation();
		if (recreation != null && recreation.hasEmptyActivitySpot()) {
			return recreation;
		}
								
		for (Function f : getFunctionSnapshot()) {
			if (f == null) {
				continue;
			}
			if (f.getFunctionType() != FunctionType.EVA 
				&& f.hasEmptyActivitySpot())
				goodFunctions.add(f);
		}

		if (goodFunctions.isEmpty())
			return null;

		// Choose a random function
		int index = RandomUtil.getRandomInt(goodFunctions.size() - 1);

		return goodFunctions.get(index);
	}

	/**
	 * Gets a local activity spot that is available (empty).
	 *
	 * @return FunctionType
	 */
	public LocalPosition getRandomEmptyActivitySpot() {
		
		// First, use the recreation function activity spot if available
		Recreation recreation = getRecreation();
		if (recreation != null) {
			LocalPosition availableLoc = recreation.getAvailableActivitySpot();
			if (availableLoc != null) {
				return availableLoc;
			}
		}

		for (Function f : getFunctionSnapshot()) {
			if (f == null) {
				continue;
			}
			if (f.getFunctionType() == FunctionType.EVA) {
				continue;
			}

			LocalPosition loc = f.getAvailableActivitySpot();
			if (loc != null)
				return loc;
		}

		return null;
	}
		
	/**
	 * Determines the building functions.
	 *
	 * @return list of building .
	 * @throws Exception if error in functions.
	 */
	public Function addFunction(FunctionSpec fSpec) {
		Objects.requireNonNull(fSpec, "Function specification is required.");
		FunctionType functionType = Objects.requireNonNull(fSpec.getType(), "Function type is required.");

		var f =  switch (functionType) {
			case ADMINISTRATION -> new Administration(this, fSpec);
			case ALGAE_FARMING -> new AlgaeFarming(this, fSpec);				
			case ASTRONOMICAL_OBSERVATION -> new AstronomicalObservation(this, fSpec);
			case CONNECTION -> new BuildingConnection(this, fSpec);
			case COMMUNICATION -> new Communication(this, fSpec);
			case COMPUTATION -> new Computation(this, fSpec);
			case COOKING -> new Cooking(this, fSpec);
			case DINING -> new Dining(this, fSpec);
			case EARTH_RETURN -> new EarthReturn(this, fSpec);
			case EVA -> new EVA(this, fSpec);
			case EXERCISE -> new Exercise(this, fSpec);
			case FARMING -> new Farming(this, fSpec);
			case FISHERY -> new Fishery(this, fSpec);
			case FOOD_PRODUCTION -> new FoodProduction(this, fSpec);
			case VEHICLE_MAINTENANCE -> new VehicleMaintenance(this, fSpec);
			case LIFE_SUPPORT -> new LifeSupport(this, fSpec);
			case LIVING_ACCOMMODATION -> new LivingAccommodation(this, fSpec);
			case MANAGEMENT -> new Management(this, fSpec);
			case MANUFACTURE -> new Manufacture(this, fSpec);
			case MEDICAL_CARE -> new MedicalCare(this, fSpec);
			case POWER_GENERATION -> new PowerGeneration(this, fSpec);
			case POWER_STORAGE -> new PowerStorage(this, fSpec);
			case RECREATION -> new Recreation(this, fSpec);
			case RESEARCH -> new Research(this, fSpec);
			case RESOURCE_PROCESSING -> new ResourceProcessing(this, fSpec);
			case ROBOTIC_STATION -> new RoboticStation(this, fSpec);
			case STORAGE -> new Storage(this, fSpec);
			case THERMAL_GENERATION -> new ThermalGeneration(this, fSpec);
			case WASTE_PROCESSING -> new WasteProcessing(this, fSpec);
			default ->
				throw new IllegalArgumentException("Do not know how to build Function " + functionType);
			};

		registerFunction(functionType, f);
		
		return f;
	}

	private void registerFunction(FunctionType functionType, Function function) {
		Objects.requireNonNull(functionType, "Function type cannot be null.");
		Objects.requireNonNull(function, "Function instance cannot be null.");

		Function existing = functionMap.putIfAbsent(functionType, function);
		if (existing != null) {
			logger.warning(this, "Duplicate function type '" + functionType + "' ignored for building " + getName() + ".");
			return;
		}

		updateFunctionCaches(functionType, function);
		invalidateFunctionSnapshot();
	}

	/**
	 * Checks if this building has a particular function.
	 *
	 * @param function the enum name of the function.
	 * @return true if it does.
	 */
	public boolean hasFunction(FunctionType functionType) {
		return functionType != null && functionMap.containsKey(functionType);
	}

	/**
	 * Gets a specific function from the function map.
	 * 
	 * @param key function type key
	 * @return the stored Function, cast to the expected subtype
	 */
	@SuppressWarnings("unchecked")
	public <T extends Function> T getFunction(FunctionType key) {
		return (T) functionMap.get(key);
	}

	/**
	 * Gets a collection of functions from the function map.
	 */
	public Collection<Function> getFunctions() {
		return getFunctionSnapshot();
	}

	/**
	 * Returns a stable snapshot of non-null functions.
	 */
	private List<Function> getFunctionSnapshot() {
		if (functionSnapshotCache == null) {
			List<Function> result = new ArrayList<>(functionMap.size());
			for (Function function : functionMap.values()) {
				if (function != null) {
					result.add(function);
				}
			}
			functionSnapshotCache = Collections.unmodifiableList(result);
		}
		return functionSnapshotCache;
	}

	private void invalidateFunctionSnapshot() {
		functionSnapshotCache = null;
	}
		
	/**
	 * Removes the building's functions from the settlement.
	 */
	public void removeFunctionsFromSettlement() {

		for (Function f : getFunctionSnapshot()) {
			f.removeFromSettlement();
			removeFunction(f);
		}

		functionMap.clear(); // Do NOT nullify
		clearAllFunctionCaches();
		invalidateFunctionSnapshot();
	}

	/**
	 * Removes a building function.
	 *
	 * @param function
	 */
	public void removeFunction(Function function) {
		if (function == null) {
			return;
		}

		FunctionType type = function.getFunctionType();
		if (type == null) {
			return;
		}

		Function mapped = functionMap.get(type);
		if (mapped == function) {
			functionMap.remove(type);
			clearFunctionCache(type);
			invalidateFunctionSnapshot();
			// Need to remove the function from the building function map
			getBuildingManager().removeOneFunctionfromBFMap(this, function);
		}
	}

	private void updateFunctionCaches(FunctionType type, Function function) {
		switch (type) {
			case EVA -> eva = function instanceof EVA value ? value : null;
			case LIFE_SUPPORT -> lifeSupport = function instanceof LifeSupport value ? value : null;
			case THERMAL_GENERATION -> furnace = function instanceof ThermalGeneration value ? value : null;
			case RECREATION -> rec = function instanceof Recreation value ? value : null;
			case RESEARCH -> lab = function instanceof Research value ? value : null;
			case ROBOTIC_STATION -> roboticStation = function instanceof RoboticStation value ? value : null;
			case POWER_GENERATION -> generator = function instanceof PowerGeneration value ? value : null;
			default -> {
				// No dedicated cache maintained for this function type.
			}
		}
	}

	private void clearFunctionCache(FunctionType type) {
		switch (type) {
			case EVA -> {
				eva = null;
				powerNeededForEVAHeater = 0;
			}
			case LIFE_SUPPORT -> lifeSupport = null;
			case THERMAL_GENERATION -> furnace = null;
			case RECREATION -> rec = null;
			case RESEARCH -> lab = null;
			case ROBOTIC_STATION -> roboticStation = null;
			case POWER_GENERATION -> generator = null;
			default -> {
				// No dedicated cache maintained for this function type.
			}
		}
	}

	private void clearAllFunctionCaches() {
		eva = null;
		lifeSupport = null;
		furnace = null;
		rec = null;
		lab = null;
		roboticStation = null;
		generator = null;
		powerNeededForEVAHeater = 0;
	}

	/**
	 * Gets the building's building manager.
	 *
	 * @return building manager
	 */
	public BuildingManager getBuildingManager() {
		return getAssociatedSettlement().getBuildingManager();
	}

	/**
	 * Gets the building type.
	 *
	 * @return building type as a String.
	 */
	public String getBuildingType() {
		return buildingType;
	}

	public double getWidth() {
		return width;
	}

	public double getLength() {
		return length;
	}

	public double getFloorArea() {
		return floorArea;
	}

	public double getAreaFactor() {
		return areaFactor;
	}
	
	/**
	 * Returns the volume of the building in liter.
	 *
	 * @return volume in liter
	 */
	public double getVolumeInLiter() {
		return floorArea * HEIGHT * 1000; // 1 Cubic Meter = 1,000 Liters
	}

	@Override
	public LocalPosition getPosition() {
		return loc;
	}

	@Override
	public double getFacing() {
		return facing;
	}

	public boolean getInTransport() {
		return inTransportMode;
	}

	public void setInTransport(boolean value) {
		inTransportMode = value;
	}

	/**
	 * Gets the base level of the building.
	 *
	 * @return -1 for in-ground, 0 for above-ground.
	 */
	public int getBaseLevel() {
		return baseLevel;
	}

	/**
	 * Gets the total power requirement for full-power mode on all functions.
	 *
	 * @return power in kW.
	 */
	public double getFullPowerRequired() {
		double result = baseFullPowerRequirement;

		// Determine power required for each function.
		for (Function function : getFunctionSnapshot()) {
			if (function == null) {
				continue;
			}
			double power = function.getFullPowerRequired();
			if (power > 0) {
				result += power;
			}
		}

		return result + powerNeededForEVAHeater;
	}

	/**
	 * Gets the total power requirement for full-power mode on all functions.
	 *
	 * @return power in kW.
	 */
	public double getCombinedPowerLoad() {
		double result = baseFullPowerRequirement;

		// Determine power required for each function.
		for (Function function : getFunctionSnapshot()) {
			if (function == null) {
				continue;
			}
			double power = function.getCombinedPowerLoad();
			if (power > 0) {
				result += power;
			}
		}

		return result + powerNeededForEVAHeater;
	}
	
	/**
	 * Gets the power generated for full-power mode on all functions.
	 *
	 * @return power in kW.
	 */
	public double getGeneratedPower() {
		double result = 0;

		PowerGeneration powerGeneration = getPowerGeneration();
		if (powerGeneration != null) {
			result = powerGeneration.getGeneratedPower();
		}

		return result;
	}
	
	/**
	 * Gets the total power requirement for low-power mode on all functions.
	 *
	 * @return power in kW.
	 */
	public double getLowPowerRequired() {
		double result = baseLowPowerRequirement;

		// Determine power required for each function.
		for (Function function : getFunctionSnapshot()) {
			if (function == null) {
				continue;
			}
			result += function.getLowPowerRequired();
		}

		return result;
	}

	/**
	 * Gets the building's power mode.
	 */
	public PowerMode getPowerMode() {
		return powerModeCache;
	}

	/**
	 * Sets the building's power mode.
	 */
	public void setPowerMode(PowerMode powerMode) {
		if (powerModeCache != powerMode) {
			powerModeCache = powerMode;
			fireUnitUpdate(PowerGrid.POWER_MODE_EVENT, this);
		}
	}

	/**
	 * Gets the heat this building currently required.
	 *
	 * @return heat in kW.
	 */
	public double getHeatRequired() {
		double result = 0;
		
		// Set the instance of furnace function.
		prepareFurnace();
		 
		if (furnace != null)
			result = furnace.getHeating().getHeatRequired();

		return result;
	}

	/**
	 * Prepares the furnace instance.
	 */
	private void prepareFurnace() {
		getThermalGeneration();
	}

	
	/**
	 * Gets the heat gain of this building.
	 *
	 * @return heat in kW.
	 */
	public double getHeatGain() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getHeatGain();

		return result;
	}
	
	/**
	 * Gets the heat loss of this building.
	 *
	 * @return heat in kW.
	 */
	public double getHeatLoss() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getHeatLoss();

		return result;
	}
	
	/**
	 * Gets the initial net heat gain of this building.
	 *
	 * @return heat in kW.
	 */
	public double getPreNetHeat() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getPreNetHeat();

		return result;
	}
	
	/**
	 * Gets the post net heat gain of this building.
	 *
	 * @return heat in kW.
	 */
	public double getPostNetHeat() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getPostNetHeat();

		return result;
	}
	
	/**
	 * Gets the air heat sink of this building.
	 *
	 * @return heat in kW.
	 */
	public double getAirHeatSink() {
		double result = 0;
		
		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getAirHeatSink();

		return result;
	}
	
	/**
	 * Gets the water heat sink of this building.
	 *
	 * @return heat in kW.
	 */
	public double getWaterHeatSink() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getWaterHeatSink();

		return result;
	}
	
	/**
	 * Gets the heat generated for this building currently.
	 *
	 * @return heat in kW.
	 */
	public double getHeatGenerated() {
		double result = 0;
		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getHeatGenerated();

		return result;
	}
	
	/**
	 * Gets the excess heat dumped on this building.
	 *
	 * @return heat in kW.
	 */
	public double getExcessHeat() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getExcessHeat();

		return result;
	}
	
	/**
	 * Gets the vent heat passively initiated by other building toward this building.
	 *
	 * @return heat in kW.
	 */
	public double getPassiveVentHeat() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getPassiveVentHeat();

		return result;
	}
	
	/**
	 * Gets the vent heat actively managed by this building via ventilation.
	 *
	 * @return heat in kW.
	 */
	public double getActiveVentHeat() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getActiveVentHeat();

		return result;
	}
	
	
	/**
	 * Gets the heat surplus of this building.
	 *
	 * @return heat in kW.
	 */
	public double getHeatSurplus() {
		double result = 0;
		
		// Gets the furnace instance.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeatSurplus();

		return result;
	}
	
	
	/**
	 * Gets the delta temperature match of this building.
	 *
	 * @return heat in kW.
	 */
	public double getDeltaTemp() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getDeltaTemp();

		return result;
	}

	/**
	 * Gets the deviation temperature match of this building.
	 *
	 * @return heat in kW.
	 */
	public double getDevTemp() {
		double result = 0;

		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			result = furnace.getHeating().getDevTemp();

		return result;
	}
	
	/**
	 * Dumps the excess heat to the building.
	 *
	 * @param heatGenerated
	 */
	public void dumpExcessHeat(double heatGenerated) {
		// Set the instance of furnace function.
		prepareFurnace();
		
		if (furnace != null)
			furnace.getHeating().insertExcessHeatComputation(heatGenerated);
	}

	/**
	 * Gets the nuclear heat of this building currently.
	 *
	 * @return heat in kW.
	 */
	public double getNuclearPowerGen() {
		double result = 0;

		// Gets the furnace instance.
		prepareFurnace();
				
		if (furnace != null)
			result = furnace.getNuclearPowerGen();

		return result;
	}
	
	/**
	 * Gets the solar heat of this building currently.
	 *
	 * @return heat in kW.
	 */
	public double getSolarPowerGen() {
		double result = 0;

		// Gets the furnace instance.
		prepareFurnace();
				
		if (furnace != null)
			result = furnace.getSolarPowerGen();

		return result;
	}
	
	/**
	 * Gets the electric heat of this building currently.
	 *
	 * @return heat in kW.
	 */
	public double getElectricPowerGen() {
		double result = 0;

		// Gets the furnace instance.
		prepareFurnace();
				
		if (furnace != null)
			result = furnace.getElectricPowerGen();

		return result;
	}
	
	/**
	 * Gets the fuel heat of this building currently.
	 *
	 * @return heat in kW.
	 */
	public double getFuelPowerGen() {
		double result = 0;

		// Gets the furnace instance.
		prepareFurnace();
				
		if (furnace != null)
			result = furnace.getFuelPowerGen();

		return result;
	}
	
	
	/**
	 * Gets the entity's malfunction manager.
	 *
	 * @return malfunction manager
	 */
	public MalfunctionManager getMalfunctionManager() {
		return malfunctionManager;
	}

	/**
	 * Gets the total amount of lighting power in this greenhouse.
	 *
	 * @return power (kW)
	 */
	public double getTotalPowerForEVA() {
		return powerNeededForEVAHeater;
	}

	/**
	 * Calculates the number of people in the airlock.
	 *
	 * @return number of people
	 */
	public int numOfPeopleInAirLock() {
		int num = 0;
		EVA evaFunction = getEVA();
		if (evaFunction != null) {
			num = evaFunction.getAirlock().getOccupants123().size();
			// Note: Assuming (.5) half of people are doing EVA ingress statistically
			powerNeededForEVAHeater = num * EVA_HEATER_KW * .5D; 
		}
		return num;
	}


	/**
	 * Gets the number of people.
	 *
	 * @return
	 */
	public int getNumPeople() {
		LifeSupport support = getLifeSupport();
		if (support != null) {
			return support.getOccupantNumber();
		}

		return 0;
	}


	/**
	 * Gets a collection of building occupants.
	 *
	 * @return
	 */
	public Collection<Person> getOccupants() {
		LifeSupport support = getLifeSupport();
		if (support != null) {
			return support.getOccupants();
		}
		
		return Collections.emptySet();
	}

	/**
	 * Gets a collection of robots.
	 *
	 * @return
	 */
	public Collection<Robot> getRobots() {
		RoboticStation station = getRoboticStation();
		if (station != null) {
			return station.getRobotOccupants();
		}
		
		return Collections.emptySet();
	}

	/**
	 * Gets a collection of people affected by this entity. Children buildings
	 * should add additional people as necessary.
	 *
	 * @return person collection
	 */
	public Collection<Person> getAffectedPeople() {

		Collection<Person> people = new HashSet<>();
		// Check all people in settlement.
		for(Person person : getAssociatedSettlement().getIndoorPeople()) {
			if (person.getBuildingLocation() == this) {
				people.add(person);
			}

			Task task = person.getMind().getTaskManager().getTask();

			// Add all people maintaining this building.
			if ((task instanceof MaintainBuilding maintainBuilding)
				&& (maintainBuilding.getEntity() == this) && !people.contains(person)) {
				people.add(person);
			}

			// Add all people repairing this facility.
			if ((task instanceof Repair repair) && (repair.getEntity() == this)
				&& !people.contains(person)) {
				people.add(person);
			}
		}

		return people;
	}

	/**
	 * Time passing for building.
	 *
	 * @param time amount of time passing (in millisols)
	 */
	@Override
	public boolean timePassing(ClockPulse pulse) {
		if (!isValid(pulse)) {
			return false;
		}

		// Send time to each building function.
		for (Function f : getFunctionSnapshot()) {
			if (f == null) {
				continue;
			}
			// Not needed for now. Will need this for future work
			f.timePassing(pulse);
		}

		// If powered up, active time passing.
		if (powerModeCache == PowerMode.FULL_POWER)
			malfunctionManager.activeTimePassing(pulse);

		// Update malfunction manager.
		malfunctionManager.timePassing(pulse);

		if (pulse.isNewSol()) {
			// Determine if a meteorite impact will occur within the new sol
			momentOfImpact = checkImpactProbability();
		}
		
		if (isImpactImminent && pulse.isNewIntMillisol()) {
			// The impact is not or no longer imminent.
			// Note: if the impact has already once. isImpactImminent will be set back to false.
			checkImpactSeverity(pulse);
		}
		
		inTransportMode = false;
		return true;
	}

	/**
	 * Checks for probability of a meteorite impact for this building in a sol.
	 * 
	 * @return momentOfImpact in millisol
	 */
	private int checkImpactProbability() {

		var meteorite = getBuildingManager().getMeteorite();

		// Note: if assuming a gauissan profile, p = mean + RandomUtil.getGaussianDouble() * standardDeviation
		// Will have 70% of values will fall between mean +/- standardDeviation, i.e., within one std deviation
	
		// Vary the angle
		double angleDegree = meteorite.getStandardIncidentAngle() * RandomUtil.getRandomDouble(.75, 1.25);
		
		double angularFactor = Math.sin(Math.toRadians(angleDegree)) ;
		
		// Note: vary the angle of impact will reduce the floorArea 
		
		double probability = angularFactor * floorArea * meteorite.getProbabilityOfImpactPerSQMPerSol();

		// Probability is in percentage unit between 0% and 100%
		if (probability > RandomUtil.getRandomDouble(100)) {
			// Set to true that an impact is about to occur for this sol
			isImpactImminent = true;
			// Set a time for the impact to happen any time between 0 and 1000 milisols
			momentOfImpact = RandomUtil.getRandomInt(1, 999);
			
			logger.log(this, Level.INFO, 0, 
					"A meteorite impact event was imminent (prob:" + Math.round(probability * 100_000.0)/100_000.0 
						+ "), forecasting at " + momentOfImpact + " millisols.");
		}
		else {
			// Set to false that an impact is about to occur for this sol
			isImpactImminent = false;
			
			// No the impact does not occur in the vicinity
//			May add back for debugging: logger.log(this, Level.INFO, 30_000, "Meteorite Impact event observed but occurred in settlement vicinity.");
		}
		
		return momentOfImpact;
	}
	
	/**
	 * Checks for the severity of a meteorite impact for this building.
	 * 
	 * @param pulse
	 */
	public void checkImpactSeverity(ClockPulse pulse) {
	
		int now = pulse.getMarsTime().getMillisolInt();

		if (now >= momentOfImpact) {

			// Reset the boolean immediately for keeping track of whether 
			// the impact has occurred
			isImpactImminent = false;
				
			MeteoriteImpactProperty meteorite = getBuildingManager().getMeteorite();
			
			// Find the length this meteorite can penetrate
			double penetratedLength = meteorite.getWallPenetration();

			double wallThick = getWallThickness();
			
			double reductionFraction = penetratedLength / wallThick;
			if (reductionFraction > 1)
				reductionFraction = 1;
			
			// The impact reduces the structural health of the building 
			// Future: it should also generates a repair task to at least assess the damage
			malfunctionManager.reduceWearLifeTime(reductionFraction);
			
			if (penetratedLength < wallThick) {
				// Case A: No. it's not breached
				logger.warning(this, 0, "Meteorite Impact event observed. Building wall not breached but damaged. "
						+ "Penetration fraction: " + Math.round(reductionFraction * 10.0)/10.0 + ".");
				
				// Future: need to set up a maintenance task to replace possibly broken external wall
				
				return ;
			}
	
			logger.warning(this, 0, "Meteorite Impact event observed. Building wall penetrated.");
			
			// Case B: Yes it's breached !	
			
			// Simulate the meteorite impact as a malfunction event for now
			Malfunction mal = malfunctionManager.triggerMalfunction(MalfunctionFactory
					.getMalfunctionByName(MalfunctionFactory.METEORITE_IMPACT_DAMAGE),
					true, this);

			logger.log(this, Level.INFO, 0, mal.getName() + " registered.");
			
			checkPersonImpact(mal);

			// Future: 
			// 1. Record this amount in the landscape in the settlement vicinity
			// 2. Send a person out to pick them up during a MaintainEVABuilding task
			
			// Store the meteorite fragment in the settlement
//			settlement.storeAmountResource(ResourceUtil.METEORITE_ID, floorArea * meteorite.getDebrisMass());

			logger.info(this, 0, "Estimated " + Math.round(meteorite.getDebrisMass() * 100.0)/100.0
					+ " kg of meteorite fragments in settlement vicinity");

		}
	}

	/**
	 * Determines the impacts on affected people.
	 * 
	 * @param mal
	 */
	private void checkPersonImpact(Malfunction mal) {

		String victimNames = null;
//		var settlement = getAssociatedSettlement();
		
		// check if someone under this roof may have seen/affected by the impact
		for (Person person : getOccupants()) {
			
			if (RandomUtil.lessThanRandPercent(METEORITE_IMPACT_PROBABILITY_AFFECTED)) {

				// Note 1: someone got hurt, declare medical emergency
				// Note 2: delineate the accidents from those listed in malfunction.xml
				// currently, malfunction whether a person gets hurt is handled by Malfunction
				// above
				int resilience = person.getNaturalAttributeManager()
						.getAttribute(NaturalAttributeType.STRESS_RESILIENCE);
				int courage = person.getNaturalAttributeManager()
						.getAttribute(NaturalAttributeType.COURAGE);
				double stressFactor = 10 + RandomUtil.getRandomDouble(10) - resilience / 10D - courage / 10D;
				PhysicalCondition pc = person.getPhysicalCondition();
				if (stressFactor > 0) {
		            logger.info(person, 0, "Adding " + Math.round(stressFactor * 100.0)/100.0 + " to the stress.");
					pc.addStress(stressFactor);
				}
					
				if (victimNames != null)
					victimNames += ", " + person.getName();
				else
					victimNames = person.getName();
				
				mal.setTraumatized(victimNames);

				if (pc.getStress() > 50)
					logger.warning(this, 0, victimNames + " was traumatized by the meteorite impact");

			} // check if this person happens to be inside the affected building
			
		} // loop for persons
		

		if (victimNames == null)
			victimNames = "";
			
		// Pick the last person who witness this event in the affected building. Could be no one.
		HistoricalEvent hEvent = new HistoricalEvent(HistoricalEventType.HAZARD_ACTS_OF_GOD,
								this, mal.getMalfunctionMeta().getName(),
					 "", victimNames,
								this, getAssociatedSettlement());

		if (eventManager == null)
			eventManager = Simulation.instance().getEventManager();
		
		eventManager.registerNewEvent(hEvent);

		fireUnitUpdate(EntityEventType.METEORITE_EVENT);
	}
	
	/**
	 * Gets the wall thickness based on the constructionType type.
	 */
	private double getWallThickness() {
		return switch(constructionType) {
			case PRE_FABRICATED 	-> 0.000_025_4;
			case INFLATABLE 		-> 0.000_001_8;
			case SEMI_ENGINEERED 	-> 0.000_010_0;
			default -> 0;
		};
	}

	public ConstructionType getConstruction() {
		return constructionType;
	}

	/**
	 * Gets the building's settlement template ID number.
	 *
	 * @return id.
	 */
	public String getTemplateID() {
		return templateID;
	}

	/**
	 * Gets the zone # where this building is at. It's zero by default. 
	 * Astronomy Observatory is located at zone 1.
	 *
	 * @return zone.
	 */
	public int getZone() {
		return zone;
	}

	/**
	 * Adds incoming heat arriving at this building due to ventilation.
	 * Note: heat gain if positive; heat loss if negative.
	 * 
	 * @param heat removed or added
	 */
	public void addVentInHeat(double heat) {
		// Set the instance of furnace function.
		prepareFurnace();

		if (furnace != null)
			furnace.getHeating().addVentInHeat(heat);
	}

	/**
	 * Gets the building air pressure.
	 * 
	 * @return
	 */
	public double getCurrentAirPressure() {
		double p = 0D;
		
		LifeSupport support = getLifeSupport();
		if (support != null) {
			p = support.getAir().getTotalPressure();
		}
		
		// convert from atm to kPascal
		return p * AirComposition.KPA_PER_ATM;
	}

	// NOTE: Name-based heuristic currently used only to infer potential multi-floor layouts.
	public boolean isAHabOrHub() {
		if (buildingType == null) {
			return false;
		}

		String normalizedType = buildingType.toLowerCase(Locale.ROOT);
        return normalizedType.contains(_HAB) || normalizedType.contains(_HUB);
    }

	/**
	 * Checks if the building has a lab with a particular science type
	 *
	 * @param type
	 * @return
	 */
	public boolean hasSpecialty(ScienceType type) {
		Research research = getResearch();
		if (research == null)
			return false;

		return research.hasSpecialty(type);
	}

	@Override
	public UnitType getUnitType() {
		return UnitType.BUILDING;
	}

	/**
	 * Gets the specific amount resources stored, NOT including those inside equipment.
	 *
	 * @param resource
	 * @return amount
	 */
	@Override
	public double getSpecificAmountResourceStored(int resource) {
		return getAssociatedSettlement().getSpecificAmountResourceStored(resource);
	}

	/**
	 * Gets all the specific amount resources stored, including those inside equipment.
	 *
	 * @param resource
	 * @return amount
	 */
	@Override
	public double getAllSpecificAmountResourceStored(int resource) {
		return getAssociatedSettlement().getAllSpecificAmountResourceStored(resource);
	}
	
	/**
	 * Gets the quantity of all stock and specific amount resource stored.
	 *
	 * @param resource
	 * @return quantity
	 */
	@Override
	public double getAllAmountResourceStored(int resource) {
		return getAssociatedSettlement().getAllAmountResourceStored(resource);
	}
	
	/**
	 * Stores the amount resource
	 *
	 * @param resource the amount resource
	 * @param quantity
	 * @return excess quantity that cannot be stored
	 */
	@Override
	public double storeAmountResource(int resource, double quantity) {
		return getAssociatedSettlement().storeAmountResource(resource, quantity);
	}

	/**
	 * Retrieves the resource.
	 *
	 * @param resource
	 * @param quantity
	 * @return quantity that cannot be retrieved
	 */
	@Override
	public double retrieveAmountResource(int resource, double quantity) {
		return getAssociatedSettlement().retrieveAmountResource(resource, quantity);
	}

	/**
	 * Gets the capacity of a particular amount resource.
	 *
	 * @param resource
	 * @return capacity
	 */
	@Override
	public double getSpecificCapacity(int resource) {
		return getAssociatedSettlement().getSpecificCapacity(resource);
	}

	/**
	 * Obtains the remaining combined storage space of a particular amount resource.
	 *
	 * @param resource
	 * @return quantity
	 */
	@Override
	public double getRemainingCombinedCapacity(int resource) {
		return getAssociatedSettlement().getRemainingCombinedCapacity(resource);
	}

	/**
	 * Obtains the remaining specific storage space of a particular amount resource.
	 *
	 * @param resource
	 * @return quantity
	 */
	@Override
	public double getRemainingSpecificCapacity(int resource) {
		return getAssociatedSettlement().getRemainingSpecificCapacity(resource);
	}
	
	/**
	 * Does it have unused space or capacity for a particular resource ?
	 * 
	 * @param resource
	 * @return
	 */
	@Override
	public boolean hasAmountResourceRemainingCapacity(int resource) {
		return getAssociatedSettlement().hasAmountResourceRemainingCapacity(resource);
	}
	
	/**
	 * Gets all stored amount resources.
	 *
	 * @return all stored amount resources.
	 */
	@Override
	public Set<Integer> getSpecificResourceStoredIDs() {
		return getAssociatedSettlement().getSpecificResourceStoredIDs();
	}
	
	/**
	 * Gets all stored amount resources in eqmInventory, including inside equipment.
	 *
	 * @return all stored amount resources.
	 */
	@Override
	public Set<Integer> getAllAmountResourceStoredIDs() {
		return getAssociatedSettlement().getAllAmountResourceStoredIDs();
	}

	@Override
	public int storeItemResource(int resource, int quantity) {
		return getAssociatedSettlement().storeItemResource(resource, quantity);
	}

	@Override
	public int retrieveItemResource(int resource, int quantity) {
		return getAssociatedSettlement().retrieveItemResource(resource, quantity);
	}


	@Override
	public int getItemResourceStored(int resource) {
		return getAssociatedSettlement().getItemResourceStored(resource);
	}

	/**
	 * Gets the remaining quantity of an item resource.
	 *
	 * @param resource
	 * @return quantity
	 */
	@Override
	public int getItemResourceRemainingQuantity(int resource) {
		return getAssociatedSettlement().getItemResourceRemainingQuantity(resource);
	}

	@Override
	public Set<Integer> getItemResourceIDs() {
		return getAssociatedSettlement().getItemResourceIDs();
	}
	
	@Override
	public double getCargoCapacity() {
		return 0;
	}
	
	/**
	 * Checks if this building is isInhabitable.
	 * 
	 * @return
	 */
	public boolean isInhabitable() {
		// Historical naming: true indicates no life-support capability.
		return !hasFunction(FunctionType.LIFE_SUPPORT);
	}
	
	@Override
	public boolean equals(Object obj) {
		return super.equals(obj);
	}

	/**
	 * Gets the hash code for this object.
	 *
	 * @return hash code.
	 */
	@Override
	public int hashCode() {
		return super.hashCode();
	}
}
