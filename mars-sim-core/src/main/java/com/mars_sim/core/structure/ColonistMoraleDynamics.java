/*
 * Mars Simulation Project
 * ColonistMoraleDynamics.java
 * @date 2026-02-25
 */
package com.mars_sim.core.structure;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mars_sim.core.person.CircadianClock;
import com.mars_sim.core.person.Person;
import com.mars_sim.core.person.ai.shift.ShiftManager;
import com.mars_sim.core.person.ai.shift.ShiftSlot.WorkStatus;
import com.mars_sim.core.person.ai.social.RelationshipUtil;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.Temporal;

/**
 * Simulates adaptive morale/cohesion dynamics for colonists.
 *
 * <p>The model ties productivity, mistake rates and retention pressure to:
 * workload pressure, sleep debt, habitat crowding, social compatibility and
 * leadership policy decisions.</p>
 */
public class ColonistMoraleDynamics implements Temporal, Serializable {

	private static final long serialVersionUID = 1L;

	private static final double UPDATE_INTERVAL = 1D;
	private static final double MORALE_SMOOTHING = .22D;
	private static final double DEFAULT_MORALE = .58D;
	private static final double DEFAULT_PRODUCTIVITY = 1D;
	private static final double DEFAULT_MISTAKE_RATE = 1D;
	private static final double DEFAULT_RETENTION_PRESSURE = 0D;

	private static final double MIN_MORALE = .08D;
	private static final double MAX_MORALE = .96D;
	private static final double MIN_PRODUCTIVITY = .7D;
	private static final double MAX_PRODUCTIVITY = 1.15D;
	private static final double MIN_MISTAKE_RATE = .65D;
	private static final double MAX_MISTAKE_RATE = 1.75D;

	private static final class MoraleState implements Serializable {
		private static final long serialVersionUID = 1L;

		private double morale = DEFAULT_MORALE;
		private double productivityModifier = DEFAULT_PRODUCTIVITY;
		private double mistakeRateModifier = DEFAULT_MISTAKE_RATE;
		private double retentionPressure = DEFAULT_RETENTION_PRESSURE;
	}

	private static final class PolicyEffect {
		private final double workloadPressure;
		private final double policyQuality;

		private PolicyEffect(double workloadPressure, double policyQuality) {
			this.workloadPressure = workloadPressure;
			this.policyQuality = policyQuality;
		}
	}

	private Settlement settlement;
	private long lastPulseId = -1L;
	private double elapsedSinceRefresh;
	private double averageMorale = DEFAULT_MORALE;
	private double settlementCohesion = DEFAULT_MORALE;

	private final Map<Integer, MoraleState> moraleByPerson = new HashMap<>();

	public ColonistMoraleDynamics(Settlement settlement) {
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

		elapsedSinceRefresh += pulse.getElapsed();
		if (elapsedSinceRefresh < UPDATE_INTERVAL) {
			return true;
		}
		elapsedSinceRefresh = 0D;

		refreshState();
		return true;
	}

	/**
	 * Gets an individual's morale score in the range [0..1].
	 */
	public synchronized double getMorale(Person person) {
		MoraleState state = getState(person);
		return (state != null ? state.morale : DEFAULT_MORALE);
	}

	/**
	 * Gets an individual's productivity modifier.
	 */
	public synchronized double getProductivityModifier(Person person) {
		MoraleState state = getState(person);
		return (state != null ? state.productivityModifier : DEFAULT_PRODUCTIVITY);
	}

	/**
	 * Gets an individual's mistake-rate modifier for accidents.
	 */
	public synchronized double getMistakeRateModifier(Person person) {
		MoraleState state = getState(person);
		return (state != null ? state.mistakeRateModifier : DEFAULT_MISTAKE_RATE);
	}

	/**
	 * Gets an individual's retention pressure in the range [0..1].
	 */
	public synchronized double getRetentionPressure(Person person) {
		MoraleState state = getState(person);
		return (state != null ? state.retentionPressure : DEFAULT_RETENTION_PRESSURE);
	}

	/**
	 * Gets settlement-wide average morale in the range [0..1].
	 */
	public synchronized double getSettlementAverageMorale() {
		return averageMorale;
	}

	/**
	 * Gets settlement-wide cohesion in the range [0..1].
	 */
	public synchronized double getSettlementCohesion() {
		return settlementCohesion;
	}

	private void refreshState() {
		Collection<Person> associated = settlement.getAllAssociatedPeople();
		if ((associated == null) || associated.isEmpty()) {
			moraleByPerson.clear();
			averageMorale = DEFAULT_MORALE;
			settlementCohesion = DEFAULT_MORALE;
			return;
		}

		List<Person> people = new ArrayList<>(associated);
		List<Person> leaders = collectLeaders(people);
		PolicyEffect policy = evaluatePolicy();
		double crowdingPressure = getCrowdingPressure();
		var incidents = settlement.getIncidentChainManager();
		double incidentMoralePenalty = incidents.getMoralePenalty();
		double incidentOperationalPressure = incidents.getOperationalPressure();

		Set<Integer> activeIds = new HashSet<>();
		double moraleTotal = 0D;
		double compatibilityTotal = 0D;
		double leadershipTotal = 0D;
		int activePopulation = 0;

		for (Person person : people) {
			if ((person == null) || person.isDeclaredDead()) {
				continue;
			}

			int personId = person.getIdentifier();
			activeIds.add(personId);
			activePopulation++;

			MoraleState state = moraleByPerson.computeIfAbsent(personId, id -> new MoraleState());

			double workloadPressure = getWorkloadPressure(person, policy.workloadPressure);
			workloadPressure = clamp(workloadPressure + (incidentOperationalPressure * .28D), 0D, 1D);
			double sleepDebt = getSleepDebt(person);
			double recreation = getRecreationFactor(person);
			double compatibility = getSocialCompatibility(person);
			double leadershipSupport = getLeadershipSupport(person, leaders);

			double targetMorale = clamp(getTargetMorale(workloadPressure, sleepDebt, crowdingPressure,
					compatibility, leadershipSupport, recreation, policy.policyQuality,
					incidentMoralePenalty), MIN_MORALE, MAX_MORALE);

			double morale = state.morale + ((targetMorale - state.morale) * MORALE_SMOOTHING);
			morale = clamp(morale, MIN_MORALE, MAX_MORALE);

			state.morale = morale;
			state.productivityModifier = clamp(getProductivityModifier(morale, compatibility),
					MIN_PRODUCTIVITY, MAX_PRODUCTIVITY);
			state.mistakeRateModifier = clamp(
					getMistakeModifier(morale, workloadPressure, sleepDebt, crowdingPressure, incidentOperationalPressure),
					MIN_MISTAKE_RATE, MAX_MISTAKE_RATE);
			state.retentionPressure = clamp(getRetentionPressure(morale, crowdingPressure, workloadPressure,
					sleepDebt, compatibility, leadershipSupport, policy.policyQuality,
					settlementCohesion, incidentMoralePenalty, incidentOperationalPressure), 0D, 1D);

			moraleTotal += morale;
			compatibilityTotal += compatibility;
			leadershipTotal += leadershipSupport;
		}

		moraleByPerson.keySet().removeIf(id -> !activeIds.contains(id));

		if (activePopulation > 0) {
			double avgMorale = moraleTotal / activePopulation;
			double avgCompatibility = compatibilityTotal / activePopulation;
			double avgLeadershipSupport = leadershipTotal / activePopulation;
			double cohesionTarget = clamp(
					((avgCompatibility * .72D) + (avgLeadershipSupport * .28D)) * (1D - (crowdingPressure * .4D)),
					0D, 1D);

			averageMorale += (avgMorale - averageMorale) * .2D;
			settlementCohesion += (cohesionTarget - settlementCohesion) * .2D;
		}
		else {
			averageMorale = DEFAULT_MORALE;
			settlementCohesion = DEFAULT_MORALE;
		}
	}

	private MoraleState getState(Person person) {
		if (person == null) {
			return null;
		}
		return moraleByPerson.get(person.getIdentifier());
	}

	private List<Person> collectLeaders(Collection<Person> people) {
		List<Person> leaders = new ArrayList<>();
		for (Person person : people) {
			if ((person == null) || person.isDeclaredDead()) {
				continue;
			}

			if ((person.getRole() != null)
					&& (person.getRole().getType() != null)
					&& person.getRole().getType().isLeadership()) {
				leaders.add(person);
			}
		}

		return leaders;
	}

	private PolicyEffect evaluatePolicy() {
		ShiftManager shiftManager = settlement.getShiftManager();
		if (shiftManager == null) {
			return new PolicyEffect(.2D, .6D);
		}

		double rotationPressure = clamp((4D - shiftManager.getRotationSols()) / 2D, 0D, 1D);
		double leavePressure = clamp((8D - shiftManager.getMaxOnLeave()) / 6D, 0D, 1D);
		double workloadPressure = clamp((rotationPressure * .55D) + (leavePressure * .45D), 0D, 1D);
		double policyQuality = clamp(1D - (workloadPressure * .75D), 0D, 1D);

		return new PolicyEffect(workloadPressure, policyQuality);
	}

	private double getCrowdingPressure() {
		int capacity = Math.max(1, settlement.getPopulationCapacity());
		int overCrowding = Math.max(0, settlement.getIndoorPeopleCount() - capacity);
		return clamp(overCrowding / (double) capacity, 0D, 1D);
	}

	private double getWorkloadPressure(Person person, double policyWorkloadPressure) {
		WorkStatus status = WorkStatus.ON_DUTY;
		if (person.getShiftSlot() != null) {
			status = person.getShiftSlot().getStatus();
		}

		double statusPressure = switch(status) {
			case ON_DUTY -> .9D;
			case ON_CALL -> .72D;
			case OFF_DUTY -> .35D;
			case ON_LEAVE -> .15D;
		};

		return clamp((statusPressure * .78D) + (policyWorkloadPressure * .22D), 0D, 1D);
	}

	private double getSleepDebt(Person person) {
		CircadianClock clock = person.getCircadianClock();
		if (clock == null) {
			return .35D;
		}

		double sleepMillisols = clock.getTodaySleepTime();
		return clamp((250D - sleepMillisols) / 230D, 0D, 1D);
	}

	private double getRecreationFactor(Person person) {
		CircadianClock clock = person.getCircadianClock();
		if (clock == null) {
			return 0D;
		}

		double exerciseMillisols = clock.getTodayExerciseTime();
		return clamp(exerciseMillisols / 35D, 0D, 1D);
	}

	private double getSocialCompatibility(Person person) {
		double myAverage = RelationshipUtil.getMyAverageOpinionOfThem(person);
		double averageOfMe = RelationshipUtil.getAverageOpinionOfMe(person);
		return clamp((myAverage + averageOfMe) / 200D, 0D, 1D);
	}

	private double getLeadershipSupport(Person person, List<Person> leaders) {
		if ((leaders == null) || leaders.isEmpty()) {
			return .55D;
		}

		double total = 0D;
		int count = 0;
		for (Person leader : leaders) {
			if ((leader == null) || leader.equals(person)) {
				continue;
			}
			total += RelationshipUtil.getOpinionOfPerson(person, leader) / 100D;
			count++;
		}

		if (count == 0) {
			return .7D;
		}

		return clamp(total / count, 0D, 1D);
	}

	private double getTargetMorale(double workloadPressure, double sleepDebt, double crowdingPressure,
			double compatibility, double leadershipSupport, double recreation, double policyQuality,
			double incidentMoralePenalty) {
		return .54D
				- (.24D * workloadPressure)
				- (.23D * sleepDebt)
				- (.17D * crowdingPressure)
				+ (.18D * compatibility)
				+ (.09D * leadershipSupport)
				+ (.11D * recreation)
				+ (.08D * policyQuality)
				- (.9D * incidentMoralePenalty);
	}

	private double getProductivityModifier(double morale, double compatibility) {
		return .74D + (.44D * morale) + (.08D * (compatibility - .5D));
	}

	private double getMistakeModifier(double morale, double workloadPressure, double sleepDebt,
			double crowdingPressure, double incidentOperationalPressure) {
		return 1.2D
				- (.5D * morale)
				+ (.2D * workloadPressure)
				+ (.18D * sleepDebt)
				+ (.08D * crowdingPressure)
				+ (.15D * incidentOperationalPressure);
	}

	private double getRetentionPressure(double morale, double crowdingPressure, double workloadPressure,
			double sleepDebt, double compatibility, double leadershipSupport, double policyQuality,
			double cohesion, double incidentMoralePenalty, double incidentOperationalPressure) {
		return .08D
				+ ((.62D - morale) * 1.15D)
				+ (.32D * crowdingPressure)
				+ (.14D * workloadPressure)
				+ (.14D * sleepDebt)
				- (.1D * compatibility)
				- (.1D * leadershipSupport)
				- (.1D * policyQuality)
				- (.08D * cohesion)
				+ (.4D * incidentMoralePenalty)
				+ (.12D * incidentOperationalPressure);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
