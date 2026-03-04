/*
 * Mars Simulation Project
 * EventTableModel.java
 * @date 2025-10-16
 * @author Barry Evans
 */
package com.mars_sim.ui.swing.tool.monitor;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mars_sim.core.Entity;
import com.mars_sim.core.events.HistoricalEvent;
import com.mars_sim.core.events.HistoricalEventCategory;
import com.mars_sim.core.events.HistoricalEventListener;
import com.mars_sim.core.events.HistoricalEventManager;
import com.mars_sim.core.events.HistoricalEventType;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.MarsTime;
import com.mars_sim.core.tool.Msg;
import com.mars_sim.ui.swing.components.ColumnSpec;
import com.mars_sim.ui.swing.utils.EntityModel;

/**
 * This class provides a table model for use with the MonitorWindow that
 * provides a mean to display the Historical Event. This is actually an Adapter
 * onto the existing Event Manager.
 */
@SuppressWarnings("serial")
class EventTableModel extends CachingTableModel<HistoricalEvent>
					implements HistoricalEventListener, EntityModel, FilteredTableModel {

	// Column names
	private static final int TIMESTAMP = 0;
	private static final int CATEGORY = 1;
	private static final int TYPE = 2;
	private static final int SEVERITY = 3;
	private static final int CAUSE = 4;
	private static final int WHILE = 5;
	private static final int WHO = 6;
	private static final int ENTITY = 7;
	private static final int SETTLEMENT = 8;
	private static final int COORDINATES = 9;
	
	private static final int COLUMNCOUNT = 10;
	private static final int TRIAGE_DEDUPE_WINDOW = Math.max(20,
			Integer.getInteger("mars.sim.monitor.event.triage.window", 80));

	private static final String FILTER_CRITICAL = "severity:critical";
	private static final String FILTER_HIGH = "severity:high";
	private static final String FILTER_INFO = "severity:info";
	private static final String FILTER_COLLAPSE_REPEATS = "triage:collapse_repeats";

	private enum TriageSeverity {
		CRITICAL("Critical"),
		HIGH("High"),
		INFO("Info");

		private final String label;

		private TriageSeverity(String label) {
			this.label = label;
		}
	}

	// Event that are too low level to display
	private static final Set<HistoricalEventType> BLOCKED_EVENTS = Set.of(
			HistoricalEventType.MISSION_EMERGENCY_BEACON_OFF,
			HistoricalEventType.MISSION_EMERGENCY_DESTINATION,
			HistoricalEventType.MISSION_NOT_ENOUGH_RESOURCES,
			HistoricalEventType.MISSION_MEDICAL_EMERGENCY,
			HistoricalEventType.MISSION_RENDEZVOUS,
			HistoricalEventType.MISSION_RESCUE_PERSON,
			HistoricalEventType.MISSION_SALVAGE_VEHICLE);

	/** Names of the displayed columns. */
	private static final ColumnSpec[] COLUMNS;

	static {
		COLUMNS = new ColumnSpec[COLUMNCOUNT];
		COLUMNS[TIMESTAMP] = new ColumnSpec(Msg.getString("EventTableModel.column.time"), MarsTime.class);
		COLUMNS[CATEGORY] = new ColumnSpec(Msg.getString("EventTableModel.column.category"),String.class);
		COLUMNS[TYPE] = new ColumnSpec(Msg.getString("EventTableModel.column.eventType"), String.class);
		COLUMNS[SEVERITY] = new ColumnSpec("Severity", String.class);
		COLUMNS[CAUSE] = new ColumnSpec(Msg.getString("EventTableModel.column.cause"), String.class);
		COLUMNS[WHILE] = new ColumnSpec(Msg.getString("EventTableModel.column.while"),String.class);
		COLUMNS[WHO] = new ColumnSpec(Msg.getString("EventTableModel.column.who"), Object.class);
		COLUMNS[ENTITY] = new ColumnSpec(Msg.getString("EventTableModel.column.entity"), String.class);
		COLUMNS[SETTLEMENT] = new ColumnSpec(Msg.getString("EventTableModel.column.hometown"), String.class);
		COLUMNS[COORDINATES] = new ColumnSpec(Msg.getString("EventTableModel.column.coordinates"), String.class);
	}

	private HistoricalEventManager eventManager;
	private Set<HistoricalEventCategory> blockedTypes = new HashSet<>();
	private final Deque<String> recentFingerprints = new ArrayDeque<>(TRIAGE_DEDUPE_WINDOW + 2);
	private final Set<String> recentFingerprintSet = new HashSet<>();
	private boolean showCritical = true;
	private boolean showHigh = true;
	private boolean showInfo = true;
	private boolean collapseRepeats = true;

	/**
	 * Constructor. Create a new Event model based on the specified event manager.
	 *
	 * @param manager   Manager to extract events from.
	 * @param notifyBox to present notification message to user.
	 */
	public EventTableModel(HistoricalEventManager manager) {
		super(Msg.getString("EventTableModel.tabName"), COLUMNS);
		setCountingMsgKey("EventTableModel.numberOfEvents");

		// Add this model as an event listener.
		this.eventManager = manager;
		
		// Add listener only when fully constructed
		eventManager.addListener(this);

		setSettlementColumn(SETTLEMENT);
	}

	/**
	 * Sets the settlement filter.
	 */
	@Override
	protected boolean applySettlementFilter(Set<Settlement> settlements) {
		resetRepeatWindow();
		List<HistoricalEvent> events = new ArrayList<>();
		for (HistoricalEvent event : eventManager.getEvents()) {
			if (isDisplayable(event, settlements) && acceptsRepeatPolicy(event)) {
				events.add(event);
			}
		}
	
		resetItems(events);	
		return true;
	}

	/**
	 * No implementation is needed.
	 * 
	 * @param activate Not used
	 */
	@Override
	public void setMonitorEntities(boolean activate) {
		// No need of monitoring any events. As each event is generated, it won't change.
	}

	/**
	 * Is the event displayable based on the current filters:
	 * 1) Home Town is in Settlement filter
	 * 2) Category is not blocked by user
	 * 3) Event Type is not blocked by system
	 * @param event
	 * @return
	 */
	private boolean isDisplayable(HistoricalEvent event, Set<Settlement> selectedSettlements) {
		if (!selectedSettlements.contains(event.getHomeTown())) {
			return false;
		}
		HistoricalEventCategory category = event.getCategory();
		HistoricalEventType eventType = event.getType();
		return !blockedTypes.contains(category)
				&& !BLOCKED_EVENTS.contains(eventType)
				&& isSeverityVisible(classifySeverity(event));
	}

	/**
	 * Returns the value of a Cell.
	 *
	 * @param event 
	 * @param columnIndex Column index of the cell.
	 */
	@Override
	protected Object getItemValue(HistoricalEvent event, int column) {
		Object result = null;

		switch (column) {
		
			case TIMESTAMP: {
				result = event.getTimestamp();
			}
				break;
	
			case CATEGORY: {
				result = event.getCategory().getName();
			}
				break;
	
			case TYPE: {
				result = event.getType().getName();
			}
				break;

			case SEVERITY: {
				result = classifySeverity(event).label;
			}
				break;
				
			case CAUSE: {
				result = event.getWhatCause();
			}
				break;	
	
			case WHILE: {
				result = event.getWhileDoing();
			}
				break;
	
			case WHO: {
				result = event.getWho();
			}
				break;
	
			case ENTITY: {
				var con = event.getEntity();
				result = (con != null ? con.getName() : null);
			}
				break;
	
			case SETTLEMENT: {
				var home = event.getHomeTown();
				result = home != null ? home.getName() : null;
			}
				break;
				
	
			case COORDINATES: {
				result = event.getCoordinates();
			}
				break;
				
			default:
		}

		return result;
	}

	/**
	 * Gets the Entity associated to the event
	 *
	 * @param row Indexes of Unit to retrieve.
	 * @return Unit at specified position.
	 */
	@Override
	public Entity getAssociatedEntity(int row) {
		return getItem(row).getEntity();
	}
	/**
	 * New event has been added.
	 */
	public synchronized void eventAdded(HistoricalEvent event) {
		if (isDisplayable(event, getSelectedSettlements()) && acceptsRepeatPolicy(event)) {
			addItem(event);
		}
	}

	/**
	 * Get a list of the supported filters and their active state based on the HistoricalEventCategory.
	 * @return
	 */	
	@Override
	public List<FilteredTableModel.Filter> getActiveFilters() {
		var filters = new ArrayList<FilteredTableModel.Filter>();
		filters.add(new FilteredTableModel.Filter(FILTER_CRITICAL, "Critical severity", showCritical));
		filters.add(new FilteredTableModel.Filter(FILTER_HIGH, "High severity", showHigh));
		filters.add(new FilteredTableModel.Filter(FILTER_INFO, "Info severity", showInfo));
		filters.add(new FilteredTableModel.Filter(FILTER_COLLAPSE_REPEATS, "Collapse repeats", collapseRepeats));
		for (HistoricalEventCategory category : HistoricalEventCategory.values()) {
			boolean isActive = !blockedTypes.contains(category);
			filters.add(new FilteredTableModel.Filter(category.name(), category.getName(), isActive));
		}
		return filters;
	}

	/**
	 * Enable/disable display of a category of events.
	 * @param category Name of the category
	 * @param selected true to display, false to block
	 */
	@Override
	public void setFilter(String category, boolean isDisplayed) {
		if (FILTER_CRITICAL.equals(category)) {
			showCritical = isDisplayed;
		}
		else if (FILTER_HIGH.equals(category)) {
			showHigh = isDisplayed;
		}
		else if (FILTER_INFO.equals(category)) {
			showInfo = isDisplayed;
		}
		else if (FILTER_COLLAPSE_REPEATS.equals(category)) {
			collapseRepeats = isDisplayed;
		}
		else {
			var type = HistoricalEventCategory.valueOf(category);
			if (isDisplayed) {
				blockedTypes.remove(type);
			}
			else {
				blockedTypes.add(type);
			}
		}

		reapplyFilter();
	}

	/**
	 * Prepares the model for deletion.
	 */
	@Override
	public void destroy() {
		eventManager.removeListener(this);

		super.destroy();
	}

	/**
	 * Events have been removed from the system. Just reload the table
	 */
	@Override
	public void eventsRemoved(int startIndex, int endIndex) {
		reapplyFilter();
	}

	private TriageSeverity classifySeverity(HistoricalEvent event) {
		HistoricalEventType type = event.getType();
		return switch(type) {
			case MEDICAL_DEATH,
				 HAZARD_ACTS_OF_GOD,
				 HAZARD_RADIATION_EXPOSURE,
				 MISSION_MEDICAL_EMERGENCY,
				 MISSION_EMERGENCY_BEACON_ON,
				 MALFUNCTION_PARTS_FAILURE -> TriageSeverity.CRITICAL;
			case MEDICAL_STARTS,
				 MEDICAL_DEGRADES,
				 MALFUNCTION_HUMAN_FACTORS,
				 MALFUNCTION_PROGRAMMING_ERROR,
				 MISSION_NOT_ENOUGH_RESOURCES,
				 MISSION_EMERGENCY_DESTINATION,
				 MISSION_ONLY_ONE_MEMBER,
				 MISSION_LEAD_NO_SHOW,
				 MISSION_SALVAGE_VEHICLE,
				 MISSION_RESCUE_PERSON -> TriageSeverity.HIGH;
			default -> TriageSeverity.INFO;
		};
	}

	private boolean isSeverityVisible(TriageSeverity severity) {
		return switch(severity) {
			case CRITICAL -> showCritical;
			case HIGH -> showHigh;
			case INFO -> showInfo;
		};
	}

	private void resetRepeatWindow() {
		recentFingerprints.clear();
		recentFingerprintSet.clear();
	}

	private boolean acceptsRepeatPolicy(HistoricalEvent event) {
		if (!collapseRepeats) {
			return true;
		}

		String fingerprint = buildFingerprint(event);
		if (recentFingerprintSet.contains(fingerprint)) {
			return false;
		}

		recentFingerprints.addLast(fingerprint);
		recentFingerprintSet.add(fingerprint);
		while (recentFingerprints.size() > TRIAGE_DEDUPE_WINDOW) {
			String removed = recentFingerprints.removeFirst();
			recentFingerprintSet.remove(removed);
		}
		return true;
	}

	private static String buildFingerprint(HistoricalEvent event) {
		String type = event.getType().name();
		String who = safe(event.getWho());
		String cause = safe(event.getWhatCause());
		String doing = safe(event.getWhileDoing());
		String entity = (event.getEntity() != null ? safe(event.getEntity().getName()) : "-");
		String home = (event.getHomeTown() != null ? safe(event.getHomeTown().getName()) : "-");
		return type + "|" + who + "|" + cause + "|" + doing + "|" + entity + "|" + home;
	}

	private static String safe(String value) {
		return (value == null ? "-" : value);
	}
}
