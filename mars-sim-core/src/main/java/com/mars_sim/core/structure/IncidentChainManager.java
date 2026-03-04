/*
 * Mars Simulation Project
 * IncidentChainManager.java
 * @date 2026-02-25
 */
package com.mars_sim.core.structure;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.mars_sim.core.environment.DustStorm;
import com.mars_sim.core.environment.DustStormType;
import com.mars_sim.core.replay.SimulationReplayManager;
import com.mars_sim.core.structure.LogisticsBottleneckSimulator.WorkType;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.Temporal;
import com.mars_sim.core.tool.RandomUtil;

/**
 * Simulates cascading incident chains (rather than isolated single incidents).
 *
 * <p>Typical cascade: dust storm -> power deficit -> morale drop -> repair delays.
 * Includes intervention choices with explicit tradeoffs.</p>
 */
public class IncidentChainManager implements Temporal, Serializable {

	private static final long serialVersionUID = 1L;

	private static final double UPDATE_INTERVAL = 1D;
	private static final int MAX_ACTIVE_CHAINS = 2;

	private static final double DEFAULT_PRODUCTIVITY = 1D;
	private static final double DEFAULT_ACCIDENT = 1D;
	private static final double DEFAULT_MAINT_EFFICIENCY = 1D;

	public enum ChainStage {
		ALERT("Alert"),
		POWER_DEFICIT("Power Deficit"),
		MORALE_DROP("Morale Drop"),
		REPAIR_DELAYS("Repair Delays"),
		STABILIZING("Stabilizing");

		private final String name;

		private ChainStage(String name) {
			this.name = name;
		}

		public String getName() {
			return name;
		}
	}

	public enum InterventionType {
		LOAD_SHEDDING("Load Shedding",
				"Reduces power strain quickly, but comfort and productivity dip."),
		CREW_RECOVERY("Crew Recovery",
				"Lifts morale and mistake risk, but slows maintenance throughput."),
		MAINTENANCE_SURGE("Maintenance Surge",
				"Accelerates repairs, but raises accident risk and operations strain.");

		private final String name;
		private final String tradeoff;

		private InterventionType(String name, String tradeoff) {
			this.name = name;
			this.tradeoff = tradeoff;
		}

		public String getName() {
			return name;
		}

		public String getTradeoff() {
			return tradeoff;
		}
	}

	private static final class ActiveChain implements Serializable {
		private static final long serialVersionUID = 1L;

		private int id;
		private ChainStage stage = ChainStage.ALERT;
		private double severity;
		private double ageMillisols;
		private double stageProgress;
		private int interventionCount;
		private InterventionType activeIntervention;
		private double interventionRemaining;
	}

	private Settlement settlement;
	private long lastPulseId = -1L;
	private double elapsedAccumulator;
	private int nextChainId = 1;

	private final List<ActiveChain> activeChains = new ArrayList<>();

	private double productivityModifier = DEFAULT_PRODUCTIVITY;
	private double accidentModifier = DEFAULT_ACCIDENT;
	private double maintenanceEfficiencyModifier = DEFAULT_MAINT_EFFICIENCY;
	private double moralePenalty;
	private double operationalPressure;

	public IncidentChainManager(Settlement settlement) {
		this.settlement = settlement;
	}

	@Override
	public synchronized boolean timePassing(ClockPulse pulse) {
		if (settlement == null) {
			return false;
		}

		long pulseId = pulse.getId();
		if (pulseId == lastPulseId) {
			return true;
		}
		lastPulseId = pulseId;

		elapsedAccumulator += pulse.getElapsed();
		if (elapsedAccumulator < UPDATE_INTERVAL) {
			return true;
		}

		double elapsed = elapsedAccumulator;
		elapsedAccumulator = 0D;

		maybeStartChain(elapsed);
		updateActiveChains(elapsed);
		rebuildModifiers();
		return true;
	}

	private void maybeStartChain(double elapsed) {
		if (activeChains.size() >= MAX_ACTIVE_CHAINS) {
			return;
		}

		double triggerScore = computeTriggerScore();
		if (triggerScore < .45D) {
			return;
		}

		double chance = Math.max(0D, (triggerScore - .35D) * .85D * elapsed);
		if ((triggerScore > .88D) || RandomUtil.lessThanRandPercent(chance)) {
			ActiveChain chain = new ActiveChain();
			chain.id = nextChainId++;
			chain.severity = clamp(.2D + (triggerScore * .7D), .2D, 1D);
			activeChains.add(chain);
		}
	}

	private void updateActiveChains(double elapsed) {
		if (activeChains.isEmpty()) {
			return;
		}

		double triggerScore = computeTriggerScore();
		Iterator<ActiveChain> it = activeChains.iterator();
		while (it.hasNext()) {
			ActiveChain chain = it.next();
			chain.ageMillisols += elapsed;

			double relief = updateIntervention(chain, elapsed);
			double stagePressure = getStagePressure(chain.stage);
			double netPressure = clamp((triggerScore * .7D) + (stagePressure * .3D), 0D, 1D);

			double change;
			if (chain.stage == ChainStage.STABILIZING) {
				change = -(.0009D + (relief * .0005D)) * elapsed;
			}
			else {
				change = ((netPressure * .0009D) - (.00032D + (relief * .00072D))) * elapsed;
			}
			chain.severity = clamp(chain.severity + change, .04D, 1D);

			chain.stageProgress += (1D + (netPressure * .8D) - (relief * .7D)) * elapsed;
			progressStage(chain);

			boolean resolve = (chain.stage == ChainStage.STABILIZING)
					&& (chain.severity <= .08D)
					&& (chain.stageProgress > 180D);
			if (resolve) {
				it.remove();
			}
		}
	}

	private void progressStage(ActiveChain chain) {
		double threshold;
		switch (chain.stage) {
			case ALERT -> threshold = 650D - (chain.severity * 180D);
			case POWER_DEFICIT -> threshold = 850D - (chain.severity * 220D);
			case MORALE_DROP -> threshold = 980D - (chain.severity * 250D);
			case REPAIR_DELAYS -> threshold = Double.MAX_VALUE;
			case STABILIZING -> threshold = Double.MAX_VALUE;
			default -> threshold = Double.MAX_VALUE;
		}

		if ((chain.stage == ChainStage.REPAIR_DELAYS)
				&& (chain.severity < .28D)
				&& (chain.stageProgress > 420D)) {
			chain.stage = ChainStage.STABILIZING;
			chain.stageProgress = 0D;
			return;
		}

		if ((chain.stage != ChainStage.STABILIZING)
				&& (chain.severity < .12D)
				&& (chain.stageProgress > 300D)) {
			chain.stage = ChainStage.STABILIZING;
			chain.stageProgress = 0D;
			return;
		}

		if (chain.stageProgress < threshold) {
			return;
		}

		switch (chain.stage) {
			case ALERT -> chain.stage = ChainStage.POWER_DEFICIT;
			case POWER_DEFICIT -> chain.stage = ChainStage.MORALE_DROP;
			case MORALE_DROP -> chain.stage = ChainStage.REPAIR_DELAYS;
			case REPAIR_DELAYS, STABILIZING -> {
				// no-op
			}
		}
		chain.stageProgress = 0D;
	}

	private double updateIntervention(ActiveChain chain, double elapsed) {
		if (chain.activeIntervention == null) {
			return 0D;
		}

		chain.interventionRemaining -= elapsed;
		if (chain.interventionRemaining <= 0D) {
			chain.activeIntervention = null;
			chain.interventionRemaining = 0D;
			return 0D;
		}

		return switch (chain.activeIntervention) {
			case LOAD_SHEDDING -> .32D;
			case CREW_RECOVERY -> .22D;
			case MAINTENANCE_SURGE -> .26D;
		};
	}

	private void rebuildModifiers() {
		double productivity = DEFAULT_PRODUCTIVITY;
		double accidents = DEFAULT_ACCIDENT;
		double maintenance = DEFAULT_MAINT_EFFICIENCY;
		double morale = 0D;
		double operations = 0D;

		for (ActiveChain chain : activeChains) {
			double impact = chain.severity * getStageImpact(chain.stage);
			productivity *= clamp(1D - (impact * .12D), .72D, 1D);
			accidents *= (1D + (impact * .2D));
			maintenance *= clamp(1D - (impact * .22D), .62D, 1D);
			morale += (impact * .15D);
			operations += (impact * .75D);

			if (chain.activeIntervention != null) {
				switch (chain.activeIntervention) {
					case LOAD_SHEDDING -> {
						productivity *= .965D;
						morale += .025D;
					}
					case CREW_RECOVERY -> {
						maintenance *= .92D;
						morale -= .03D;
						accidents *= .97D;
					}
					case MAINTENANCE_SURGE -> {
						maintenance *= 1.16D;
						accidents *= 1.1D;
						operations += .08D;
						morale += .015D;
					}
				}
			}
		}

		productivityModifier = clamp(productivity, .65D, 1D);
		accidentModifier = clamp(accidents, .85D, 2.2D);
		maintenanceEfficiencyModifier = clamp(maintenance, .55D, 1.35D);
		moralePenalty = clamp(morale, 0D, .35D);
		operationalPressure = clamp(operations, 0D, 1D);
	}

	private double computeTriggerScore() {
		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double powerDeficit = Math.max(0D, (required - generated) / required);

		double morale = settlement.getColonistMoraleDynamics().getSettlementAverageMorale();
		double moraleRisk = Math.max(0D, (.58D - morale) / .58D);

		double maintenanceBacklog = settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE);
		double backlogRisk = clamp(maintenanceBacklog / 45D, 0D, 1D);

		double dustPressure = getDustPressure(settlement.getDustStorm());

		double score = (dustPressure * .45D)
				+ (powerDeficit * .3D)
				+ (moraleRisk * .15D)
				+ (backlogRisk * .1D);

		if ((dustPressure <= 0D) && (powerDeficit < .18D) && (backlogRisk < .45D)) {
			score *= .65D;
		}

		return clamp(score, 0D, 1D);
	}

	private static double getDustPressure(DustStorm storm) {
		if (storm == null) {
			return 0D;
		}

		DustStormType type = storm.getType();
		return switch (type) {
			case DUST_DEVIL -> .2D;
			case LOCAL -> .35D;
			case REGIONAL -> .55D;
			case PLANET_ENCIRCLING -> .8D;
		};
	}

	private static double getStagePressure(ChainStage stage) {
		return switch (stage) {
			case ALERT -> .35D;
			case POWER_DEFICIT -> .62D;
			case MORALE_DROP -> .74D;
			case REPAIR_DELAYS -> .88D;
			case STABILIZING -> .2D;
		};
	}

	private static double getStageImpact(ChainStage stage) {
		return switch (stage) {
			case ALERT -> .35D;
			case POWER_DEFICIT -> .55D;
			case MORALE_DROP -> .75D;
			case REPAIR_DELAYS -> 1D;
			case STABILIZING -> .4D;
		};
	}

	public synchronized String applyIntervention(InterventionType intervention) {
		if (activeChains.isEmpty()) {
			return "No active incident chain to respond to.";
		}
		if (intervention == null) {
			return "No intervention selected.";
		}

		ActiveChain target = null;
		for (ActiveChain chain : activeChains) {
			if ((target == null) || (chain.severity > target.severity)) {
				target = chain;
			}
		}

		if (target == null) {
			return "No active incident chain to respond to.";
		}

		SimulationReplayManager.instance().recordDecision(
				"IncidentChainManager",
				"applyIntervention",
				"settlement=" + settlement.getIdentifier() + ",chain=" + target.id
						+ ",intervention=" + intervention.name());

		target.activeIntervention = intervention;
		target.interventionRemaining = getInterventionDuration(intervention);
		target.interventionCount++;
		target.severity = clamp(target.severity - getImmediateRelief(intervention), .05D, 1D);
		target.stageProgress = Math.max(0D, target.stageProgress - 120D);
		rebuildModifiers();

		return "Applied " + intervention.getName() + " to chain #" + target.id
				+ ". Tradeoff: " + intervention.getTradeoff();
	}

	private static double getInterventionDuration(InterventionType intervention) {
		return switch (intervention) {
			case LOAD_SHEDDING -> 600D;
			case CREW_RECOVERY -> 850D;
			case MAINTENANCE_SURGE -> 700D;
		};
	}

	private static double getImmediateRelief(InterventionType intervention) {
		return switch (intervention) {
			case LOAD_SHEDDING -> .08D;
			case CREW_RECOVERY -> .05D;
			case MAINTENANCE_SURGE -> .06D;
		};
	}

	public synchronized int getActiveChainCount() {
		return activeChains.size();
	}

	public synchronized double getAverageSeverity() {
		if (activeChains.isEmpty()) {
			return 0D;
		}

		double total = 0D;
		for (ActiveChain chain : activeChains) {
			total += chain.severity;
		}
		return clamp(total / activeChains.size(), 0D, 1D);
	}

	public synchronized double getProductivityModifier() {
		return productivityModifier;
	}

	public synchronized double getAccidentModifier() {
		return accidentModifier;
	}

	public synchronized double getMaintenanceEfficiencyModifier() {
		return maintenanceEfficiencyModifier;
	}

	public synchronized double getMoralePenalty() {
		return moralePenalty;
	}

	public synchronized double getOperationalPressure() {
		return operationalPressure;
	}

	public synchronized List<String> getActiveChainSummaries() {
		List<String> result = new ArrayList<>();
		for (ActiveChain chain : activeChains) {
			String response = "none";
			if (chain.activeIntervention != null) {
				double solsLeft = chain.interventionRemaining / 1000D;
				response = chain.activeIntervention.getName() + " (" + round1(solsLeft) + " sols left)";
			}

			String summary = "Chain #" + chain.id
					+ " | " + chain.stage.getName()
					+ " | severity " + roundPercent(chain.severity)
					+ " | age " + round1(chain.ageMillisols / 1000D) + " sols"
					+ " | interventions " + chain.interventionCount
					+ " | response " + response;
			result.add(summary);
		}
		return result;
	}

	private static String roundPercent(double ratio) {
		return round1(ratio * 100D) + "%";
	}

	private static String round1(double value) {
		return Double.toString(Math.round(value * 10D) / 10D);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
