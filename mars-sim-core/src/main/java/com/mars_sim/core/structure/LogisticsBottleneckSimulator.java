/*
 * Mars Simulation Project
 * LogisticsBottleneckSimulator.java
 * @date 2026-02-25
 */
package com.mars_sim.core.structure;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;

import com.mars_sim.core.equipment.EquipmentOwner;
import com.mars_sim.core.person.Person;
import com.mars_sim.core.person.ai.SkillType;
import com.mars_sim.core.resource.MaintenanceScope;
import com.mars_sim.core.robot.Robot;
import com.mars_sim.core.robot.RobotType;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.Temporal;
import com.mars_sim.core.tool.RandomUtil;

/**
 * Simulates logistics bottlenecks around maintenance and construction queues.
 *
 * <p>This models three constraints explicitly:
 * <ul>
 * <li>Technician-hour contention for work progress.</li>
 * <li>Part lead-times for unavailable spares.</li>
 * <li>Transport dispatch pacing/capacity for construction material movement.</li>
 * </ul>
 */
public class LogisticsBottleneckSimulator implements Temporal, Serializable {

	private static final long serialVersionUID = 1L;

	public enum WorkType {
		MAINTENANCE,
		CONSTRUCTION
	}

	private static final class QueueState implements Serializable {
		private static final long serialVersionUID = 1L;

		private double backlog;
		private long lastPulseTouched;
	}

	private static final class SupplyOrder implements Serializable {
		private static final long serialVersionUID = 1L;

		private final WorkType workType;
		private final int resourceId;
		private final boolean item;
		private double quantity;
		private double leadTimeRemaining;

		private SupplyOrder(WorkType workType, int resourceId, boolean item, double quantity, double leadTimeRemaining) {
			this.workType = workType;
			this.resourceId = resourceId;
			this.item = item;
			this.quantity = quantity;
			this.leadTimeRemaining = leadTimeRemaining;
		}
	}

	private static final double MIN_BACKLOG = .001D;
	private static final long STALE_PULSES = 1_000L;

	private Settlement settlement;

	private long lastPulseId = -1L;
	private double currentTimeMillisols;
	private double availableMaintenanceHours;
	private double availableConstructionHours;
	private double availableTransportCapacity;

	private int maintenanceTechs;
	private int constructionTechs;

	private final Map<String, QueueState> queues = new HashMap<>();
	private final Map<String, SupplyOrder> supplyOrders = new HashMap<>();
	private final Map<String, Double> nextTransportDispatch = new HashMap<>();

	public LogisticsBottleneckSimulator(Settlement settlement) {
		this.settlement = settlement;
	}

	@Override
	public synchronized boolean timePassing(ClockPulse pulse) {
		long pulseId = pulse.getId();
		if (pulseId == lastPulseId) {
			return true;
		}
		lastPulseId = pulseId;
		currentTimeMillisols = pulse.getMarsTime().getTotalMillisols();

		refreshTechnicianBudgets(pulse.getElapsed());
		processSupplyOrders(pulse.getElapsed());
		pruneQueueState();
		return true;
	}

	private void refreshTechnicianBudgets(double elapsed) {
		maintenanceTechs = countMaintenanceTechnicians();
		constructionTechs = countConstructionTechnicians();

		double maintenancePressure = getQueueBacklog(WorkType.MAINTENANCE);
		double constructionPressure = getQueueBacklog(WorkType.CONSTRUCTION);
		double totalPressure = maintenancePressure + constructionPressure;

		double maintenanceShare = .5D;
		if (totalPressure > 0D) {
			maintenanceShare = maintenancePressure / totalPressure;
		}
		maintenanceShare = Math.max(.35D, Math.min(.75D, maintenanceShare));

		double effectiveTechs = Math.max(1D, maintenanceTechs + constructionTechs);
		double totalBudget = elapsed * (.6D + .35D * effectiveTechs);

		availableMaintenanceHours = totalBudget * maintenanceShare;
		availableConstructionHours = totalBudget - availableMaintenanceHours;

		if (maintenanceTechs <= 0) {
			availableMaintenanceHours *= .15D;
		}
		if (constructionTechs <= 0) {
			availableConstructionHours *= .15D;
		}

		var incidents = settlement.getIncidentChainManager();
		double maintEfficiency = incidents.getMaintenanceEfficiencyModifier();
		double opsPressure = incidents.getOperationalPressure();
		availableMaintenanceHours *= maintEfficiency;
		availableConstructionHours *= (.85D + (.15D * maintEfficiency));

		double transporters = countTransportCapacityUnits();
		availableTransportCapacity = elapsed * (5D + (3D * transporters));
		availableTransportCapacity *= Math.max(.65D, 1D - (opsPressure * .25D));
	}

	private int countMaintenanceTechnicians() {
		int count = 0;
		for (Person p : settlement.getAllAssociatedPeople()) {
			if (!p.isDeclaredDead()
					&& (p.getSkillManager().getEffectiveSkillLevel(SkillType.MECHANICS) > 0)) {
				count++;
			}
		}

		for (Robot r : settlement.getAllAssociatedRobots()) {
			switch (r.getRobotType()) {
				case REPAIRBOT -> count += 2;
				case DELIVERYBOT -> count += 1;
				default -> {
					// ignore
				}
			}
		}
		return count;
	}

	private int countConstructionTechnicians() {
		int count = 0;
		for (Person p : settlement.getAllAssociatedPeople()) {
			if (!p.isDeclaredDead()
					&& (p.getSkillManager().getEffectiveSkillLevel(SkillType.CONSTRUCTION) > 0)) {
				count++;
			}
		}

		for (Robot r : settlement.getAllAssociatedRobots()) {
			switch (r.getRobotType()) {
				case CONSTRUCTIONBOT -> count += 2;
				case DELIVERYBOT -> count += 1;
				default -> {
					// ignore
				}
			}
		}
		return count;
	}

	private double countTransportCapacityUnits() {
		double units = 0D;
		for (Robot r : settlement.getAllAssociatedRobots()) {
			if (RobotType.DELIVERYBOT == r.getRobotType()) {
				units += 1D;
			}
		}
		units += settlement.getParkedGaragedVehicles().size() * .4D;
		return Math.max(1D, units);
	}

	public synchronized double claimTechnicianHours(WorkType type, String queueId, double requested) {
		if ((requested <= 0D) || (queueId == null)) {
			return 0D;
		}

		QueueState queue = getQueue(type, queueId);
		queue.backlog += requested;
		queue.lastPulseTouched = lastPulseId;

		double granted;
		if (type == WorkType.MAINTENANCE) {
			granted = Math.min(requested, availableMaintenanceHours);
			availableMaintenanceHours -= granted;
		}
		else {
			granted = Math.min(requested, availableConstructionHours);
			availableConstructionHours -= granted;
		}

		queue.backlog = Math.max(0D, queue.backlog - granted);
		return granted;
	}

	public synchronized boolean ensurePartsAvailable(WorkType type, String queueId, EquipmentOwner partStore,
			Map<MaintenanceScope, Integer> requiredParts) {
		if ((requiredParts == null) || requiredParts.isEmpty()) {
			return true;
		}

		QueueState queue = getQueue(type, queueId);
		queue.lastPulseTouched = lastPulseId;

		boolean ready = true;
		for (Entry<MaintenanceScope, Integer> e : requiredParts.entrySet()) {
			MaintenanceScope scope = e.getKey();
			int required = e.getValue();
			if ((scope == null) || (scope.getPart() == null) || (required <= 0)) {
				continue;
			}

			int id = scope.getPart().getID();
			int available = (partStore != null ? partStore.getItemResourceStored(id) : settlement.getItemResourceStored(id));
			int shortfall = required - available;
			if (shortfall > 0) {
				ready = false;
				queueItemLeadTime(type, queueId, id, shortfall);
			}
		}

		if (!ready) {
			queue.backlog += .5D;
		}
		return ready;
	}

	public synchronized void queueItemLeadTime(WorkType type, String queueId, int itemResource, int shortfall) {
		if ((queueId == null) || (shortfall <= 0)) {
			return;
		}

		String key = "I|" + type + "|" + queueId + "|" + itemResource;
		SupplyOrder existing = supplyOrders.get(key);
		if (existing == null) {
			double delay = computeLeadTime(type, shortfall, true);
			supplyOrders.put(key, new SupplyOrder(type, itemResource, true, shortfall, delay));
		}
		else {
			existing.quantity = Math.max(existing.quantity, shortfall);
		}
	}

	public synchronized void queueAmountLeadTime(WorkType type, String queueId, int amountResource, double shortfallKg) {
		if ((queueId == null) || (shortfallKg <= 0D)) {
			return;
		}

		String key = "A|" + type + "|" + queueId + "|" + amountResource;
		SupplyOrder existing = supplyOrders.get(key);
		if (existing == null) {
			double delay = computeLeadTime(type, shortfallKg, false);
			supplyOrders.put(key, new SupplyOrder(type, amountResource, false, shortfallKg, delay));
		}
		else {
			existing.quantity = Math.max(existing.quantity, shortfallKg);
		}
	}

	private double computeLeadTime(WorkType type, double shortage, boolean item) {
		double queuePressure = 1D + (getQueueBacklog(type) / 40D);
		double orderPressure = 1D + (countOrders(type) * .08D);
		double shortageScale;
		if (item) {
			shortageScale = 1D + Math.min(2D, shortage / 8D);
		}
		else {
			shortageScale = 1D + Math.min(2D, shortage / 300D);
		}

		double baseDelay;
		if (item) {
			baseDelay = RandomUtil.getRandomDouble(6D, 35D);
		}
		else {
			baseDelay = RandomUtil.getRandomDouble(10D, 45D);
		}

		return baseDelay * queuePressure * orderPressure * shortageScale;
	}

	public synchronized boolean canDispatchTransport(String queueId) {
		if (queueId == null) {
			return false;
		}

		double nextReady = nextTransportDispatch.getOrDefault(queueId, 0D);
		if (currentTimeMillisols < nextReady) {
			return false;
		}

		double pressure = 1D + (getQueueBacklog(WorkType.CONSTRUCTION, queueId) / 30D);
		double dispatchDelay = RandomUtil.getRandomDouble(1.5D, 7.5D) * pressure;
		nextTransportDispatch.put(queueId, currentTimeMillisols + dispatchDelay);
		getQueue(WorkType.CONSTRUCTION, queueId).lastPulseTouched = lastPulseId;
		return true;
	}

	public synchronized double claimTransportCapacity(String queueId, double requestedUnits) {
		if ((queueId == null) || (requestedUnits <= 0D)) {
			return 0D;
		}

		double granted = Math.min(requestedUnits, availableTransportCapacity);
		availableTransportCapacity -= granted;

		if (granted < requestedUnits) {
			double shortage = requestedUnits - granted;
			QueueState queue = getQueue(WorkType.CONSTRUCTION, queueId);
			queue.backlog += shortage * .1D;
			queue.lastPulseTouched = lastPulseId;
		}

		return granted;
	}

	private QueueState getQueue(WorkType type, String queueId) {
		String key = type + "|" + queueId;
		return queues.computeIfAbsent(key, k -> new QueueState());
	}

	private double getQueueBacklog(WorkType type) {
		double total = 0D;
		String prefix = type + "|";
		for (Entry<String, QueueState> e : queues.entrySet()) {
			if (e.getKey().startsWith(prefix)) {
				total += e.getValue().backlog;
			}
		}
		return total;
	}

	private double getQueueBacklog(WorkType type, String queueId) {
		QueueState queue = queues.get(type + "|" + queueId);
		return (queue == null ? 0D : queue.backlog);
	}

	private int countOrders(WorkType type) {
		int result = 0;
		for (SupplyOrder order : supplyOrders.values()) {
			if (order.workType == type) {
				result++;
			}
		}
		return result;
	}

	private void processSupplyOrders(double elapsed) {
		Iterator<Entry<String, SupplyOrder>> it = supplyOrders.entrySet().iterator();
		while (it.hasNext()) {
			Entry<String, SupplyOrder> e = it.next();
			SupplyOrder order = e.getValue();
			order.leadTimeRemaining -= elapsed;
			if (order.leadTimeRemaining > 0D) {
				continue;
			}

			if (order.item) {
				int quantity = (int) Math.ceil(order.quantity);
				int excess = settlement.storeItemResource(order.resourceId, quantity);
				if (excess > 0) {
					order.quantity = excess;
					order.leadTimeRemaining = RandomUtil.getRandomDouble(2D, 8D);
				}
				else {
					it.remove();
				}
			}
			else {
				double excess = settlement.storeAmountResource(order.resourceId, order.quantity);
				if (excess > MIN_BACKLOG) {
					order.quantity = excess;
					order.leadTimeRemaining = RandomUtil.getRandomDouble(2D, 8D);
				}
				else {
					it.remove();
				}
			}
		}
	}

	private void pruneQueueState() {
		Iterator<Entry<String, QueueState>> it = queues.entrySet().iterator();
		while (it.hasNext()) {
			QueueState state = it.next().getValue();
			long staleBy = lastPulseId - state.lastPulseTouched;
			if ((state.backlog <= MIN_BACKLOG) && (staleBy > STALE_PULSES)) {
				it.remove();
			}
		}
	}

	/**
	 * Gets total queued backlog in millisols-equivalent for a work type.
	 */
	public synchronized double getTotalBacklog(WorkType type) {
		return getQueueBacklog(type);
	}

	/**
	 * Gets total active part/resource orders in lead-time queue.
	 */
	public synchronized int getPendingOrderCount() {
		return supplyOrders.size();
	}
}
