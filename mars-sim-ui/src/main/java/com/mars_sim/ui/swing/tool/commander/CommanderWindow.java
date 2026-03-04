/*
 * Mars Simulation Project
 * CommanderWindow.java
 * @date 2025-08-12
 * @author Manny Kung
 */
package com.mars_sim.ui.swing.tool.commander;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.ComboBoxModel;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;

import com.mars_sim.core.EntityEvent;
import com.mars_sim.core.EntityEventType;
import com.mars_sim.core.EntityListener;
import com.mars_sim.core.GameManager;
import com.mars_sim.core.GameManager.GameMode;
import com.mars_sim.core.UnitManager;
import com.mars_sim.core.building.Building;
import com.mars_sim.core.building.BuildingManager;
import com.mars_sim.core.building.function.FunctionType;
import com.mars_sim.core.building.function.farming.Farming;
import com.mars_sim.core.data.RatingScore;
import com.mars_sim.core.logging.SimLogger;
import com.mars_sim.core.moon.Colony;
import com.mars_sim.core.moon.Zone;
import com.mars_sim.core.person.Person;
import com.mars_sim.core.person.ai.mission.MissionType;
import com.mars_sim.core.person.ai.task.util.BasicTaskJob;
import com.mars_sim.core.person.ai.task.util.MetaTaskUtil;
import com.mars_sim.core.person.ai.task.util.PendingTask;
import com.mars_sim.core.person.ai.task.util.TaskFactory;
import com.mars_sim.core.interplanetary.transport.Transportable;
import com.mars_sim.core.interplanetary.transport.TransitState;
import com.mars_sim.core.interplanetary.transport.resupply.Resupply;
import com.mars_sim.core.equipment.EVASuit;
import com.mars_sim.core.equipment.Equipment;
import com.mars_sim.core.goods.CreditManager;
import com.mars_sim.core.resource.ResourceUtil;
import com.mars_sim.core.structure.IncidentChainManager.InterventionType;
import com.mars_sim.core.structure.LogisticsBottleneckSimulator.WorkType;
import com.mars_sim.core.structure.OverrideType;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.Msg;
import com.mars_sim.ui.swing.ContentPanel;
import com.mars_sim.ui.swing.JComboBoxMW;
import com.mars_sim.ui.swing.MarsPanelBorder;
import com.mars_sim.ui.swing.StyleManager;
import com.mars_sim.ui.swing.UIContext;
import com.mars_sim.ui.swing.tool.SmartScroller;
import com.mars_sim.ui.swing.tool.monitor.MonitorWindow;
import com.mars_sim.ui.swing.tool.resupply.ResupplyWindow;
import com.mars_sim.ui.swing.tool.settlement.SettlementWindow;
import com.mars_sim.ui.swing.utils.AttributePanel;
import com.mars_sim.ui.swing.utils.KeyboardNavigationUtil;

import net.miginfocom.swing.MigLayout;


/**
 * Window for the Commander Dashboard.
 */
@SuppressWarnings("serial")
public class CommanderWindow extends ContentPanel {

	/** default logger. */
	private static SimLogger logger = SimLogger.getLogger(CommanderWindow.class.getName());

	public static final String NAME = "dashboard";
	public static final String ICON = "dashboard";
    public static final String TITLE = "Command Dashboard";

	private static final String DIPLOMATIC_TAB = "Diplomacy";
	private static final String BRIEFING_TAB = "Briefing";
	private static final String OBJECTIVE_TAB = "Objective";
	private static final String DRILL_TAB = "Drills";
	private static final String INCIDENT_TAB = "Incidents";
	private static final String WHAT_IF_TAB = "What-If";
	private static final String TREND_TAB = "Trend Radar";
	private static final String RUNWAY_TAB = "Supply Runway";
	private static final String CONTINGENCY_TAB = "Contingencies";
	private static final String RISK_TAB = "Risk Board";
	private static final String OPPORTUNITY_TAB = "Opportunity Board";
	private static final String TIMELINE_TAB = "Signal Timeline";
	private static final String TRAINING_TAB = "Transit Training";
	private static final String EVA_PLANNER_TAB = "EVA Planner";
	private static final String CONTRACT_TAB = "Trade Contracts";

	private static final String AGRICULTURE_TAB = "Agriculture";
	private static final String COMPUTING_TAB = "Computing";
	private static final String ENGINEERING_TAB = "Engineering";
	private static final String LOGISTIC_TAB = "Logistic";
	private static final String MISSION_TAB = " Mission";
	private static final String RESOURCE_TAB = "Resource";
	private static final String SAFETY_TAB = "Safety";
	private static final String SCIENCE_TAB = "Science";

	private static final String CAN_INITIATE = "Can initiate Trading Mission";
	private static final String CANNOT_INITIATE = "Cannot initiate Trading Mission";
	private static final String ACCEPT = "Accept Trading initiated by other settlements";
	private static final String ACCEPT_NO = "Accept NO Trading initiated by other settlements";
	private static final String SEE_RIGHT = ".    -->";

	private static final String HTML = "<html>";
	private static final String END_HTML = "</html>";
	private static final String BR = "<br>";
	private static final String COLON = ": ";
	private static final String SM = " SM";
	private static final int BRIEFING_ACTION_COUNT = 3;
	private static final int POWER_CRITICAL_PRIORITY = 55;
	private static final int POWER_ATTENTION_PRIORITY = 30;
	private static final int POWER_PREP_PRIORITY = 15;
	private static final int OXYGEN_CRITICAL_PRIORITY = 50;
	private static final int OXYGEN_ATTENTION_PRIORITY = 26;
	private static final int OXYGEN_PREP_PRIORITY = 12;
	private static final int FOOD_CRITICAL_PRIORITY = 48;
	private static final int FOOD_ATTENTION_PRIORITY = 24;
	private static final int FOOD_PREP_PRIORITY = 10;
	private static final int REPAIR_CRITICAL_PRIORITY = 45;
	private static final int REPAIR_ATTENTION_PRIORITY = 22;
	private static final int REPAIR_PREP_PRIORITY = 10;
	private static final int MORALE_CRITICAL_PRIORITY = 50;
	private static final int MORALE_ATTENTION_PRIORITY = 26;
	private static final int MORALE_PREP_PRIORITY = 12;
	private static final int INCIDENT_CRITICAL_PRIORITY = 52;
	private static final int INCIDENT_ATTENTION_PRIORITY = 28;
	private static final int INCIDENT_PREP_PRIORITY = 12;
	private static final int WHAT_IF_MIN_SOLS = 3;
	private static final int WHAT_IF_MAX_SOLS = 10;
	private static final double CONTINGENCY_COOLDOWN_MSOL = 250D;
	private static final int SIGNAL_TIMELINE_MAX_ENTRIES = 80;
	private static final int TRAINING_DEFAULT_SHARE = 20;
	private static final int EVA_WINDOW_MAX_ROWS = 20;
	@SuppressWarnings("unused")
	private static final int TRADE_CONTRACT_MAX_ROWS = 32;
	private static final int TRADE_CONTRACT_MAX_LOG_ENTRIES = 120;
	private static final double TRADE_CONTRACT_MIN_RELIABILITY = .05D;
	private static final double TRADE_CONTRACT_MAX_RELIABILITY = .99D;
	private static final long BACKGROUND_DASHBOARD_REFRESH_MS = 4000L;
	private static final String FIRST_OPEN_PREFIX = "[UI-FIRST-OPEN] ";
	
	private JTabbedPane tabPane;
	/** Person Combo box */	
	private JComboBoxMW<Person> personBox;
	/** Settlement Combo box */
	private JComboBox<Settlement> settlementBox;
	/** Settlement Combo box */
	private JComboBox<Building> buildingBox;	
	
	private ListModel listModel;
	private JList<PendingTask> list;
	private JTextArea logBookTA;

	private JPanel policyMainPanel;
	private JPanel tradingPartnersPanel;
	private JPanel resourcePanelHost;
	
	private JScrollPane listScrollPanel;

	private JRadioButton missionTradeAllowInitiateRB;
	private JRadioButton missionTradeBlockInitiateRB;
	private JRadioButton missionTradeRejectAllRB;
	private JRadioButton missionTradeAcceptRB;
	private boolean missionTradingPartnersDirty = true;
	private boolean missionTradingPartnersFirstOpenLogged;
	private boolean resourcePanelInitialized;

	private JButton prefButton;
	
	private JTextField waterLimitTextField;
	
	private JLabel clevelLabel;
	private JLabel iceProbLabel;
	private JLabel regolithProbLabel;
	private JLabel briefingSummaryLabel;
	private JLabel objectiveSummaryLabel;
	private JLabel objectiveStatusLabel;
	private JLabel objectiveTitleLabel;
	private JLabel objectiveDetailLabel;
	private JLabel drillSummaryLabel;
	private JLabel drillScoreLabel;
	private JLabel drillVerdictLabel;
	private JLabel trendSummaryLabel;
	private JLabel trendPowerLabel;
	private JLabel trendOxygenLabel;
	private JLabel trendFoodLabel;
	private JLabel trendMoraleLabel;
	private JLabel trendMaintenanceLabel;
	private JLabel runwaySummaryLabel;
	private JLabel runwayPowerLabel;
	private JLabel runwayOxygenLabel;
	private JLabel runwayFoodLabel;
	private JLabel runwayMaintenanceLabel;
	private JLabel runwayGrowthLabel;
	private JLabel contingencySummaryLabel;
	private JLabel contingencyStatusLabel;
	private JLabel riskSummaryLabel;
	private JLabel opportunitySummaryLabel;
	private JLabel timelineSummaryLabel;
	private JLabel trainingSummaryLabel;
	private JLabel evaPlannerSummaryLabel;
	private JLabel evaPlannerRecommendationLabel;
	private JLabel contractSummaryLabel;
	private JLabel trainingInboundLabel;
	private JLabel trainingReadinessLabel;
	private JLabel trainingProductivityLabel;
	private JLabel trainingMistakeLabel;
	private JLabel trainingIntegrationLabel;
	private JLabel briefingPowerChip;
	private JLabel briefingOxygenChip;
	private JLabel briefingFoodChip;
	private JLabel briefingMaintenanceChip;
	private JLabel briefingIncidentChip;
	private JLabel briefingMoraleLabel;
	private JLabel briefingCohesionLabel;
	private JLabel briefingProductivityLabel;
	private JLabel briefingMistakeRateLabel;
	private JLabel whatIfSummaryLabel;
	private JLabel whatIfPowerEndLabel;
	private JLabel whatIfOxygenEndLabel;
	private JLabel whatIfFoodEndLabel;
	private JLabel whatIfMoraleEndLabel;
	private JLabel whatIfMaintenanceEndLabel;
	private JLabel incidentSummaryLabel;
	private JLabel incidentEffectsLabel;
	private JTextArea incidentChainsArea;
	private JTextArea drillBreakdownArea;
	private JTextArea trendAdviceArea;
	private JTextArea contingencyLogArea;
	private JTextArea timelineArea;
	private JTextArea trainingPlanArea;
	private JTable evaPlannerTable;
	private JTextArea contractLogArea;
	private JButton incidentLoadShedButton;
	private JButton incidentRecoveryButton;
	private JButton incidentMaintenanceButton;
	private JButton objectiveOpenButton;
	private JButton objectiveCompleteButton;
	private JButton drillRunButton;
	private JButton drillOpenFocusButton;
	private JButton runwayFocusButton;
	private JButton contingencyClearLogButton;
	private JButton riskOpenButton;
	private JButton opportunityOpenButton;
	private JButton timelineFocusButton;
	private JButton timelineClearButton;
	private JButton trainingRecommendButton;
	private JButton trainingOpenMissionButton;
	private JButton evaPlannerSimulateButton;
	private JButton evaPlannerFocusButton;
	private JButton contractCreateButton;
	private JButton contractOpenPartnerButton;
	private JButton contractCancelButton;
	private JSpinner whatIfHorizonSpinner;
	private JSpinner whatIfPowerDeltaSpinner;
	private JSpinner whatIfLifeSupportDeltaSpinner;
	private JSpinner whatIfOpsTempoSpinner;
	private JSpinner whatIfMaintenanceDeltaSpinner;
	private JSpinner whatIfMoraleSupportSpinner;
	private JSpinner contingencyBatteryThresholdSpinner;
	private JSpinner contingencyPowerShortfallSpinner;
	private JSpinner contingencyMoraleThresholdSpinner;
	private JSpinner contingencyBacklogThresholdSpinner;
	private JSpinner trainingHabOpsSpinner;
	private JSpinner trainingEVAOpsSpinner;
	private JSpinner trainingMaintenanceSpinner;
	private JSpinner trainingLifeSupportSpinner;
	private JSpinner trainingCohesionSpinner;
	private JSpinner evaDistanceSpinner;
	private JSpinner evaDurationSpinner;
	private JSpinner evaSafetyReserveSpinner;
	private JSpinner evaHorizonSpinner;
	private JSpinner evaStepSpinner;
	private JSpinner contractDurationSpinner;
	private JSpinner contractCadenceSpinner;
	private JSpinner contractTargetSpinner;
	private WhatIfTableModel whatIfTableModel;
	private final JLabel[] briefingActionLabels = new JLabel[BRIEFING_ACTION_COUNT];
	private final JButton[] briefingActionButtons = new JButton[BRIEFING_ACTION_COUNT];
	private JComboBox<DrillType> drillTypeCombo;
	private BriefingAction currentObjective;
	private int objectiveMissionSol = Integer.MIN_VALUE;
	private boolean objectiveCompleted;
	private DrillReport lastDrillReport;
	private TrendSnapshot lastTrendSnapshot;
	private Runnable runwayFocusAction;
	private JCheckBox contingencyAutoLoadShedCheck;
	private JCheckBox contingencyAutoCrewRecoveryCheck;
	private JCheckBox contingencyAutoMaintenanceCheck;
	private double lastContingencyActionMillisol = Double.NEGATIVE_INFINITY;
	private RiskBoardTableModel riskBoardTableModel;
	private JTable riskBoardTable;
	private final List<RiskItem> riskBoardItems = new ArrayList<>();
	private OpportunityBoardTableModel opportunityBoardTableModel;
	private JTable opportunityBoardTable;
	private final List<OpportunityItem> opportunityBoardItems = new ArrayList<>();
	private final List<String> signalTimelineEntries = new ArrayList<>();
	private String lastSignalTimelineEntry;
	private Runnable timelineFocusAction;
	private JComboBox<TrainingTransportOption> trainingMissionCombo;
	private final List<TrainingTransportOption> trainingTransportOptions = new ArrayList<>();
	private Resupply selectedTrainingMission;
	private boolean suppressTrainingComboEvent;
	private EvaPlannerTableModel evaPlannerTableModel;
	private final List<EvaRouteWindow> evaPlannerWindows = new ArrayList<>();
	private JComboBox<Settlement> contractPartnerCombo;
	private JComboBox<ContractResourceFocus> contractFocusCombo;
	private TradeContractTableModel tradeContractTableModel;
	private JTable tradeContractTable;
	private final Map<Integer, List<TradeContract>> contractsBySettlement = new HashMap<>();
	private final Map<Integer, Integer> contractLastProcessedSol = new HashMap<>();
	private final Map<Integer, List<String>> contractLogBySettlement = new HashMap<>();
	private int contractSequence = 1;
	
	private Map<Colony, Integer> popCaches = new HashMap<>();
	private Map<Colony, Integer> lodgingCaches = new HashMap<>();
	private Map<Colony, Integer> touristCaches = new HashMap<>();
	private Map<Colony, Integer> residentCaches = new HashMap<>();
	private Map<Colony, Integer> engineerCaches = new HashMap<>();
	private Map<Colony, Integer> researcherCaches = new HashMap<>();
	private Map<Colony, Integer> numResearchCaches = new HashMap<>();
	private Map<Colony, Integer> numDevelopmentCaches = new HashMap<>();

	private Map<Colony, Double> balanceCaches = new HashMap<>();
	
	private Map<Colony, Double> researchValueCaches = new HashMap<>();
	private Map<Colony, Double> developmentValueCaches = new HashMap<>();
	
	private Map<Colony, Double> researchDemandCaches = new HashMap<>();
	private Map<Colony, Double> developmentDemandCaches = new HashMap<>();
	
	private Map<Colony, Double> activenessResearchCaches = new HashMap<>();
	private Map<Colony, Double> activenessDevelopmentCaches = new HashMap<>();
	
	private Map<Colony, Double> researchAreaCaches = new HashMap<>();
	private Map<Colony, Double> developmentAreaCaches = new HashMap<>();
	
	private Map<Colony, Double> researchAreaGrowthRateCaches = new HashMap<>();
	private Map<Colony, Double> developmentAreaGrowthRateCaches = new HashMap<>();
	
	private Map<Colony, Double> totalAreaCaches = new HashMap<>();
	private Map<Colony, Double> areaPerPersonCaches = new HashMap<>();
	
	private Map<Colony, Double> popRateCaches = new HashMap<>();
	private Map<Colony, Double> lodgeGrowthRateCaches = new HashMap<>();
	
	private Map<Colony, Double> touristRateCaches = new HashMap<>();
	private Map<Colony, Double> residentRateCaches = new HashMap<>();
	private Map<Colony, Double> researcherRateCaches = new HashMap<>();
	private Map<Colony, Double> engineerRateCaches = new HashMap<>();
	
	private Map<Colony, JLabel> popLabels = new HashMap<>();
	private Map<Colony, JLabel> lodgingLabels = new HashMap<>();
	private Map<Colony, JLabel> touristLabels = new HashMap<>();
	private Map<Colony, JLabel> residentLabels = new HashMap<>();
	private Map<Colony, JLabel> researcherLabels = new HashMap<>();
	private Map<Colony, JLabel> engineerLabels = new HashMap<>();
	
	private Map<Colony, JLabel> totalAreaLabels = new HashMap<>();
	private Map<Colony, JLabel> areaPerPersonLabels = new HashMap<>();
	
	private Map<Colony, JLabel> researchValueLabels = new HashMap<>();
	private Map<Colony, JLabel> developmentValueLabels = new HashMap<>();
	
	private Map<Colony, JLabel> balanceLabels = new HashMap<>();
	
	private Map<Colony, JLabel> researchDemandLabels = new HashMap<>();
	private Map<Colony, JLabel> developmentDemandLabels = new HashMap<>();
	
	private Map<Colony, JLabel> numResearchLabels = new HashMap<>();
	private Map<Colony, JLabel> numDevelopmentLabels = new HashMap<>();
	
	private Map<Colony, JLabel> activenessResearchLabels = new HashMap<>();
	private Map<Colony, JLabel> activenessDevelopmentLabels = new HashMap<>();
	
	private Map<Colony, JLabel> researchAreaLabels = new HashMap<>();
	private Map<Colony, JLabel> developmentAreaLabels = new HashMap<>();
	
	private List<Building> greenhouseBldgs;
	
	private List<Colony> colonyList;
	
	private Person cc;

	private Settlement settlement;

	/** The MasterClock instance. */
	private MasterClock masterClock;
	
	private UnitManager unitManager;

	private UIContext context;
	private long lastBackgroundDashboardRefresh;
	private int waterEmergencyLimitCache = -1;

	private static final class BriefingAction {
		private final String title;
		private final String detail;
		private final int priority;
		private final String navigationLabel;
		private final Runnable navigationAction;

		private BriefingAction(String title, String detail, int priority, String navigationLabel,
				Runnable navigationAction) {
			this.title = title;
			this.detail = detail;
			this.priority = priority;
			this.navigationLabel = navigationLabel;
			this.navigationAction = navigationAction;
		}
	}

	private static final class MoraleSnapshot {
		private final double averageMorale;
		private final double cohesion;
		private final double averageProductivityModifier;
		private final double averageMistakeModifier;
		private final double averageRetentionPressure;

		private MoraleSnapshot(double averageMorale, double cohesion, double averageProductivityModifier,
				double averageMistakeModifier, double averageRetentionPressure) {
			this.averageMorale = averageMorale;
			this.cohesion = cohesion;
			this.averageProductivityModifier = averageProductivityModifier;
			this.averageMistakeModifier = averageMistakeModifier;
			this.averageRetentionPressure = averageRetentionPressure;
		}
	}

	private static final class WhatIfPoint {
		private final int solOffset;
		private final double batteryPercent;
		private final double oxygenPerCitizen;
		private final double foodPerCitizen;
		private final double moralePercent;
		private final double maintenanceBacklog;

		private WhatIfPoint(int solOffset, double batteryPercent, double oxygenPerCitizen,
				double foodPerCitizen, double moralePercent, double maintenanceBacklog) {
			this.solOffset = solOffset;
			this.batteryPercent = batteryPercent;
			this.oxygenPerCitizen = oxygenPerCitizen;
			this.foodPerCitizen = foodPerCitizen;
			this.moralePercent = moralePercent;
			this.maintenanceBacklog = maintenanceBacklog;
		}
	}

	private static final class WhatIfResult {
		private final List<WhatIfPoint> points;

		private WhatIfResult(List<WhatIfPoint> points) {
			this.points = points;
		}
	}

	private enum DrillType {
		POWER_BLACKOUT("Power Blackout"),
		DUST_STORM("Dust Storm Isolation"),
		OXYGEN_LEAK("Oxygen Leak"),
		MASS_CASUALTY("Mass Casualty");

		private final String label;

		DrillType(String label) {
			this.label = label;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	private static final class DrillReport {
		@SuppressWarnings("unused")
		private final DrillType type;
		private final int readinessScore;
		private final String verdict;
		private final String summary;
		private final String breakdown;
		private final String focusLabel;
		private final Runnable focusAction;

		private DrillReport(DrillType type, int readinessScore, String verdict, String summary,
				String breakdown, String focusLabel, Runnable focusAction) {
			this.type = type;
			this.readinessScore = readinessScore;
			this.verdict = verdict;
			this.summary = summary;
			this.breakdown = breakdown;
			this.focusLabel = focusLabel;
			this.focusAction = focusAction;
		}
	}

	private static final class TrendSnapshot {
		private final double batteryPercent;
		private final double oxygenPerCitizen;
		private final double foodPerCitizen;
		private final double moralePercent;
		private final double maintenanceBacklog;

		private TrendSnapshot(double batteryPercent, double oxygenPerCitizen, double foodPerCitizen,
				double moralePercent, double maintenanceBacklog) {
			this.batteryPercent = batteryPercent;
			this.oxygenPerCitizen = oxygenPerCitizen;
			this.foodPerCitizen = foodPerCitizen;
			this.moralePercent = moralePercent;
			this.maintenanceBacklog = maintenanceBacklog;
		}
	}

	private static final class RiskItem {
		private final int priority;
		private final String category;
		private final String title;
		private final String detail;
		private final Runnable focusAction;

		private RiskItem(int priority, String category, String title, String detail, Runnable focusAction) {
			this.priority = priority;
			this.category = category;
			this.title = title;
			this.detail = detail;
			this.focusAction = focusAction;
		}
	}

	private static final class OpportunityItem {
		private final int score;
		private final String category;
		private final String title;
		private final String detail;
		private final Runnable focusAction;

		private OpportunityItem(int score, String category, String title, String detail, Runnable focusAction) {
			this.score = score;
			this.category = category;
			this.title = title;
			this.detail = detail;
			this.focusAction = focusAction;
		}
	}

	private static final class TrainingTransportOption {
		private final Resupply mission;
		private final int immigrants;
		private final double solsToArrival;

		private TrainingTransportOption(Resupply mission, int immigrants, double solsToArrival) {
			this.mission = mission;
			this.immigrants = immigrants;
			this.solsToArrival = solsToArrival;
		}

		@Override
		public String toString() {
			return mission.getName() + " | +" + immigrants + " settlers | "
					+ String.format(Locale.US, "%.1f sols", solsToArrival);
		}
	}

	private static final class TrainingProjection {
		private final int readiness;
		private final double productivityModifier;
		private final double mistakeModifier;
		private final double integrationSols;
		private final String summary;

		private TrainingProjection(int readiness, double productivityModifier, double mistakeModifier,
				double integrationSols, String summary) {
			this.readiness = readiness;
			this.productivityModifier = productivityModifier;
			this.mistakeModifier = mistakeModifier;
			this.integrationSols = integrationSols;
			this.summary = summary;
		}
	}

	private static final class EvaRouteWindow {
		private final int rank;
		private final int offsetMillisols;
		private final double departureMillisol;
		private final int totalRisk;
		private final int dustRisk;
		private final int radiationRisk;
		private final int batteryRisk;
		private final int suitWearRisk;
		private final String dominantRisk;
		private final String note;

		private EvaRouteWindow(int rank, int offsetMillisols, double departureMillisol, int totalRisk,
				int dustRisk, int radiationRisk, int batteryRisk, int suitWearRisk,
				String dominantRisk, String note) {
			this.rank = rank;
			this.offsetMillisols = offsetMillisols;
			this.departureMillisol = departureMillisol;
			this.totalRisk = totalRisk;
			this.dustRisk = dustRisk;
			this.radiationRisk = radiationRisk;
			this.batteryRisk = batteryRisk;
			this.suitWearRisk = suitWearRisk;
			this.dominantRisk = dominantRisk;
			this.note = note;
		}
	}

	private enum ContractResourceFocus {
		MIXED("Mixed supplies", -1),
		OXYGEN("Oxygen", ResourceUtil.OXYGEN_ID),
		FOOD("Food", ResourceUtil.FOOD_ID),
		WATER("Water", ResourceUtil.WATER_ID),
		SPARES("Spares & repair parts", -2);

		private final String label;
		private final int resourceID;

		ContractResourceFocus(String label, int resourceID) {
			this.label = label;
			this.resourceID = resourceID;
		}

		@SuppressWarnings("unused")
		private boolean isAmountResource() {
			return resourceID >= 0;
		}

		@Override
		public String toString() {
			return label;
		}
	}

	private static final class TradeContract {
		private final int contractId;
		@SuppressWarnings("unused")
		private final int ownerSettlementId;
		private final int partnerSettlementId;
		private final String partnerNameAtCreation;
		private final ContractResourceFocus focus;
		private final int startSol;
		private final int durationSols;
		private final int cadenceSols;
		private final int targetDeliveries;
		private int nextReviewSol;
		private int reviewsCompleted;
		private int successfulReviews;
		private int consecutiveMisses;
		private double reliability;
		private double netCreditDelta;
		private boolean active;
		private String status;
		private String lastOutcome;

		private TradeContract(int contractId, int ownerSettlementId, int partnerSettlementId,
				String partnerNameAtCreation, ContractResourceFocus focus, int startSol,
				int durationSols, int cadenceSols, int targetDeliveries) {
			this.contractId = contractId;
			this.ownerSettlementId = ownerSettlementId;
			this.partnerSettlementId = partnerSettlementId;
			this.partnerNameAtCreation = partnerNameAtCreation;
			this.focus = focus;
			this.startSol = startSol;
			this.durationSols = durationSols;
			this.cadenceSols = cadenceSols;
			this.targetDeliveries = targetDeliveries;
			nextReviewSol = startSol + cadenceSols;
			reliability = .62D;
			active = true;
			status = "Active";
			lastOutcome = "Contract signed";
		}

		private int getEndSol() {
			return startSol + durationSols;
		}

		@SuppressWarnings("unused")
		private int getExpectedReviewCount() {
			return Math.max(1, (int) Math.ceil(durationSols / (double) cadenceSols));
		}
	}

	/**
	 * Constructor.
	 * 
	 * @param context 
	 */
	public CommanderWindow(UIContext context) {
		// Use ToolWindow constructor
		super(NAME, TITLE, Placement.CENTER);

		this.context = context;
		var sim = context.getSimulation();
		this.masterClock = sim.getMasterClock();
		unitManager = sim.getUnitManager();

		List<Settlement> settlementList = new ArrayList<>(unitManager.getSettlements());
		Collections.sort(settlementList);
		settlement = settlementList.get(0);
		
		cc = settlement.getCommander();
		
		colonyList = new ArrayList<>(sim.getLunarColonyManager().getColonySet());
		Collections.sort(colonyList);
				
		// Create content panel.
		JPanel mainPane = new JPanel(new BorderLayout());
		mainPane.setBorder(StyleManager.newEmptyBorder());
		add(mainPane);

		JPanel topPane = new JPanel(new FlowLayout());
		mainPane.add(topPane, BorderLayout.NORTH);
		
		buildSettlementComboBox();
		topPane.add(settlementBox);


		JPanel bottomPane = new JPanel(new GridLayout(1, 4));
		bottomPane.setPreferredSize(new Dimension(-1, 50));
		mainPane.add(bottomPane, BorderLayout.SOUTH);

		// Create the info tab panel.
		tabPane = new JTabbedPane();
		KeyboardNavigationUtil.enhanceTabs(tabPane);
		tabPane.addChangeListener(e -> SwingUtilities.invokeLater(this::refreshSelectedCommanderTab));
		mainPane.add(tabPane, BorderLayout.CENTER);
		
		createBriefingPanel();
		createObjectivePanel();
		createDrillPanel();
		createIncidentPanel();
		createWhatIfPanel();
		createTrendPanel();
		createRunwayPanel();
		createContingencyPanel();
		createRiskPanel();
		createOpportunityPanel();
		createTimelinePanel();
		createTrainingPanel();
		createEvaPlannerPanel();
		createContractPanel();
		createAgriculturePanel();
		createComputingPanel();
		createDiplomaticPanel();
		createEngineeringPanel();
		createLogisticPanel();
		createMissionPanel();
		createResourcePanel();
		createSafetyPanel();
		createSciencePanel();
		tabPane.setSelectedIndex(0);
		refreshSelectedCommanderTab();
		SwingUtilities.invokeLater(() -> {
			refreshBackgroundCommanderPanels();
			lastBackgroundDashboardRefresh = System.currentTimeMillis();
		});

		var dim = new Dimension(720, 512);
		setPreferredSize(dim);
		setSize(dim);
	}

	/**
     * Builds the settlement name combo box.
     */
	private void buildSettlementComboBox() {

		SettlementComboBoxModel settlementCBModel = new SettlementComboBoxModel();

		settlementBox = new JComboBox<>(settlementCBModel);
		settlementBox.setToolTipText(Msg.getString("SettlementWindow.tooltip.selectSettlement")); //$NON-NLS-1$
		DefaultListCellRenderer listRenderer = new DefaultListCellRenderer();
		listRenderer.setHorizontalAlignment(SwingConstants.CENTER); // center-aligned items
		settlementBox.setRenderer(listRenderer);
		
		settlementBox.addItemListener(event -> {
				Settlement s = (Settlement) event.getItem();
				if (s != null) {
					// Update the selected settlement instance
					changeSettlement(s);
				}
		});
		
		settlementBox.setSelectedIndex(0);
	}
	
	/**
     * Constructs the building combo box.
     * 
	 * @param settlement
	 * @param bldgs
	 */
	private void constructBuildingBox(Settlement settlement, List<Building> bldgs) {

		BuildingComboBoxModel model = new BuildingComboBoxModel(settlement, bldgs);

		buildingBox = new JComboBox<>(model);
		buildingBox.setToolTipText("Select a Building");
	
		DefaultListCellRenderer listRenderer = new DefaultListCellRenderer();
		listRenderer.setHorizontalAlignment(SwingConstants.CENTER); // center-aligned items
		buildingBox.setRenderer(listRenderer);
	
		buildingBox.setSelectedIndex(0);
	}
	
	/**
	 * Sets up the person combo box.
	 * 
	 * @param s
	 */
	private void setUpPersonComboBox(Settlement s) {
		List<Person> people = new ArrayList<>(s.getAllAssociatedPeople());
		Collections.sort(people);
			
		DefaultComboBoxModel<Person> comboBoxModel = new DefaultComboBoxModel<>();
		
		if (personBox == null) {
			personBox = new JComboBoxMW<>(comboBoxModel);
		}
		else {
			personBox.removeAll();
			personBox.replaceModel(comboBoxModel);
		}
		
		Iterator<Person> i = people.iterator();
		while (i.hasNext()) {
			Person n = i.next();
	    	comboBoxModel.addElement(n);
		}
		
		personBox.setMaximumRowCount(8);
		personBox.setSelectedItem(cc);
	}
	
	
	/**
	 * Changes the map display to the selected settlement.
	 *
	 * @param s
	 */
	private void changeSettlement(Settlement s) {

		if (settlement != s) {
			setUpPersonComboBox(s);
											
			// Set the selected settlement
			settlement = s;
			waterEmergencyLimitCache = Math.max(0, settlement.getRationing().getEmergencyLevel());
			if (waterLimitTextField != null) {
				waterLimitTextField.setText(Integer.toString(waterEmergencyLimitCache));
			}
			currentObjective = null;
			objectiveMissionSol = Integer.MIN_VALUE;
			objectiveCompleted = false;
			lastDrillReport = null;
			lastTrendSnapshot = null;
			runwayFocusAction = null;
			lastContingencyActionMillisol = Double.NEGATIVE_INFINITY;
			riskBoardItems.clear();
			opportunityBoardItems.clear();
			signalTimelineEntries.clear();
			lastSignalTimelineEntry = null;
			timelineFocusAction = null;
			trainingTransportOptions.clear();
			selectedTrainingMission = null;
			evaPlannerWindows.clear();
			if (contingencyLogArea != null) {
				contingencyLogArea.setText("");
			}
			if (timelineArea != null) {
				timelineArea.setText("");
			}
			if (trainingPlanArea != null) {
				trainingPlanArea.setText("");
			}
			if (evaPlannerRecommendationLabel != null) {
				evaPlannerRecommendationLabel.setText("No route simulation yet.");
			}
			
			// Set the box opaque
			settlementBox.setOpaque(false);

			// Mark mission tab subviews for lazy refresh on next access.
			missionTradingPartnersDirty = true;
			if (MISSION_TAB.equals(getSelectedCommanderTabName())) {
				ensureMissionTradingSettlementsLoaded();
			}
			if (prefButton != null) {
				prefButton.setText("Open " + s.getName() + " Preference tab");
			}
			
			clockUpdate(null);
		}
	}

	/**
	 * Creates the general panel.
	 * 
	 * @param c
	 * @param generalPanel
	 * @param name
	 */
	private void createGeneralPanel(Colony c, JPanel generalPanel, String name) {
		
		AttributePanel labelGrid = new AttributePanel(3, 2);
		labelGrid.setBorder(new EmptyBorder(5, 5, 5, 5));
		labelGrid.setBorder(BorderFactory.createTitledBorder(" Base Info"));
		generalPanel.add(labelGrid, BorderLayout.NORTH);
		
		// Get the base name
		labelGrid.addRow("Base Name", name);

		// Get the coordinates
		labelGrid.addRow("Coordinates", c.getCoordinates().getFormattedString());

		// Get the country name
		List<String> countryList = c.getAuthority().getCountries();				
		String countryName = "Multi-National";
		if (countryList.size() == 1) {
			countryName = c.getAuthority().getCountries().get(0);
		}
		labelGrid.addRow("Country", countryName);

		// Get the total area
		double totalAreaCache = c.getTotalArea();	
		totalAreaCaches.put(c, totalAreaCache);
		JLabel totalAreaLabel = labelGrid.addRow("Total Area", Math.round(totalAreaCache * 10.0)/10.0 + " SM");
		totalAreaLabels.put(c, totalAreaLabel);
		
		// Get the sponsor name
		String sponsorName = c.getAuthority().getName();
		labelGrid.addRow("Sponsor", sponsorName);

		// Get the area of person estimate
		int popCache = 1;
		double areaPerPersonCache = totalAreaCache / popCache;
		areaPerPersonCaches.put(c, areaPerPersonCache);
		JLabel areaPerPersonLabel = labelGrid.addRow("Area Per Person", Math.round(areaPerPersonCache * 10.0)/10.0 + " SM");
		areaPerPersonLabels.put(c, areaPerPersonLabel);
		
		JPanel popPanel = new JPanel(new BorderLayout(10, 10));
		generalPanel.add(popPanel, BorderLayout.CENTER);
		
		AttributePanel popGrid = new AttributePanel(3, 2);
		popGrid.setBorder(new EmptyBorder(5, 5, 5, 5));
		popPanel.add(popGrid, BorderLayout.NORTH);
		popGrid.setBorder(BorderFactory.createTitledBorder(" Population Types"));
		
		popCache = c.getPopulation().getTotalPopulation();
		popCaches.put(c, popCache);
		double popRateCache = c.getPopulation().getGrowthTotalPopulation();
		popRateCaches.put(c, popRateCache);
		String popRateCacheString = popCache + " (" + Math.round(popRateCache * 10.0)/10.0 + ")";
		JLabel popLabel = popGrid.addRow("Total Population", popRateCacheString + "");
		popLabels.put(c, popLabel);
		
		// Recalculate area per person
		areaPerPersonCache = totalAreaCache / popCache;
		areaPerPersonCaches.put(c, areaPerPersonCache);
		areaPerPersonLabel.setText(Math.round(areaPerPersonCache * 10.0)/10.0 + " SM");
		areaPerPersonLabels.put(c, areaPerPersonLabel);
				
		int lodgingCache = c.getPopulation().getNumLodge();
		lodgingCaches.put(c, lodgingCache);
		double quartersRateCache = c.getPopulation().getGrowthLodge();
		lodgeGrowthRateCaches.put(c, quartersRateCache);
		String lodgeGrowthRateCacheString = lodgingCache + " (" + Math.round(quartersRateCache * 10.0)/10.0 + ")";
		JLabel lodgingLabel = popGrid.addRow("# of lodging units", lodgeGrowthRateCacheString + "");
		lodgingLabels.put(c, lodgingLabel);
				
		// Update the area per person label right away
		areaPerPersonCache = Math.round(totalAreaCache / popCache * 10.0)/10.0;
		areaPerPersonCaches.put(c, areaPerPersonCache);
		areaPerPersonLabel.setText(areaPerPersonCache + " SM");
		areaPerPersonLabels.put(c, areaPerPersonLabel);
				
		int touristCache = c.getPopulation().getNumTourists();
		touristCaches.put(c, touristCache);
		double touristRateCache = c.getPopulation().getGrowthTourists();
		touristRateCaches.put(c, touristRateCache);
		String touristRateCacheString = touristCache + " (" + Math.round(touristRateCache * 10.0)/10.0 + ")";
		JLabel touristLabel = popGrid.addRow("# of Tourists", touristRateCacheString + "");
		touristLabels.put(c, touristLabel);
		
		int residentCache = c.getPopulation().getNumResidents();
		residentCaches.put(c, residentCache);
		double residentRateCache = c.getPopulation().getGrowthResidents();
		residentRateCaches.put(c, residentRateCache);
		String residentRateCacheString = residentCache + " (" + Math.round(residentRateCache * 10.0)/10.0 + ")";
		JLabel residentLabel = popGrid.addRow("# of Residents", residentRateCacheString + "");
		residentLabels.put(c, residentLabel);
		
		int researcherCache = c.getPopulation().getNumResearchers();
		researcherCaches.put(c, researcherCache);
		double researcherRateCache = c.getPopulation().getGrowthResearchers();
		researcherRateCaches.put(c, researcherRateCache);
		String researcherRateCacheString = researcherCache + " (" + Math.round(researcherRateCache * 10.0)/10.0 + ")";
		JLabel researcherLabel = popGrid.addRow("# of Researchers", researcherRateCacheString + "");
		researcherLabels.put(c, researcherLabel);
		
		int engineerCache = c.getPopulation().getNumEngineers();
		engineerCaches.put(c, engineerCache);
		double engineerRateCache = c.getPopulation().getGrowthEngineers();
		engineerRateCaches.put(c, engineerRateCache);
		String engineerRateCacheString = engineerCache + " (" + Math.round(engineerRateCache * 10.0)/10.0 + ")";
		JLabel engineerLabel = popGrid.addRow("# of Engineers", engineerRateCacheString + "");
		engineerLabels.put(c, engineerLabel);
		
	}
	
	/**
	 * Creates the R&D panel.
	 * 
	 * @param c
	 * @param rNDPanel
	 * @param name
	 */
	private void createRNDPanel(Colony c, JPanel rNDPanel) {
				
		AttributePanel rdGrid = new AttributePanel(6, 2);
		rdGrid.setBorder(new EmptyBorder(5, 5, 5, 5));
		rdGrid.setBorder(BorderFactory.createTitledBorder(" Research and Development"));

		rNDPanel.add(rdGrid, BorderLayout.CENTER);
		
		int researcherCache = c.getPopulation().getNumResearchers();
		researcherCaches.put(c, researcherCache);
		double researcherRateCache = c.getPopulation().getGrowthResearchers();
		researcherRateCaches.put(c, researcherRateCache);
		String researcherRateCacheString = researcherCache + " (" + Math.round(researcherRateCache * 10.0)/10.0 + ")";
		JLabel researcherLabel = rdGrid.addRow("# of Researchers", researcherRateCacheString + "");
		researcherLabels.put(c, researcherLabel);
		
		int engineerCache = c.getPopulation().getNumEngineers();
		engineerCaches.put(c, engineerCache);
		double engineerRateCache = c.getPopulation().getGrowthEngineers();
		engineerRateCaches.put(c, engineerRateCache);
		String engineerRateCacheString = engineerCache + " (" + Math.round(engineerRateCache * 10.0)/10.0 + ")";
		JLabel engineerLabel = rdGrid.addRow("# of Engineers", engineerRateCacheString + "");
		engineerLabels.put(c, engineerLabel);
		
		
		int numResearchCache = c.getNumResearchProjects();
		numResearchCaches.put(c, numResearchCache);
		String numResearchCacheString = numResearchCache + " (" + Math.round(0 * 10.0)/10.0 + ")";
		JLabel numResearchLabel = rdGrid.addRow("# Research Proj", numResearchCacheString + "");
		numResearchLabels.put(c, numResearchLabel);
		
		int numDevelopmentCache = c.getNumDevelopmentProjects();
		numDevelopmentCaches.put(c, numDevelopmentCache);
		String numDevelopmentCacheString = numDevelopmentCache + " (" + Math.round(0 * 10.0)/10.0 + ")";
		JLabel numDevelopmentLabel = rdGrid.addRow("# Development Proj", numDevelopmentCacheString + "");
		numDevelopmentLabels.put(c, numDevelopmentLabel);
		
		double researchAreaCache = c.getResearchArea();
		double researchAreaGrowthRateCache = c.getResearchAreaGrowthRate();
		researchAreaCaches.put(c, researchAreaCache);
		researchAreaGrowthRateCaches.put(c, researchAreaGrowthRateCache);
		String researchAreaCacheString = Math.round(researchAreaCache * 10.0)/10.0
				+ " (" + Math.round(researchAreaGrowthRateCache * 100.0)/100.0 + ")";
		JLabel researchAreaLabel = rdGrid.addRow("Research Facility Area", researchAreaCacheString + "");
		researchAreaLabels.put(c, researchAreaLabel);

		double developmentAreaCache = c.getDevelopmentArea();
		double developmentAreaGrowthRateCache = c.getDevelopmentAreaGrowthRate();
		developmentAreaCaches.put(c, developmentAreaCache);
		developmentAreaGrowthRateCaches.put(c, developmentAreaGrowthRateCache);
		String developmentAreaCacheString = Math.round(developmentAreaCache * 10.0)/10.0
				+ " (" + Math.round(developmentAreaGrowthRateCache * 100.0)/100.0 + ")";
		JLabel developmentAreaLabel = rdGrid.addRow("Dev Facility Area", developmentAreaCacheString + "");
		developmentAreaLabels.put(c, developmentAreaLabel);
		
		double activenessResearchCache = c.getAverageResearchActiveness();
		activenessResearchCaches.put(c, activenessResearchCache);
		String activenessResearchCacheString = Math.round(activenessResearchCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel activenessResearchLabel = rdGrid.addRow("Research Activeness", activenessResearchCacheString + "");
		activenessResearchLabels.put(c, activenessResearchLabel);
		
		double activenessDevelopmentCache = c.getAverageDevelopmentActiveness();
		activenessDevelopmentCaches.put(c, activenessDevelopmentCache);
		String activenessDevelopmentCacheString = Math.round(activenessDevelopmentCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel activenessDevelopmentLabel = rdGrid.addRow("Dev Activeness", activenessDevelopmentCacheString + "");
		activenessDevelopmentLabels.put(c, activenessDevelopmentLabel);
				
		double researchDemandCache = c.getResearchDemand();
		researchDemandCaches.put(c, researchDemandCache);
		String researchDemandCacheString = Math.round(researchDemandCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel researchDemandLabel = rdGrid.addRow("Research Demand", researchDemandCacheString + "");
		researchDemandLabels.put(c, researchDemandLabel);
		
		double developmentDemandCache = c.getDevelopmentDemand();
		developmentDemandCaches.put(c, developmentDemandCache);
		String developmentDemandCacheString = Math.round(developmentDemandCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel developmentDemandLabel = rdGrid.addRow("Dev Demand", developmentDemandCacheString + "");
		developmentDemandLabels.put(c, developmentDemandLabel);
		
		double researchValueCache = c.getTotalResearchValue();
		researchValueCaches.put(c, researchValueCache);
		String researchValueCacheString = Math.round(researchValueCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel researchValueLabel = rdGrid.addRow("Research Values", researchValueCacheString + "");
		researchValueLabels.put(c, researchValueLabel);
		
		double developmentValueCache = c.getTotalDevelopmentValue();
		developmentValueCaches.put(c, developmentValueCache);
		String developmentValueCacheString = Math.round(developmentValueCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel developmentValueLabel = rdGrid.addRow("Dev Values", developmentValueCacheString + "");
		developmentValueLabels.put(c, developmentValueLabel);
	}
	
	/**
	 * Creates the finance panel.
	 */
	private void createFinancePanel(Colony c, JPanel financePanel) {
		
		AttributePanel financeGrid = new AttributePanel();
		financeGrid.setBorder(new EmptyBorder(5, 5, 5, 5));
		financeGrid.setBorder(BorderFactory.createTitledBorder(" Financial Service"));

		financePanel.add(financeGrid, BorderLayout.CENTER);
	
		double balanceCache = c.getFinance().getCurrentBalance();
		balanceCaches.put(c, balanceCache);
		String balanceCacheString = Math.round(balanceCache * 100.0)/100.0
				+ " (" + Math.round(0 * 100.0)/100.0 + ")";
		JLabel balanceLabel = financeGrid.addRow("Running Balance", balanceCacheString + "");
		balanceLabels.put(c, balanceLabel);
	}
	
	/**
	 * Creates the diplomatic panel.
	 */
	private void createDiplomaticPanel() {
		JPanel diplomaticPanel = new JPanel(new BorderLayout(20, 20));
		tabPane.add(DIPLOMATIC_TAB, diplomaticPanel);

		JPanel basePanel = new JPanel(new BorderLayout(20, 20));
		basePanel.setBorder(new EmptyBorder(10, 10, 10, 10));
		basePanel.setBorder(BorderFactory.createTitledBorder(" Lunar Colonies "));
		diplomaticPanel.add(basePanel, BorderLayout.CENTER);
		diplomaticPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
		
		JTabbedPane colonyNameTabs = new JTabbedPane(SwingConstants.TOP);
		
		basePanel.add(colonyNameTabs, BorderLayout.NORTH);
		
		if (colonyList == null || colonyList.isEmpty())
			return;
				
		for (Colony c: colonyList) {
			
			JPanel colonyMainPanel = new JPanel(new BorderLayout(5, 5));
			
			colonyMainPanel.setBorder(new EmptyBorder(15, 5, 5, 5));
			
			String name = c.getName();

			colonyNameTabs.addTab(name, colonyMainPanel);
						
			JTabbedPane colonyTabs = new JTabbedPane(SwingConstants.LEFT);
			
			colonyMainPanel.add(colonyTabs, BorderLayout.CENTER);
		
			JPanel generalPanel = new JPanel(new BorderLayout(10, 10));
			
			JPanel financePanel = new JPanel(new BorderLayout(10, 10));
					
			JPanel rNDPanel = new JPanel(new BorderLayout(10, 10));
			
			// Name the general tab
			colonyTabs.addTab("General", generalPanel);
				
			// Name the finance tab
			colonyTabs.addTab("Finance", financePanel);

			// Name the RND tab
			colonyTabs.addTab("R&D", rNDPanel);
			
			// Make the general panel
			createGeneralPanel(c, generalPanel, name);
			
			// Make the finance panel
			createFinancePanel(c, financePanel);
			
			// Make the RNDpanel
			createRNDPanel(c, rNDPanel);
		}
	}
	
	/**
	 * Updates the lunar colony panel.
	 */
	private void updateLunarPanel() {
		
		if (colonyList != null && !colonyList.isEmpty()) {
			
			for (Colony c: colonyList) {

				int newBed = c.getPopulation().getNumLodge();
				double newBedRate = c.getPopulation().getGrowthLodge();
				if (lodgingCaches.get(c) != newBed
					 || lodgeGrowthRateCaches.get(c) != newBedRate) {
					lodgingCaches.put(c, newBed);
					lodgeGrowthRateCaches.put(c, newBedRate);
					String bedRateCacheString = newBed + " (" + Math.round(newBedRate * 10.0)/10.0 + ")";
					lodgingLabels.get(c).setText(bedRateCacheString);
				}
				
				int newPop = c.getPopulation().getTotalPopulation();
				double newPopRate = c.getPopulation().getGrowthTotalPopulation();
				if (popCaches.get(c) != newPop
					 || popRateCaches.get(c) != newPopRate) {
					popCaches.put(c, newPop);
					popRateCaches.put(c, newPopRate);
					String popRateCacheString = newPop + " (" + Math.round(newPopRate * 10.0)/10.0 + ")";
					popLabels.get(c).setText(popRateCacheString);
				}
	
				int newTourist = c.getPopulation().getNumTourists();
				double newTouristRate = c.getPopulation().getGrowthTourists();
				if (touristCaches.get(c) != newTourist
					 || touristRateCaches.get(c) != newTouristRate) {
					touristCaches.put(c, newTourist);
					touristRateCaches.put(c, newTouristRate);
					String touristRateCacheString = newTourist + " (" + Math.round(newTouristRate * 10.0)/10.0 + ")";
					touristLabels.get(c).setText(touristRateCacheString);
				}
				
				int newResident = c.getPopulation().getNumResidents();
				double newResidentRate = c.getPopulation().getGrowthResidents();
				if (residentCaches.get(c) != newResident
					 || residentRateCaches.get(c) != newResidentRate) {
					residentCaches.put(c, newResident);
					residentRateCaches.put(c, newResidentRate);
					String residentRateCacheString = newResident + " (" + Math.round(newResidentRate * 10.0)/10.0 + ")";
					residentLabels.get(c).setText(residentRateCacheString);
				}
				
				int newResearcher = c.getPopulation().getNumResearchers();
				double newResearcherRate = c.getPopulation().getGrowthResearchers();
				if (researcherCaches.get(c) != newResearcher
					 || researcherRateCaches.get(c) != newResearcherRate) {
					researcherCaches.put(c, newResearcher);
					researcherRateCaches.put(c, newResearcherRate);
					String researcherRateCacheString = newResearcher + " (" + Math.round(newResearcherRate * 10.0)/10.0 + ")";
					researcherLabels.get(c).setText(researcherRateCacheString);
				}
				
				int newEngineer = c.getPopulation().getNumEngineers();
				double newEngineerRate = c.getPopulation().getGrowthEngineers();
				if (engineerCaches.get(c) != newEngineer
					 || engineerRateCaches.get(c) != newEngineerRate) {
					engineerCaches.put(c, newEngineer);
					engineerRateCaches.put(c, newEngineerRate);
					String engineerRateCacheString = newEngineer + " (" + Math.round(newEngineerRate * 10.0)/10.0 + ")";
					engineerLabels.get(c).setText(engineerRateCacheString);
				}
				
				double newResearchDemand = c.getResearchDemand();
				if (researchDemandCaches.get(c) != newResearchDemand) {
					researchDemandCaches.put(c, newResearchDemand);
					String researchDemandCacheString = Math.round(newResearchDemand * 100.0)/100.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					researchDemandLabels.get(c).setText(researchDemandCacheString);
				}
				
				double newResearchValue = c.getTotalResearchValue();
				if (researchValueCaches.get(c) != newResearchValue) {
					researchValueCaches.put(c, newResearchValue);
					String researchValueCacheString = Math.round(newResearchValue * 100.0)/100.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					researchValueLabels.get(c).setText(researchValueCacheString);
				}
				
				double newDevelopmentDemand = c.getDevelopmentDemand();
				if (developmentDemandCaches.get(c) != newDevelopmentDemand) {
					developmentDemandCaches.put(c, newDevelopmentDemand);
					String developmentDemandCacheString = Math.round(newDevelopmentDemand * 100.0)/100.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					developmentDemandLabels.get(c).setText(developmentDemandCacheString);
				}
				
				double newDevelopmentValue = c.getTotalDevelopmentValue();
				if (developmentValueCaches.get(c) != newDevelopmentValue) {
					developmentValueCaches.put(c, newDevelopmentValue);
					String developmentValueCacheString = Math.round(newDevelopmentValue * 100.0)/100.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					developmentValueLabels.get(c).setText(developmentValueCacheString);
				}
				
				double newActivenessResearch = c.getAverageResearchActiveness();
				if (activenessResearchCaches.get(c) != newActivenessResearch) {
					activenessResearchCaches.put(c, newActivenessResearch);
					String activenessResearchCacheString = Math.round(newActivenessResearch * 10.0)/10.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					activenessResearchLabels.get(c).setText(activenessResearchCacheString);
				}
				
				double newActivenessDevelopment = c.getAverageDevelopmentActiveness();
				if (activenessDevelopmentCaches.get(c) != newActivenessDevelopment) {
					activenessDevelopmentCaches.put(c, newActivenessDevelopment);
					String activenessDevelopmentCacheString = Math.round(newActivenessDevelopment * 10.0)/10.0 
							+ " (" + Math.round(0 * 10.0)/10.0 + ")";
					activenessDevelopmentLabels.get(c).setText(activenessDevelopmentCacheString);
				}
				
				double newResearchArea = c.getResearchArea();
				double newResearchAreaGrowthRateCache = c.getResearchAreaGrowthRate();
				if (researchAreaCaches.get(c) != newResearchArea
						|| researchAreaGrowthRateCaches.get(c) != newResearchAreaGrowthRateCache) {
					researchAreaCaches.put(c, newResearchArea);
					researchAreaGrowthRateCaches.put(c, newResearchAreaGrowthRateCache);
					String researchAreaCacheString = Math.round(newResearchArea * 10.0)/10.0 
							+ " (" + Math.round(newResearchAreaGrowthRateCache * 100.0)/100.0 + ")";
					researchAreaLabels.get(c).setText(researchAreaCacheString);
				}
				
				double newDevelopmentArea = c.getDevelopmentArea();
				double newDevelopmentAreaGrowthRateCache = c.getDevelopmentAreaGrowthRate();
				if (developmentAreaCaches.get(c) != newDevelopmentArea
						|| developmentAreaGrowthRateCaches.get(c) != newDevelopmentAreaGrowthRateCache) {
					developmentAreaCaches.put(c, newDevelopmentArea);
					developmentAreaGrowthRateCaches.put(c, newDevelopmentAreaGrowthRateCache);
					String developmentAreaCacheString = Math.round(newDevelopmentArea * 10.0)/10.0 
							+ " (" + Math.round(newDevelopmentAreaGrowthRateCache * 100.0)/100.0 + ")";
					developmentAreaLabels.get(c).setText(developmentAreaCacheString);
				}
				
				int newNumResearch = c.getNumResearchProjects();
				if (numResearchCaches.get(c) != newNumResearch) {
					numResearchCaches.put(c, newNumResearch);
					String numResearchCacheString = newNumResearch + " (" + Math.round(0 * 10.0)/10.0 + ")";
					numResearchLabels.get(c).setText(numResearchCacheString);
				}
				
				int newNumDevelopment = c.getNumDevelopmentProjects();
				if (numDevelopmentCaches.get(c) != newNumDevelopment) {
					numDevelopmentCaches.put(c, newNumDevelopment);
					String numDevelopmentCacheString = newNumDevelopment + " (" + Math.round(0 * 10.0)/10.0 + ")";
					numDevelopmentLabels.get(c).setText(numDevelopmentCacheString);
				}
				
				double newTotalArea = Math.round(c.getTotalArea() * 10.0)/10.0;
				if (totalAreaCaches.get(c) != newTotalArea) {
					totalAreaCaches.put(c, newTotalArea);
					totalAreaLabels.get(c).setText(newTotalArea + " SM");
				}
				
				double newAreaPerPerson = Math.round(newTotalArea / newPop * 10.0)/10.0;			
				if (areaPerPersonCaches.get(c) != newAreaPerPerson) {
					areaPerPersonCaches.put(c, newAreaPerPerson);
					areaPerPersonLabels.get(c).setText(newAreaPerPerson + " SM");
				}
				
				// Set up the tooltip for the total area
				totalAreaLabels.get(c).setToolTipText(
						generateZoneAreaToolTip(c.getZones()));
			}
		}
	}
	
	/**
	 * Generates a tool tip describing a Crop Spec.
	 * 
	 * @param cs
	 * @return
	 */
	private String generateZoneAreaToolTip(Set<Zone> zoneSet) {
		List<Zone> zonelist = new ArrayList<>(zoneSet);
		Collections.sort(zonelist, Comparator.comparing(z -> z.getZoneType().getName()));
		
		StringBuilder result = new StringBuilder();
		
		result.append(HTML);
			
		for (Zone z: zonelist) {
			result.append(z.getZoneType().getName()).append(COLON)
				.append(Math.round(z.getArea() * 10.0)/10.0).append(SM).append(BR);
		}
		
		return result.append(END_HTML).toString();
	}

	/**
	 * Creates the commander briefing panel that shows the top actionable priorities.
	 */
	private void createBriefingPanel() {
		JPanel briefingPanel = new JPanel(new BorderLayout(8, 8));
		briefingPanel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(BRIEFING_TAB, briefingPanel);

		JPanel summaryPanel = new JPanel(new BorderLayout(8, 8));
		briefingPanel.add(summaryPanel, BorderLayout.NORTH);

		briefingSummaryLabel = new JLabel("Top actions");
		StyleManager.applySubHeading(briefingSummaryLabel);
		summaryPanel.add(briefingSummaryLabel, BorderLayout.NORTH);

		AttributePanel moralePanel = new AttributePanel(2, 2);
		moralePanel.setBorder(BorderFactory.createTitledBorder("Morale & Cohesion"));
		briefingMoraleLabel = moralePanel.addTextField("Avg morale", "0.0%",
				"Settlement-wide morale from workload, sleep, crowding, social compatibility and leadership.");
		briefingCohesionLabel = moralePanel.addTextField("Cohesion", "0.0%",
				"Social cohesion signal from relationship quality and leadership trust.");
		briefingProductivityLabel = moralePanel.addTextField("Productivity effect", "+0.0%",
				"Average morale-driven modifier applied to colonist performance.");
		briefingMistakeRateLabel = moralePanel.addTextField("Mistake-rate effect", "+0.0%",
				"Average morale-driven modifier applied to accident chance.");
		summaryPanel.add(moralePanel, BorderLayout.CENTER);

		JPanel signalPanel = new JPanel(new GridLayout(1, 5, 6, 0));
		signalPanel.setBorder(BorderFactory.createTitledBorder("Live System Signals"));
		briefingPowerChip = createSignalChip("Power");
		briefingOxygenChip = createSignalChip("Oxygen");
		briefingFoodChip = createSignalChip("Food");
		briefingMaintenanceChip = createSignalChip("Maint");
		briefingIncidentChip = createSignalChip("Incident");
		signalPanel.add(briefingPowerChip);
		signalPanel.add(briefingOxygenChip);
		signalPanel.add(briefingFoodChip);
		signalPanel.add(briefingMaintenanceChip);
		signalPanel.add(briefingIncidentChip);
		summaryPanel.add(signalPanel, BorderLayout.SOUTH);

		JPanel actionsPanel = new JPanel();
		actionsPanel.setLayout(new BoxLayout(actionsPanel, BoxLayout.Y_AXIS));
		briefingPanel.add(actionsPanel, BorderLayout.CENTER);

		for (int i = 0; i < BRIEFING_ACTION_COUNT; i++) {
			JPanel rowPanel = new JPanel(new BorderLayout(8, 4));
			rowPanel.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createTitledBorder("Priority " + (i + 1)),
					new EmptyBorder(5, 8, 5, 8)));

			JLabel actionLabel = new JLabel();
			actionLabel.setVerticalAlignment(SwingConstants.TOP);
			briefingActionLabels[i] = actionLabel;
			rowPanel.add(actionLabel, BorderLayout.CENTER);

			JButton actionButton = new JButton("Open");
			briefingActionButtons[i] = actionButton;
			rowPanel.add(actionButton, BorderLayout.EAST);

			actionsPanel.add(rowPanel);
		}
	}

	/**
	 * Creates a single daily objective card to focus commander decisions.
	 */
	private void createObjectivePanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(OBJECTIVE_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		objectiveSummaryLabel = new JLabel("Daily objective");
		StyleManager.applySubHeading(objectiveSummaryLabel);
		topPanel.add(objectiveSummaryLabel, BorderLayout.NORTH);

		objectiveStatusLabel = new JLabel("Status: Active");
		topPanel.add(objectiveStatusLabel, BorderLayout.CENTER);

		JPanel objectiveCard = new JPanel(new BorderLayout(8, 8));
		objectiveCard.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createTitledBorder("Today's Objective"),
				new EmptyBorder(8, 8, 8, 8)));
		panel.add(objectiveCard, BorderLayout.CENTER);

		objectiveTitleLabel = new JLabel();
		objectiveTitleLabel.setVerticalAlignment(SwingConstants.TOP);
		objectiveCard.add(objectiveTitleLabel, BorderLayout.NORTH);

		objectiveDetailLabel = new JLabel();
		objectiveDetailLabel.setVerticalAlignment(SwingConstants.TOP);
		objectiveCard.add(objectiveDetailLabel, BorderLayout.CENTER);

		JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		objectiveCard.add(actionPanel, BorderLayout.SOUTH);

		objectiveOpenButton = new JButton("Open");
		objectiveOpenButton.addActionListener(e -> {
			if ((currentObjective != null) && (currentObjective.navigationAction != null)) {
				currentObjective.navigationAction.run();
			}
		});
		actionPanel.add(objectiveOpenButton);

		objectiveCompleteButton = new JButton("Mark Complete");
		objectiveCompleteButton.addActionListener(e -> {
			objectiveCompleted = true;
			updateObjectivePanel();
		});
		actionPanel.add(objectiveCompleteButton);
	}

	private void updateObjectivePanel() {
		if ((objectiveSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		int missionSol = masterClock.getMarsTime().getMissionSol();
		if ((currentObjective == null) || (missionSol != objectiveMissionSol)) {
			currentObjective = pickObjectiveForSol(missionSol);
			objectiveMissionSol = missionSol;
			objectiveCompleted = false;
		}

		objectiveSummaryLabel.setText("Daily objective for " + settlement.getName() + " | Sol " + missionSol);
		if (objectiveCompleted) {
			objectiveStatusLabel.setText("Status: Completed");
			objectiveStatusLabel.setForeground(new Color(34, 124, 72));
		}
		else {
			objectiveStatusLabel.setText("Status: Active");
			objectiveStatusLabel.setForeground(new Color(168, 92, 0));
		}

		if (currentObjective == null) {
			objectiveTitleLabel.setText("<html><b>No objective generated.</b></html>");
			objectiveDetailLabel.setText("Try again next tick.");
			objectiveOpenButton.setEnabled(false);
			objectiveCompleteButton.setEnabled(false);
			return;
		}

		objectiveTitleLabel.setText("<html><b>[" + currentObjective.priority + "] " + currentObjective.title + "</b></html>");
		objectiveDetailLabel.setText("<html>" + currentObjective.detail
				+ "<br><br><i>Focus bonus:</i> completing one objective per sol helps keep strategy coherent.</html>");

		objectiveOpenButton.setText(currentObjective.navigationLabel);
		objectiveOpenButton.setEnabled(true);
		objectiveCompleteButton.setEnabled(!objectiveCompleted);
	}

	private BriefingAction pickObjectiveForSol(int missionSol) {
		List<BriefingAction> actions = buildBriefingActions();
		if (actions.isEmpty()) {
			return null;
		}

		int candidateCount = Math.min(3, actions.size());
		int seed = (settlement.getName().hashCode() * 31) + missionSol;
		BriefingAction selected = actions.get(Math.floorMod(seed, candidateCount));

		if (selected.priority < 10) {
			return new BriefingAction(
					"Run a strategic What-If check",
					"Risk is currently low. Use the What-If planner to test aggressive growth policies before committing.",
					12,
					"Open What-If",
					this::openWhatIfFocus);
		}

		return selected;
	}

	/**
	 * Creates an emergency drill simulator panel for quick resilience checks.
	 */
	private void createDrillPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(DRILL_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		drillSummaryLabel = new JLabel("Emergency drill simulator");
		StyleManager.applySubHeading(drillSummaryLabel);
		topPanel.add(drillSummaryLabel, BorderLayout.NORTH);

		AttributePanel resultPanel = new AttributePanel(2, 1);
		resultPanel.setBorder(BorderFactory.createTitledBorder("Readiness Result"));
		drillScoreLabel = resultPanel.addTextField("Score", "-", "0-100 readiness score for selected drill scenario.");
		drillVerdictLabel = resultPanel.addTextField("Verdict", "-", null);
		topPanel.add(resultPanel, BorderLayout.CENTER);

		JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
		controls.setBorder(BorderFactory.createTitledBorder("Scenario"));
		drillTypeCombo = new JComboBox<>(DrillType.values());
		drillTypeCombo.setToolTipText("Choose a stress scenario and run a preparedness drill.");
		controls.add(drillTypeCombo);

		drillRunButton = new JButton("Run Drill");
		drillRunButton.setToolTipText("Simulates scenario readiness from live colony metrics.");
		drillRunButton.addActionListener(e -> runSelectedDrill());
		controls.add(drillRunButton);

		drillOpenFocusButton = new JButton("Open Focus");
		drillOpenFocusButton.addActionListener(e -> {
			if ((lastDrillReport != null) && (lastDrillReport.focusAction != null)) {
				lastDrillReport.focusAction.run();
			}
		});
		controls.add(drillOpenFocusButton);

		topPanel.add(controls, BorderLayout.SOUTH);

		drillBreakdownArea = new JTextArea(10, 42);
		drillBreakdownArea.setEditable(false);
		drillBreakdownArea.setLineWrap(true);
		drillBreakdownArea.setWrapStyleWord(true);
		drillBreakdownArea.setToolTipText("Shows component readiness and weakest links for the selected drill.");
		panel.add(new JScrollPane(drillBreakdownArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);
	}

	private void runSelectedDrill() {
		if (settlement == null) {
			return;
		}

		DrillType selected = (drillTypeCombo != null && drillTypeCombo.getSelectedItem() instanceof DrillType dt)
				? dt
				: DrillType.POWER_BLACKOUT;
		lastDrillReport = runEmergencyDrill(selected);
		updateDrillPanel();
	}

	private void updateDrillPanel() {
		if ((drillSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		drillSummaryLabel.setText("Emergency drill simulator for " + settlement.getName()
				+ " | Sol " + masterClock.getMarsTime().getMissionSol());

		if (lastDrillReport == null) {
			drillScoreLabel.setText("-");
			drillVerdictLabel.setText("Run a drill");
			drillVerdictLabel.setForeground(Color.DARK_GRAY);
			drillBreakdownArea.setText("Select a scenario and click Run Drill to assess preparedness.");
			drillOpenFocusButton.setEnabled(false);
			drillOpenFocusButton.setText("Open Focus");
			return;
		}

		drillScoreLabel.setText(lastDrillReport.readinessScore + "/100");
		drillVerdictLabel.setText(lastDrillReport.verdict);
		drillBreakdownArea.setText(lastDrillReport.summary + "\n\n" + lastDrillReport.breakdown);
		drillBreakdownArea.setCaretPosition(0);
		drillOpenFocusButton.setText(lastDrillReport.focusLabel);
		drillOpenFocusButton.setEnabled(true);

		if (lastDrillReport.readinessScore >= 80) {
			drillVerdictLabel.setForeground(new Color(34, 124, 72));
		}
		else if (lastDrillReport.readinessScore >= 65) {
			drillVerdictLabel.setForeground(new Color(90, 120, 0));
		}
		else if (lastDrillReport.readinessScore >= 45) {
			drillVerdictLabel.setForeground(new Color(168, 92, 0));
		}
		else {
			drillVerdictLabel.setForeground(new Color(165, 32, 32));
		}
	}

	private DrillReport runEmergencyDrill(DrillType type) {
		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double shortfall = Math.max(0D, (required - generated) / required);
		double storageRatio = clamp(stored / capacity, 0D, 1D);

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID) / citizens);
		double foodPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID) / citizens);

		var buildingSet = settlement.getBuildingManager().getBuildingSet();
		int malfunctioning = 0;
		for (Building b : buildingSet) {
			if (b.getMalfunctionManager().hasMalfunction()) {
				malfunctioning++;
			}
		}
		double malfunctionRatio = (buildingSet.isEmpty() ? 0D : malfunctioning / (double) buildingSet.size());

		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));

		MoraleSnapshot morale = collectMoraleSnapshot();
		var chains = settlement.getIncidentChainManager();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);
		int activeChains = chains.getActiveChainCount();

		double powerScore = clamp(100D - ((shortfall * .7D
				+ Math.max(0D, (.55D - storageRatio) / .55D) * .3D) * 100D), 0D, 100D);
		double lifeSupportScore = clamp(100D - ((Math.max(0D, (10D - oxygenPerCitizen) / 10D) * .55D
				+ Math.max(0D, (6D - foodPerCitizen) / 6D) * .45D) * 100D), 0D, 100D);
		double repairScore = clamp(100D - ((clamp(maintenanceBacklog / 40D, 0D, 1D) * .6D
				+ malfunctionRatio * .4D) * 100D), 0D, 100D);
		double crewScore = clamp(100D - ((Math.max(0D, (.62D - morale.averageMorale) / .62D) * .45D
				+ Math.max(0D, (.6D - morale.cohesion) / .6D) * .3D
				+ Math.max(0D, morale.averageMistakeModifier - 1D) * .25D) * 100D), 0D, 100D);
		double incidentScore = clamp(100D - ((severity * .7D + Math.min(1D, activeChains / 4D) * .3D) * 100D),
				0D, 100D);

		double score = switch (type) {
			case POWER_BLACKOUT -> (powerScore * .5D) + (repairScore * .2D) + (crewScore * .2D)
					+ (lifeSupportScore * .1D);
			case DUST_STORM -> (powerScore * .35D) + (lifeSupportScore * .3D) + (incidentScore * .2D)
					+ (crewScore * .15D);
			case OXYGEN_LEAK -> (lifeSupportScore * .5D) + (repairScore * .2D) + (crewScore * .2D)
					+ (powerScore * .1D);
			case MASS_CASUALTY -> (crewScore * .4D) + (repairScore * .3D) + (incidentScore * .1D)
					+ (powerScore * .1D) + (lifeSupportScore * .1D);
		};

		int readinessScore = (int) Math.round(clamp(score, 0D, 100D));
		String verdict = (readinessScore >= 80 ? "READY"
				: readinessScore >= 65 ? "MANAGEABLE"
				: readinessScore >= 45 ? "RISKY"
				: "CRITICAL");

		String summary = type + " drill: score " + readinessScore + "/100 (" + verdict + ").";
		String breakdown = "Power readiness: " + formatOneDecimal(powerScore) + "/100"
				+ " | shortfall " + formatPercent1(shortfall) + ", battery " + formatPercent1(storageRatio) + "\n"
				+ "Life support readiness: " + formatOneDecimal(lifeSupportScore) + "/100"
				+ " | O2 " + formatOneDecimal(oxygenPerCitizen) + " kg/person, food "
				+ formatOneDecimal(foodPerCitizen) + " kg/person\n"
				+ "Repair readiness: " + formatOneDecimal(repairScore) + "/100"
				+ " | maint backlog " + formatOneDecimal(maintenanceBacklog)
				+ " msol, malfunctions " + malfunctioning + "/" + buildingSet.size() + "\n"
				+ "Crew readiness: " + formatOneDecimal(crewScore) + "/100"
				+ " | morale " + formatPercent1(morale.averageMorale) + ", cohesion "
				+ formatPercent1(morale.cohesion) + ", mistakes "
				+ formatSignedPercent(morale.averageMistakeModifier - 1D) + "\n"
				+ "Incident readiness: " + formatOneDecimal(incidentScore) + "/100"
				+ " | active chains " + activeChains + ", severity " + formatPercent1(severity);

		String weakest = "Power";
		double weakestScore = powerScore;
		if (lifeSupportScore < weakestScore) {
			weakest = "Life Support";
			weakestScore = lifeSupportScore;
		}
		if (repairScore < weakestScore) {
			weakest = "Repairs";
			weakestScore = repairScore;
		}
		if (crewScore < weakestScore) {
			weakest = "Crew";
			weakestScore = crewScore;
		}
		if (incidentScore < weakestScore) {
			weakest = "Incidents";
			weakestScore = incidentScore;
		}

		String focusLabel;
		Runnable focusAction;
		switch (weakest) {
			case "Life Support" -> {
				focusLabel = "Open Agriculture";
				focusAction = this::openAgricultureFocus;
			}
			case "Repairs" -> {
				focusLabel = "Open Repairs";
				focusAction = () -> openRepairFocus(null);
			}
			case "Crew" -> {
				focusLabel = "Open Settlement";
				focusAction = this::openSettlementDetailsFocus;
			}
			case "Incidents" -> {
				focusLabel = "Open Incidents";
				focusAction = this::openIncidentFocus;
			}
			case "Power" -> {
				focusLabel = "Open Resource Tab";
				focusAction = this::openResourceFocus;
			}
			default -> {
				focusLabel = "Open Resource Tab";
				focusAction = this::openResourceFocus;
			}
		}

		String weaknessLine = "\n\nWeakest area: " + weakest + " (" + formatOneDecimal(weakestScore)
				+ "/100). Prioritize this before expansion.";

		return new DrillReport(type, readinessScore, verdict, summary, breakdown + weaknessLine, focusLabel, focusAction);
	}

	/**
	 * Creates a trend radar panel to surface direction changes early.
	 */
	private void createTrendPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(TREND_TAB, panel);

		trendSummaryLabel = new JLabel("Trend radar");
		StyleManager.applySubHeading(trendSummaryLabel);
		panel.add(trendSummaryLabel, BorderLayout.NORTH);

		JPanel metricsPanel = new JPanel(new GridLayout(5, 1, 0, 6));
		metricsPanel.setBorder(BorderFactory.createTitledBorder("Direction vs Previous Sample"));
		trendPowerLabel = new JLabel();
		trendOxygenLabel = new JLabel();
		trendFoodLabel = new JLabel();
		trendMoraleLabel = new JLabel();
		trendMaintenanceLabel = new JLabel();
		metricsPanel.add(trendPowerLabel);
		metricsPanel.add(trendOxygenLabel);
		metricsPanel.add(trendFoodLabel);
		metricsPanel.add(trendMoraleLabel);
		metricsPanel.add(trendMaintenanceLabel);
		panel.add(metricsPanel, BorderLayout.CENTER);

		trendAdviceArea = new JTextArea(7, 40);
		trendAdviceArea.setEditable(false);
		trendAdviceArea.setLineWrap(true);
		trendAdviceArea.setWrapStyleWord(true);
		trendAdviceArea.setToolTipText("Highlights negative trend shifts before they become full incidents.");
		panel.add(new JScrollPane(trendAdviceArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.SOUTH);
	}

	private void updateTrendPanel() {
		if ((trendSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		var now = masterClock.getMarsTime();
		trendSummaryLabel.setText("Trend radar for " + settlement.getName()
				+ " | " + now.getTruncatedDateTimeStamp());

		TrendSnapshot current = collectTrendSnapshot();
		if (lastTrendSnapshot == null) {
			lastTrendSnapshot = current;
			updateTrendMetric(trendPowerLabel, "Power buffer", current.batteryPercent, "%", 0D, 0D, true);
			updateTrendMetric(trendOxygenLabel, "Oxygen reserve", current.oxygenPerCitizen, "kg/person", 0D, 0D, true);
			updateTrendMetric(trendFoodLabel, "Food reserve", current.foodPerCitizen, "kg/person", 0D, 0D, true);
			updateTrendMetric(trendMoraleLabel, "Morale", current.moralePercent, "%", 0D, 0D, true);
			updateTrendMetric(trendMaintenanceLabel, "Maintenance backlog", current.maintenanceBacklog, "msol", 0D, 0D, false);
			trendAdviceArea.setText("Collecting baseline. Trend deltas appear on next update.");
			return;
		}

		double dPower = current.batteryPercent - lastTrendSnapshot.batteryPercent;
		double dOxygen = current.oxygenPerCitizen - lastTrendSnapshot.oxygenPerCitizen;
		double dFood = current.foodPerCitizen - lastTrendSnapshot.foodPerCitizen;
		double dMorale = current.moralePercent - lastTrendSnapshot.moralePercent;
		double dMaintenance = current.maintenanceBacklog - lastTrendSnapshot.maintenanceBacklog;

		updateTrendMetric(trendPowerLabel, "Power buffer", current.batteryPercent, "%", dPower, 1.2D, true);
		updateTrendMetric(trendOxygenLabel, "Oxygen reserve", current.oxygenPerCitizen, "kg/person", dOxygen, .15D, true);
		updateTrendMetric(trendFoodLabel, "Food reserve", current.foodPerCitizen, "kg/person", dFood, .10D, true);
		updateTrendMetric(trendMoraleLabel, "Morale", current.moralePercent, "%", dMorale, .35D, true);
		updateTrendMetric(trendMaintenanceLabel, "Maintenance backlog", current.maintenanceBacklog, "msol",
				dMaintenance, .40D, false);

		List<String> alerts = new ArrayList<>(6);
		if ((current.batteryPercent < 45D) || (dPower < -1.5D)) {
			alerts.add("Power trend is weakening. Prioritize generation and reserve stability.");
		}
		if ((current.oxygenPerCitizen < 10D) || (dOxygen < -.20D)) {
			alerts.add("Oxygen reserve is trending down. Stabilize life-support throughput.");
		}
		if ((current.foodPerCitizen < 6D) || (dFood < -.12D)) {
			alerts.add("Food buffer is eroding. Increase farming output or ration demand.");
		}
		if ((current.moralePercent < 60D) || (dMorale < -.60D)) {
			alerts.add("Morale momentum is negative. Reduce pressure and increase recovery support.");
		}
		if ((current.maintenanceBacklog > 18D) || (dMaintenance > .45D)) {
			alerts.add("Maintenance backlog is climbing. Reprioritize technician time and spares.");
		}

		if (alerts.isEmpty()) {
			trendAdviceArea.setText("No immediate negative direction detected. Continue monitoring before scaling up.");
		}
		else {
			StringBuilder text = new StringBuilder("Early warning signals:\n");
			for (String alert : alerts) {
				text.append(" - ").append(alert).append('\n');
			}
			trendAdviceArea.setText(text.toString());
		}

		lastTrendSnapshot = current;
	}

	private TrendSnapshot collectTrendSnapshot() {
		var grid = settlement.getPowerGrid();
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double batteryPercent = clamp((stored / capacity) * 100D, 0D, 100D);

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID) / citizens);
		double foodPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID) / citizens);
		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));

		MoraleSnapshot morale = collectMoraleSnapshot();
		double moralePercent = clamp(morale.averageMorale * 100D, 0D, 100D);

		return new TrendSnapshot(batteryPercent, oxygenPerCitizen, foodPerCitizen, moralePercent, maintenanceBacklog);
	}

	private void updateTrendMetric(JLabel label, String name, double value, String unit, double delta,
			double stableThreshold, boolean higherIsBetter) {
		boolean stable = Math.abs(delta) <= stableThreshold;
		String direction;
		Color color;
		if (stable) {
			direction = "STABLE";
			color = new Color(92, 92, 92);
		}
		else {
			boolean improving = (higherIsBetter ? delta > 0D : delta < 0D);
			direction = (improving ? "IMPROVING" : "WORSENING");
			color = (improving ? new Color(34, 124, 72) : new Color(165, 32, 32));
		}

		label.setForeground(color);
		label.setText(name + ": " + formatValue(value, unit)
				+ " (" + direction + ", " + formatSignedDelta(delta, unit) + ")");
	}

	private static String formatValue(double value, String unit) {
		if ("%".equals(unit)) {
			return String.format(Locale.US, "%.1f%%", value);
		}
		return String.format(Locale.US, "%.1f %s", value, unit);
	}

	private static String formatSignedDelta(double delta, String unit) {
		if ("%".equals(unit)) {
			return String.format(Locale.US, "%+.1f%%", delta);
		}
		return String.format(Locale.US, "%+.1f %s", delta, unit);
	}

	/**
	 * Creates a supply runway panel to estimate survivability buffers and growth headroom.
	 */
	private void createRunwayPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(RUNWAY_TAB, panel);

		runwaySummaryLabel = new JLabel("Supply runway");
		StyleManager.applySubHeading(runwaySummaryLabel);
		panel.add(runwaySummaryLabel, BorderLayout.NORTH);

		AttributePanel values = new AttributePanel(3, 2);
		values.setBorder(BorderFactory.createTitledBorder("Estimated Buffer Horizon"));
		runwayPowerLabel = values.addTextField("Power runway", "-", "Estimated sols until power buffer is depleted.");
		runwayOxygenLabel = values.addTextField("Oxygen runway", "-", "Estimated sols of oxygen reserve at current deficit.");
		runwayFoodLabel = values.addTextField("Food runway", "-", "Estimated sols of food reserve at current deficit.");
		runwayMaintenanceLabel = values.addTextField("Maintenance runway", "-", "Estimated sols before backlog reaches critical load.");
		runwayGrowthLabel = values.addTextField("Safe growth headroom", "-", "Approximate additional citizens supported by current buffers.");
		panel.add(values, BorderLayout.CENTER);

		JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		runwayFocusButton = new JButton("Open Focus");
		runwayFocusButton.addActionListener(e -> {
			if (runwayFocusAction != null) {
				runwayFocusAction.run();
			}
		});
		actionPanel.add(runwayFocusButton);
		panel.add(actionPanel, BorderLayout.SOUTH);
	}

	private void updateRunwayPanel() {
		if ((runwaySummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		runwaySummaryLabel.setText("Supply runway for " + settlement.getName()
				+ " | " + masterClock.getMarsTime().getTruncatedDateTimeStamp());

		var grid = settlement.getPowerGrid();
		int citizens = Math.max(1, settlement.getNumCitizens());
		double required = Math.max(0D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double powerShortfallRatio = (required > 0D ? Math.max(0D, (required - generated) / required) : 0D);
		double powerRunwaySols = estimatePowerRunwaySols(storageRatio, powerShortfallRatio);

		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double foodPerCitizen = foodStored / citizens;

		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double oxygenSupply = Math.max(0D, readSupplyScore(ResourceUtil.OXYGEN_ID));
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double foodSupply = Math.max(0D, readSupplyScore(ResourceUtil.FOOD_ID));
		double oxygenDeficitRatio = Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand);
		double foodDeficitRatio = Math.max(0D, (foodDemand - foodSupply) / foodDemand);

		double oxygenRunwaySols = estimateResourceRunwaySols(oxygenPerCitizen, oxygenDeficitRatio, .9D);
		double foodRunwaySols = estimateResourceRunwaySols(foodPerCitizen, foodDeficitRatio, .55D);

		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));
		MoraleSnapshot morale = collectMoraleSnapshot();
		double backlogDeltaPerSol = (2.4D * morale.averageMistakeModifier)
				- (2.6D * morale.averageProductivityModifier);
		double maintenanceRunwaySols = estimateBacklogRunwaySols(maintenanceBacklog, backlogDeltaPerSol, 25D);

		int popCapacity = Math.max(1, settlement.getPopulationCapacity());
		double perCitizenPower = Math.max(.5D, required / citizens);
		double powerSupported = (perCitizenPower > 0D ? generated / perCitizenPower : citizens);
		double oxygenSupported = oxygenStored / 10D;
		double foodSupported = foodStored / 6D;
		int safeSupported = (int) Math.floor(Math.min(popCapacity,
				Math.min(powerSupported, Math.min(oxygenSupported, foodSupported))));
		int growthHeadroom = safeSupported - citizens;

		runwayPowerLabel.setText(formatRunway(powerRunwaySols)
				+ " (shortfall " + formatPercent1(powerShortfallRatio)
				+ ", battery " + formatPercent(storageRatio) + ")");
		runwayOxygenLabel.setText(formatRunway(oxygenRunwaySols)
				+ " (" + formatOneDecimal(oxygenPerCitizen) + " kg/person)");
		runwayFoodLabel.setText(formatRunway(foodRunwaySols)
				+ " (" + formatOneDecimal(foodPerCitizen) + " kg/person)");
		runwayMaintenanceLabel.setText(formatRunway(maintenanceRunwaySols)
				+ " (backlog " + formatOneDecimal(maintenanceBacklog) + " msol)");
		runwayGrowthLabel.setText((growthHeadroom >= 0 ? "+" : "") + growthHeadroom
				+ " citizens (" + safeSupported + " supported / " + citizens + " current)");

		colorizeRunwayLabel(runwayPowerLabel, powerRunwaySols);
		colorizeRunwayLabel(runwayOxygenLabel, oxygenRunwaySols);
		colorizeRunwayLabel(runwayFoodLabel, foodRunwaySols);
		colorizeRunwayLabel(runwayMaintenanceLabel, maintenanceRunwaySols);
		runwayGrowthLabel.setForeground(growthHeadroom >= 0 ? new Color(34, 124, 72) : new Color(165, 32, 32));

		String weakest = "Power";
		double weakestRunway = normalizedRunway(powerRunwaySols);
		runwayFocusAction = this::openResourceFocus;

		if (normalizedRunway(oxygenRunwaySols) < weakestRunway) {
			weakest = "Oxygen";
			weakestRunway = normalizedRunway(oxygenRunwaySols);
			runwayFocusAction = this::openAgricultureFocus;
		}
		if (normalizedRunway(foodRunwaySols) < weakestRunway) {
			weakest = "Food";
			weakestRunway = normalizedRunway(foodRunwaySols);
			runwayFocusAction = this::openAgricultureFocus;
		}
		if (normalizedRunway(maintenanceRunwaySols) < weakestRunway) {
			weakest = "Maintenance";
			weakestRunway = normalizedRunway(maintenanceRunwaySols);
			runwayFocusAction = () -> openRepairFocus(null);
		}

		if (growthHeadroom < 0) {
			runwayFocusButton.setText("Open Settlement");
			runwayFocusAction = this::openSettlementDetailsFocus;
		}
		else {
			runwayFocusButton.setText("Focus: " + weakest);
		}
		runwayFocusButton.setEnabled(true);
	}

	private static double estimatePowerRunwaySols(double storageRatio, double shortfallRatio) {
		if (shortfallRatio <= .001D) {
			return Double.POSITIVE_INFINITY;
		}
		return clamp((storageRatio / shortfallRatio) * 1.8D, 0D, 99D);
	}

	private static double estimateResourceRunwaySols(double reservePerCitizen, double deficitRatio,
			double baselineUsePerSol) {
		if (deficitRatio <= .001D) {
			return Double.POSITIVE_INFINITY;
		}
		double burnPerSol = Math.max(.2D, deficitRatio * baselineUsePerSol);
		return clamp(reservePerCitizen / burnPerSol, 0D, 99D);
	}

	private static double estimateBacklogRunwaySols(double backlog, double backlogDeltaPerSol, double criticalBacklog) {
		if (backlog >= criticalBacklog) {
			return 0D;
		}
		if (backlogDeltaPerSol <= 0D) {
			return Double.POSITIVE_INFINITY;
		}
		return clamp((criticalBacklog - backlog) / backlogDeltaPerSol, 0D, 99D);
	}

	private static double normalizedRunway(double runwaySols) {
		return (Double.isFinite(runwaySols) ? runwaySols : 99D);
	}

	private static String formatRunway(double runwaySols) {
		if (!Double.isFinite(runwaySols)) {
			return "Stable (99+ sols)";
		}
		if (runwaySols < .1D) {
			return "<0.1 sol";
		}
		return String.format(Locale.US, "%.1f sols", runwaySols);
	}

	private static void colorizeRunwayLabel(JLabel label, double runwaySols) {
		if (!Double.isFinite(runwaySols)) {
			label.setForeground(new Color(34, 124, 72));
			return;
		}
		if (runwaySols >= 8D) {
			label.setForeground(new Color(34, 124, 72));
		}
		else if (runwaySols >= 4D) {
			label.setForeground(new Color(90, 120, 0));
		}
		else if (runwaySols >= 2D) {
			label.setForeground(new Color(168, 92, 0));
		}
		else {
			label.setForeground(new Color(165, 32, 32));
		}
	}

	/**
	 * Refreshes the commander briefing with latest settlement status.
	 */
	private void updateBriefingPanel() {
		if (briefingSummaryLabel == null || settlement == null) {
			return;
		}

		List<BriefingAction> actions = buildBriefingActions();
		briefingSummaryLabel.setText("Top 3 next actions this sol for " + settlement.getName());
		updateMoraleSummary();
		updateBriefingSignalChips();

		for (int i = 0; i < BRIEFING_ACTION_COUNT; i++) {
			BriefingAction action = (i < actions.size() ? actions.get(i) : null);
			updateBriefingRow(i, action);
		}
	}

	private void updateBriefingRow(int index, BriefingAction action) {
		JLabel label = briefingActionLabels[index];
		JButton button = briefingActionButtons[index];

		for (ActionListener listener : button.getActionListeners()) {
			button.removeActionListener(listener);
		}

		if (action == null) {
			label.setText("No high-risk action. Keep building reserves and watch trends.");
			button.setEnabled(false);
			button.setText("Open");
			return;
		}

		label.setText("<html><b>[" + action.priority + "] " + action.title + "</b><br>" + action.detail + "</html>");
		button.setText(action.navigationLabel);
		button.setEnabled(true);
		button.addActionListener(e -> action.navigationAction.run());
	}

	private void updateMoraleSummary() {
		if ((briefingMoraleLabel == null) || (settlement == null)) {
			return;
		}

		MoraleSnapshot snapshot = collectMoraleSnapshot();

		String moraleText = formatPercent1(snapshot.averageMorale);
		String cohesionText = formatPercent1(snapshot.cohesion);
		String productivityText = formatSignedPercent(snapshot.averageProductivityModifier - 1D);
		String mistakeText = formatSignedPercent(snapshot.averageMistakeModifier - 1D);

		briefingMoraleLabel.setText(moraleText);
		briefingCohesionLabel.setText(cohesionText);
		briefingProductivityLabel.setText(productivityText);
		briefingMistakeRateLabel.setText(mistakeText);

		int crowding = Math.max(0, settlement.getIndoorPeopleCount() - settlement.getPopulationCapacity());
		int capacity = Math.max(1, settlement.getPopulationCapacity());
		double crowdingRatio = crowding / (double) capacity;
		int rotationSols = (settlement.getShiftManager() != null ? settlement.getShiftManager().getRotationSols() : 0);
		int leaveCap = (settlement.getShiftManager() != null ? settlement.getShiftManager().getMaxOnLeave() : 0);

		String productivityTooltip = HTML
				+ "Average morale-driven productivity modifier: "
				+ formatMultiplier(snapshot.averageProductivityModifier) + BR
				+ "Current impact on work speed/performance: "
				+ productivityText + BR
				+ "Primary drivers: workload pressure, sleep debt, crowding, social compatibility, leadership, recreation."
				+ END_HTML;
		String mistakeTooltip = HTML
				+ "Average morale-driven mistake-rate modifier: "
				+ formatMultiplier(snapshot.averageMistakeModifier) + BR
				+ "Current impact on accident chance: "
				+ mistakeText + BR
				+ "Higher than 0% means more mistakes; lower than 0% means fewer mistakes."
				+ END_HTML;
		String moraleTooltip = HTML
				+ "Average morale " + moraleText + " and cohesion " + cohesionText + "." + BR
				+ "Crowding: " + crowding + "/" + capacity + " over capacity ("
				+ formatPercent1(crowdingRatio) + ")." + BR
				+ "Shift policy: rotation every " + rotationSols + " sols, leave cap "
				+ leaveCap + "%." + BR
				+ "Average retention pressure: " + formatPercent1(snapshot.averageRetentionPressure) + "."
				+ END_HTML;

		briefingMoraleLabel.setToolTipText(moraleTooltip);
		briefingCohesionLabel.setToolTipText(moraleTooltip);
		briefingProductivityLabel.setToolTipText(productivityTooltip);
		briefingMistakeRateLabel.setToolTipText(mistakeTooltip);
	}

	private JLabel createSignalChip(String name) {
		JLabel chip = new JLabel(name + ": --", SwingConstants.CENTER);
		chip.setOpaque(true);
		chip.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(new Color(130, 130, 130)),
				new EmptyBorder(4, 6, 4, 6)));
		chip.setBackground(new Color(236, 236, 236));
		chip.setForeground(new Color(40, 40, 40));
		return chip;
	}

	private void updateBriefingSignalChips() {
		if ((briefingPowerChip == null) || (settlement == null)) {
			return;
		}

		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);
		double powerRisk = clamp((shortfallRatio * .65D)
				+ (Math.max(0D, (.55D - storageRatio) / .55D) * .35D), 0D, 1D);
		updateSignalChip(briefingPowerChip, "Power", formatPercent(storageRatio) + " batt", powerRisk,
				HTML + "Supply " + formatOneDecimal(generated) + "/" + formatOneDecimal(required) + " kW, shortfall "
						+ formatPercent1(shortfallRatio) + "." + END_HTML);

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double oxygenSupply = Math.max(0D, readSupplyScore(ResourceUtil.OXYGEN_ID));
		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double oxygenGap = Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand);
		double oxygenRisk = clamp((oxygenGap * .65D) + (Math.max(0D, (10D - oxygenPerCitizen) / 10D) * .35D), 0D, 1D);
		updateSignalChip(briefingOxygenChip, "Oxygen", formatOneDecimal(oxygenPerCitizen) + " kg/p", oxygenRisk,
				HTML + "Reserve " + formatOneDecimal(oxygenStored) + " kg, supply "
						+ formatOneDecimal(oxygenSupply) + ", demand " + formatOneDecimal(oxygenDemand) + "." + END_HTML);

		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double foodPerCitizen = foodStored / citizens;
		double foodSupply = Math.max(0D, readSupplyScore(ResourceUtil.FOOD_ID));
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double foodGap = Math.max(0D, (foodDemand - foodSupply) / foodDemand);
		double foodRisk = clamp((foodGap * .6D) + (Math.max(0D, (6D - foodPerCitizen) / 6D) * .4D), 0D, 1D);
		updateSignalChip(briefingFoodChip, "Food", formatOneDecimal(foodPerCitizen) + " kg/p", foodRisk,
				HTML + "Reserve " + formatOneDecimal(foodStored) + " kg, supply "
						+ formatOneDecimal(foodSupply) + ", demand " + formatOneDecimal(foodDemand) + "." + END_HTML);

		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));
		double maintenanceRisk = clamp(maintenanceBacklog / 25D, 0D, 1D);
		updateSignalChip(briefingMaintenanceChip, "Maint", formatOneDecimal(maintenanceBacklog) + " msol",
				maintenanceRisk, HTML + "Maintenance backlog pressure. Target under 10 msol for stable operations."
						+ END_HTML);

		var chains = settlement.getIncidentChainManager();
		int activeChains = chains.getActiveChainCount();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);
		double incidentRisk = clamp((severity * .75D) + ((Math.min(3, activeChains) / 3D) * .25D), 0D, 1D);
		updateSignalChip(briefingIncidentChip, "Incident", activeChains + " / " + formatPercent1(severity),
				incidentRisk, HTML + "Active chains " + activeChains + ", severity " + formatPercent1(severity) + "."
						+ END_HTML);
	}

	private static void updateSignalChip(JLabel chip, String name, String value, double risk, String tooltip) {
		if (chip == null) {
			return;
		}

		double boundedRisk = clamp(risk, 0D, 1D);
		chip.setText(name + ": " + value);
		chip.setToolTipText(tooltip);
		if (boundedRisk >= .66D) {
			chip.setBackground(new Color(255, 210, 210));
			chip.setForeground(new Color(133, 28, 28));
		}
		else if (boundedRisk >= .33D) {
			chip.setBackground(new Color(255, 236, 191));
			chip.setForeground(new Color(118, 72, 0));
		}
		else {
			chip.setBackground(new Color(214, 242, 220));
			chip.setForeground(new Color(22, 95, 45));
		}
	}

	private MoraleSnapshot collectMoraleSnapshot() {
		var dynamics = settlement.getColonistMoraleDynamics();
		double averageMorale = dynamics.getSettlementAverageMorale();
		double cohesion = dynamics.getSettlementCohesion();

		double totalProductivity = 0D;
		double totalMistake = 0D;
		double totalRetention = 0D;
		int count = 0;

		for (Person person : settlement.getAllAssociatedPeople()) {
			if ((person == null) || person.isDeclaredDead()) {
				continue;
			}
			totalProductivity += dynamics.getProductivityModifier(person);
			totalMistake += dynamics.getMistakeRateModifier(person);
			totalRetention += dynamics.getRetentionPressure(person);
			count++;
		}

		if (count <= 0) {
			return new MoraleSnapshot(averageMorale, cohesion, 1D, 1D, 0D);
		}

		return new MoraleSnapshot(averageMorale, cohesion,
				totalProductivity / count, totalMistake / count, totalRetention / count);
	}

	/**
	 * Creates a contingency automation panel for auto-triggering interventions.
	 */
	private void createContingencyPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(CONTINGENCY_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		contingencySummaryLabel = new JLabel("Auto-contingency policies");
		StyleManager.applySubHeading(contingencySummaryLabel);
		topPanel.add(contingencySummaryLabel, BorderLayout.NORTH);

		contingencyStatusLabel = new JLabel("Disabled");
		topPanel.add(contingencyStatusLabel, BorderLayout.SOUTH);

		JPanel policyPanel = new JPanel(new BorderLayout(8, 8));
		policyPanel.setBorder(BorderFactory.createTitledBorder("Policy Toggles & Thresholds"));
		topPanel.add(policyPanel, BorderLayout.CENTER);

		JPanel togglePanel = new JPanel(new GridLayout(3, 1, 0, 4));
		contingencyAutoLoadShedCheck = new JCheckBox("Auto load shedding");
		contingencyAutoLoadShedCheck.setToolTipText("Trigger load-shedding intervention under power stress.");
		contingencyAutoCrewRecoveryCheck = new JCheckBox("Auto crew recovery");
		contingencyAutoCrewRecoveryCheck.setToolTipText("Trigger crew-recovery intervention when morale drops.");
		contingencyAutoMaintenanceCheck = new JCheckBox("Auto maintenance surge");
		contingencyAutoMaintenanceCheck.setToolTipText("Trigger maintenance-surge intervention when backlog spikes.");
		togglePanel.add(contingencyAutoLoadShedCheck);
		togglePanel.add(contingencyAutoCrewRecoveryCheck);
		togglePanel.add(contingencyAutoMaintenanceCheck);
		policyPanel.add(togglePanel, BorderLayout.WEST);

		AttributePanel thresholdPanel = new AttributePanel(2, 2);
		thresholdPanel.setBorder(new EmptyBorder(0, 8, 0, 0));
		contingencyBatteryThresholdSpinner = new JSpinner(new SpinnerNumberModel(35, 10, 80, 1));
		thresholdPanel.addLabelledItem("Battery <= %", contingencyBatteryThresholdSpinner,
				"Load shedding trigger battery threshold.");
		contingencyPowerShortfallSpinner = new JSpinner(new SpinnerNumberModel(20, 5, 95, 1));
		thresholdPanel.addLabelledItem("Power shortfall >= %", contingencyPowerShortfallSpinner,
				"Load shedding trigger shortfall threshold.");
		contingencyMoraleThresholdSpinner = new JSpinner(new SpinnerNumberModel(58, 20, 95, 1));
		thresholdPanel.addLabelledItem("Morale <= %", contingencyMoraleThresholdSpinner,
				"Crew recovery trigger threshold.");
		contingencyBacklogThresholdSpinner = new JSpinner(new SpinnerNumberModel(15, 1, 60, 1));
		thresholdPanel.addLabelledItem("Backlog >= msol", contingencyBacklogThresholdSpinner,
				"Maintenance surge trigger threshold.");
		policyPanel.add(thresholdPanel, BorderLayout.CENTER);

		contingencyLogArea = new JTextArea(11, 44);
		contingencyLogArea.setEditable(false);
		contingencyLogArea.setLineWrap(true);
		contingencyLogArea.setWrapStyleWord(true);
		contingencyLogArea.setToolTipText("Automatic interventions and trigger reasons.");
		panel.add(new JScrollPane(contingencyLogArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		contingencyClearLogButton = new JButton("Clear Log");
		contingencyClearLogButton.addActionListener(e -> contingencyLogArea.setText(""));
		actions.add(contingencyClearLogButton);
		panel.add(actions, BorderLayout.SOUTH);
	}

	private void updateContingencyPanel() {
		if ((contingencySummaryLabel == null) || (masterClock == null) || (settlement == null)) {
			return;
		}

		double nowMillisols = masterClock.getMarsTime().getTotalMillisols();
		double cooldownRemaining = Math.max(0D, (lastContingencyActionMillisol + CONTINGENCY_COOLDOWN_MSOL) - nowMillisols);
		int enabled = countEnabledContingencies();
		contingencySummaryLabel.setText("Auto-contingency policies for " + settlement.getName());

		if (enabled == 0) {
			contingencyStatusLabel.setText("No policies enabled.");
			contingencyStatusLabel.setForeground(new Color(92, 92, 92));
			return;
		}

		if (cooldownRemaining > 0D) {
			contingencyStatusLabel.setText("Enabled: " + enabled + "/3 | Cooldown: " + formatOneDecimal(cooldownRemaining)
					+ " msol");
			contingencyStatusLabel.setForeground(new Color(168, 92, 0));
		}
		else {
			contingencyStatusLabel.setText("Enabled: " + enabled + "/3 | Ready to trigger");
			contingencyStatusLabel.setForeground(new Color(34, 124, 72));
		}
	}

	private int countEnabledContingencies() {
		int enabled = 0;
		if ((contingencyAutoLoadShedCheck != null) && contingencyAutoLoadShedCheck.isSelected()) {
			enabled++;
		}
		if ((contingencyAutoCrewRecoveryCheck != null) && contingencyAutoCrewRecoveryCheck.isSelected()) {
			enabled++;
		}
		if ((contingencyAutoMaintenanceCheck != null) && contingencyAutoMaintenanceCheck.isSelected()) {
			enabled++;
		}
		return enabled;
	}

	private void evaluateAutoContingencies() {
		if ((settlement == null) || (masterClock == null) || (countEnabledContingencies() <= 0)) {
			return;
		}

		var chains = settlement.getIncidentChainManager();
		if (chains.getActiveChainCount() <= 0) {
			return;
		}

		double nowMillisols = masterClock.getMarsTime().getTotalMillisols();
		if ((nowMillisols - lastContingencyActionMillisol) < CONTINGENCY_COOLDOWN_MSOL) {
			return;
		}

		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double batteryPercent = (stored / capacity) * 100D;
		double shortfallPercent = Math.max(0D, (required - generated) / required) * 100D;

		MoraleSnapshot morale = collectMoraleSnapshot();
		double moralePercent = morale.averageMorale * 100D;
		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));

		int batteryThreshold = readSpinnerInt(contingencyBatteryThresholdSpinner, 35);
		int shortfallThreshold = readSpinnerInt(contingencyPowerShortfallSpinner, 20);
		int moraleThreshold = readSpinnerInt(contingencyMoraleThresholdSpinner, 58);
		int backlogThreshold = readSpinnerInt(contingencyBacklogThresholdSpinner, 15);

		InterventionType intervention = null;
		String reason = null;

		if ((contingencyAutoLoadShedCheck != null) && contingencyAutoLoadShedCheck.isSelected()
				&& ((batteryPercent <= batteryThreshold) || (shortfallPercent >= shortfallThreshold))) {
			intervention = InterventionType.LOAD_SHEDDING;
			reason = "battery " + formatOneDecimal(batteryPercent) + "% <= " + batteryThreshold + "% or shortfall "
					+ formatOneDecimal(shortfallPercent) + "% >= " + shortfallThreshold + "%";
		}
		else if ((contingencyAutoCrewRecoveryCheck != null) && contingencyAutoCrewRecoveryCheck.isSelected()
				&& (moralePercent <= moraleThreshold)) {
			intervention = InterventionType.CREW_RECOVERY;
			reason = "morale " + formatOneDecimal(moralePercent) + "% <= " + moraleThreshold + "%";
		}
		else if ((contingencyAutoMaintenanceCheck != null) && contingencyAutoMaintenanceCheck.isSelected()
				&& (maintenanceBacklog >= backlogThreshold)) {
			intervention = InterventionType.MAINTENANCE_SURGE;
			reason = "maintenance backlog " + formatOneDecimal(maintenanceBacklog) + " >= " + backlogThreshold + " msol";
		}

		if (intervention == null) {
			return;
		}

		String outcome = chains.applyIntervention(intervention);
		lastContingencyActionMillisol = nowMillisols;
		appendContingencyLog(masterClock.getMarsTime().getTruncatedDateTimeStamp()
				+ " - Auto " + intervention.getName() + " triggered (" + reason + "). " + outcome);
		updateIncidentPanel();
		updateContingencyPanel();
	}

	private void appendContingencyLog(String line) {
		if (contingencyLogArea == null) {
			return;
		}
		contingencyLogArea.append(line + "\n");
		contingencyLogArea.setCaretPosition(contingencyLogArea.getDocument().getLength());
	}

	/**
	 * Creates a risk board panel with ranked live risks and quick focus actions.
	 */
	private void createRiskPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(RISK_TAB, panel);

		riskSummaryLabel = new JLabel("Risk board");
		StyleManager.applySubHeading(riskSummaryLabel);
		panel.add(riskSummaryLabel, BorderLayout.NORTH);

		riskBoardTableModel = new RiskBoardTableModel();
		riskBoardTable = new JTable(riskBoardTableModel);
		riskBoardTable.setAutoCreateRowSorter(false);
		riskBoardTable.setFillsViewportHeight(true);
		riskBoardTable.setToolTipText("Ranked colony risks with action-oriented focus links.");

		TableColumnModel columns = riskBoardTable.getColumnModel();
		columns.getColumn(0).setPreferredWidth(65);
		columns.getColumn(1).setPreferredWidth(95);
		columns.getColumn(2).setPreferredWidth(190);
		columns.getColumn(3).setPreferredWidth(420);
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		columns.getColumn(0).setCellRenderer(right);

		panel.add(new JScrollPane(riskBoardTable,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		riskOpenButton = new JButton("Open Focus");
		riskOpenButton.addActionListener(e -> openSelectedRisk());
		actions.add(riskOpenButton);
		panel.add(actions, BorderLayout.SOUTH);
	}

	private void updateRiskPanel() {
		if ((riskSummaryLabel == null) || (settlement == null) || (riskBoardTableModel == null)) {
			return;
		}

		List<RiskItem> risks = buildRiskBoardItems();
		riskBoardItems.clear();
		riskBoardItems.addAll(risks);
		riskBoardTableModel.update(risks);

		if (risks.isEmpty()) {
			riskSummaryLabel.setText("No measurable risks found.");
			riskOpenButton.setEnabled(false);
			return;
		}

		RiskItem top = risks.get(0);
		riskSummaryLabel.setText("Top live risks for " + settlement.getName()
				+ " | Highest: [" + top.priority + "] " + top.title);
		riskOpenButton.setEnabled(true);

		if ((riskBoardTable != null) && (riskBoardTable.getSelectedRow() < 0)
				&& (riskBoardTableModel.getRowCount() > 0)) {
			riskBoardTable.setRowSelectionInterval(0, 0);
		}
	}

	private void openSelectedRisk() {
		if ((riskBoardTableModel == null) || riskBoardItems.isEmpty()) {
			return;
		}
		int row = (riskBoardTable != null ? riskBoardTable.getSelectedRow() : -1);
		if ((row < 0) && (riskBoardTableModel.getRowCount() > 0)) {
			row = 0;
		}
		RiskItem selected = riskBoardTableModel.getRiskAt(row);
		if ((selected != null) && (selected.focusAction != null)) {
			selected.focusAction.run();
		}
	}

	private List<RiskItem> buildRiskBoardItems() {
		List<RiskItem> risks = new ArrayList<>(10);

		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);
		int powerPriority = toPriority((shortfallRatio * .65D
				+ Math.max(0D, (.55D - storageRatio) / .55D) * .35D) * 100D);
		risks.add(new RiskItem(powerPriority, "Power", "Grid reserve under pressure",
				"Supply " + formatOneDecimal(generated) + "/" + formatOneDecimal(required)
						+ " kW, battery " + formatPercent(storageRatio) + ".",
				this::openResourceFocus));

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double oxygenSupply = Math.max(0D, readSupplyScore(ResourceUtil.OXYGEN_ID));
		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double oxygenGap = Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand);
		int oxygenPriority = toPriority((oxygenGap * .65D + Math.max(0D, (10D - oxygenPerCitizen) / 10D) * .35D) * 100D);
		risks.add(new RiskItem(oxygenPriority, "Life Support", "Oxygen reserve squeeze",
				formatOneDecimal(oxygenPerCitizen) + " kg/person, supply " + formatOneDecimal(oxygenSupply)
						+ ", demand " + formatOneDecimal(oxygenDemand) + ".",
				this::openAgricultureFocus));

		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double foodPerCitizen = foodStored / citizens;
		double foodSupply = Math.max(0D, readSupplyScore(ResourceUtil.FOOD_ID));
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double foodGap = Math.max(0D, (foodDemand - foodSupply) / foodDemand);
		int foodPriority = toPriority((foodGap * .6D + Math.max(0D, (6D - foodPerCitizen) / 6D) * .4D) * 100D);
		risks.add(new RiskItem(foodPriority, "Food", "Nutrition buffer erosion",
				formatOneDecimal(foodPerCitizen) + " kg/person, supply " + formatOneDecimal(foodSupply)
						+ ", demand " + formatOneDecimal(foodDemand) + ".",
				this::openAgricultureFocus));

		MoraleSnapshot morale = collectMoraleSnapshot();
		double moraleRisk = Math.max(0D, (.62D - morale.averageMorale) / .62D);
		double cohesionRisk = Math.max(0D, (.6D - morale.cohesion) / .6D);
		double mistakeRisk = Math.max(0D, morale.averageMistakeModifier - 1D);
		int moralePriority = toPriority((moraleRisk * .45D + cohesionRisk * .3D + mistakeRisk * .25D) * 100D);
		risks.add(new RiskItem(moralePriority, "Crew", "Morale/cohesion degradation",
				"Morale " + formatPercent1(morale.averageMorale)
						+ ", cohesion " + formatPercent1(morale.cohesion)
						+ ", mistakes " + formatSignedPercent(morale.averageMistakeModifier - 1D) + ".",
				this::openSettlementDetailsFocus));

		var chains = settlement.getIncidentChainManager();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);
		int activeChains = chains.getActiveChainCount();
		int incidentPriority = toPriority((severity * 100D) + (activeChains * 12D));
		risks.add(new RiskItem(incidentPriority, "Incidents", "Cascade risk",
				activeChains + " active chain(s), avg severity " + formatPercent1(severity) + ".",
				this::openIncidentFocus));

		var buildingSet = settlement.getBuildingManager().getBuildingSet();
		int malfunctioning = 0;
		double worstWear = 100D;
		Building worstBuilding = null;
		for (Building building : buildingSet) {
			var manager = building.getMalfunctionManager();
			if (manager.hasMalfunction()) {
				malfunctioning++;
			}
			double wear = manager.getWearCondition();
			if (wear < worstWear) {
				worstWear = wear;
				worstBuilding = building;
			}
		}
		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));
		double maintenanceRisk = Math.max(0D, Math.min(1D, maintenanceBacklog / 25D));
		double malfunctionRisk = (buildingSet.isEmpty() ? 0D : (double) malfunctioning / buildingSet.size());
		int maintenancePriority = toPriority((maintenanceRisk * .6D + malfunctionRisk * .4D) * 100D);
		Building selectedWorst = worstBuilding;
		risks.add(new RiskItem(maintenancePriority, "Maintenance", "Repair pipeline overload",
				"Backlog " + formatOneDecimal(maintenanceBacklog) + " msol, malfunctions "
						+ malfunctioning + "/" + buildingSet.size()
						+ (selectedWorst != null ? ", worst wear " + formatOneDecimal(worstWear) + "% at "
								+ selectedWorst.getName() : "."),
				() -> openRepairFocus(selectedWorst)));

		int crowding = Math.max(0, settlement.getIndoorPeopleCount() - settlement.getPopulationCapacity());
		double crowdingRatio = crowding / (double) Math.max(1, settlement.getPopulationCapacity());
		int crowdPriority = toPriority(Math.min(100D, crowdingRatio * 150D));
		risks.add(new RiskItem(crowdPriority, "Habitat", "Crowding pressure",
				crowding + " over capacity (" + formatPercent1(crowdingRatio) + ").",
				this::openSettlementDetailsFocus));

		double powerRunway = estimatePowerRunwaySols(storageRatio, shortfallRatio);
		double oxygenRunway = estimateResourceRunwaySols(oxygenPerCitizen, oxygenGap, .9D);
		double foodRunway = estimateResourceRunwaySols(foodPerCitizen, foodGap, .55D);
		double backlogDelta = (2.4D * morale.averageMistakeModifier) - (2.6D * morale.averageProductivityModifier);
		double maintenanceRunway = estimateBacklogRunwaySols(maintenanceBacklog, backlogDelta, 25D);
		double minRunway = Math.min(normalizedRunway(powerRunway),
				Math.min(normalizedRunway(oxygenRunway),
						Math.min(normalizedRunway(foodRunway), normalizedRunway(maintenanceRunway))));
		int runwayPriority = toPriority(Math.max(0D, Math.min(100D, ((6D - minRunway) / 6D) * 100D)));
		risks.add(new RiskItem(runwayPriority, "Runway", "Buffer horizon compression",
				"Power " + formatRunway(powerRunway) + ", O2 " + formatRunway(oxygenRunway)
						+ ", Food " + formatRunway(foodRunway) + ", Maint " + formatRunway(maintenanceRunway) + ".",
				this::openRunwayFocus));

		risks.sort((a, b) -> Integer.compare(b.priority, a.priority));
		if (risks.size() > 8) {
			return new ArrayList<>(risks.subList(0, 8));
		}
		return risks;
	}

	/**
	 * Creates an opportunity board panel with ranked strategic upside actions.
	 */
	private void createOpportunityPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(OPPORTUNITY_TAB, panel);

		opportunitySummaryLabel = new JLabel("Opportunity board");
		StyleManager.applySubHeading(opportunitySummaryLabel);
		panel.add(opportunitySummaryLabel, BorderLayout.NORTH);

		opportunityBoardTableModel = new OpportunityBoardTableModel();
		opportunityBoardTable = new JTable(opportunityBoardTableModel);
		opportunityBoardTable.setAutoCreateRowSorter(false);
		opportunityBoardTable.setFillsViewportHeight(true);
		opportunityBoardTable.setToolTipText("Best near-term opportunities to push growth or efficiency.");

		TableColumnModel columns = opportunityBoardTable.getColumnModel();
		columns.getColumn(0).setPreferredWidth(65);
		columns.getColumn(1).setPreferredWidth(110);
		columns.getColumn(2).setPreferredWidth(200);
		columns.getColumn(3).setPreferredWidth(400);
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		columns.getColumn(0).setCellRenderer(right);

		panel.add(new JScrollPane(opportunityBoardTable,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		opportunityOpenButton = new JButton("Open Focus");
		opportunityOpenButton.addActionListener(e -> openSelectedOpportunity());
		actions.add(opportunityOpenButton);
		panel.add(actions, BorderLayout.SOUTH);
	}

	private void updateOpportunityPanel() {
		if ((opportunitySummaryLabel == null) || (settlement == null) || (opportunityBoardTableModel == null)) {
			return;
		}

		List<OpportunityItem> opportunities = buildOpportunityItems();
		opportunityBoardItems.clear();
		opportunityBoardItems.addAll(opportunities);
		opportunityBoardTableModel.update(opportunities);

		if (opportunities.isEmpty()) {
			opportunitySummaryLabel.setText("No strong opportunities yet. Stabilize risks first.");
			opportunityOpenButton.setEnabled(false);
			return;
		}

		OpportunityItem top = opportunities.get(0);
		opportunitySummaryLabel.setText("Top opportunities for " + settlement.getName()
				+ " | Best: [" + top.score + "] " + top.title);
		opportunityOpenButton.setEnabled(true);

		if ((opportunityBoardTable != null) && (opportunityBoardTable.getSelectedRow() < 0)
				&& (opportunityBoardTableModel.getRowCount() > 0)) {
			opportunityBoardTable.setRowSelectionInterval(0, 0);
		}
	}

	private void openSelectedOpportunity() {
		if ((opportunityBoardTableModel == null) || opportunityBoardItems.isEmpty()) {
			return;
		}
		int row = (opportunityBoardTable != null ? opportunityBoardTable.getSelectedRow() : -1);
		if ((row < 0) && (opportunityBoardTableModel.getRowCount() > 0)) {
			row = 0;
		}
		OpportunityItem selected = opportunityBoardTableModel.getOpportunityAt(row);
		if ((selected != null) && (selected.focusAction != null)) {
			selected.focusAction.run();
		}
	}

	private List<OpportunityItem> buildOpportunityItems() {
		List<OpportunityItem> opportunities = new ArrayList<>(8);

		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);
		double surplusRatio = Math.max(0D, (generated - required) / required);
		double surplusScore = clamp(surplusRatio / .25D, 0D, 1D);
		double reserveScore = clamp((storageRatio - .35D) / .65D, 0D, 1D);
		int powerScore = toPriority((surplusScore * .7D + reserveScore * .3D) * 100D);
		opportunities.add(new OpportunityItem(powerScore, "Power", "Use grid surplus for expansion",
				"Generation " + formatOneDecimal(generated) + "/" + formatOneDecimal(required)
						+ " kW, battery " + formatPercent(storageRatio) + ".",
				this::openResourceFocus));

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double foodPerCitizen = foodStored / citizens;
		double oxygenSupply = Math.max(0D, readSupplyScore(ResourceUtil.OXYGEN_ID));
		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double foodSupply = Math.max(0D, readSupplyScore(ResourceUtil.FOOD_ID));
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double oxygenGap = Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand);
		double foodGap = Math.max(0D, (foodDemand - foodSupply) / foodDemand);
		double oxygenCoverage = clamp(((oxygenSupply / oxygenDemand) - 1D) / .4D, 0D, 1D);
		double foodCoverage = clamp(((foodSupply / foodDemand) - 1D) / .35D, 0D, 1D);
		double oxygenReserve = clamp((oxygenPerCitizen - 10D) / 8D, 0D, 1D);
		double foodReserve = clamp((foodPerCitizen - 6D) / 4D, 0D, 1D);
		int lifeSupportScore = toPriority((oxygenCoverage * .25D + foodCoverage * .25D
				+ oxygenReserve * .25D + foodReserve * .25D) * 100D);
		opportunities.add(new OpportunityItem(lifeSupportScore, "Life Support", "Scale output while reserves are healthy",
				"O2 " + formatOneDecimal(oxygenPerCitizen) + " kg/person, food "
						+ formatOneDecimal(foodPerCitizen) + " kg/person.",
				this::openAgricultureFocus));

		MoraleSnapshot morale = collectMoraleSnapshot();
		double moraleStrength = clamp((morale.averageMorale - .58D) / .25D, 0D, 1D);
		double cohesionStrength = clamp((morale.cohesion - .56D) / .25D, 0D, 1D);
		double productivityStrength = clamp((morale.averageProductivityModifier - 1D) / .12D, 0D, 1D);
		double mistakeAdvantage = clamp((1D - morale.averageMistakeModifier) / .12D, 0D, 1D);
		int crewScore = toPriority((moraleStrength * .35D + cohesionStrength * .25D
				+ productivityStrength * .25D + mistakeAdvantage * .15D) * 100D);
		opportunities.add(new OpportunityItem(crewScore, "Crew", "Push high-focus operations",
				"Morale " + formatPercent1(morale.averageMorale)
						+ ", cohesion " + formatPercent1(morale.cohesion)
						+ ", productivity " + formatSignedPercent(morale.averageProductivityModifier - 1D) + ".",
				this::openSettlementDetailsFocus));

		var buildingSet = settlement.getBuildingManager().getBuildingSet();
		int malfunctioning = 0;
		double worstWear = 100D;
		Building weakestBuilding = null;
		for (Building building : buildingSet) {
			var manager = building.getMalfunctionManager();
			if (manager.hasMalfunction()) {
				malfunctioning++;
			}
			double wear = manager.getWearCondition();
			if (wear < worstWear) {
				worstWear = wear;
				weakestBuilding = building;
			}
		}
		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));
		double malfunctionRate = (buildingSet.isEmpty() ? 0D : (double) malfunctioning / buildingSet.size());
		double backlogClearScore = 1D - clamp(maintenanceBacklog / 16D, 0D, 1D);
		double malfunctionScore = 1D - clamp(malfunctionRate, 0D, 1D);
		double wearScore = (buildingSet.isEmpty() ? 1D : clamp((worstWear - 70D) / 30D, 0D, 1D));
		int maintenanceScore = toPriority((backlogClearScore * .5D + malfunctionScore * .3D + wearScore * .2D) * 100D);
		Building selectedWeakest = weakestBuilding;
		opportunities.add(new OpportunityItem(maintenanceScore, "Maintenance", "Use reliability window for upgrades",
				"Backlog " + formatOneDecimal(maintenanceBacklog) + " msol, malfunctions "
						+ malfunctioning + "/" + buildingSet.size()
						+ (selectedWeakest != null ? ", weakest wear " + formatOneDecimal(worstWear)
								+ "% at " + selectedWeakest.getName() : "."),
				() -> openRepairFocus(selectedWeakest)));

		double powerRunway = estimatePowerRunwaySols(storageRatio, shortfallRatio);
		double oxygenRunway = estimateResourceRunwaySols(oxygenPerCitizen, oxygenGap, .9D);
		double foodRunway = estimateResourceRunwaySols(foodPerCitizen, foodGap, .55D);
		double backlogDelta = (2.4D * morale.averageMistakeModifier) - (2.6D * morale.averageProductivityModifier);
		double maintenanceRunway = estimateBacklogRunwaySols(maintenanceBacklog, backlogDelta, 25D);
		double minRunway = Math.min(normalizedRunway(powerRunway),
				Math.min(normalizedRunway(oxygenRunway),
						Math.min(normalizedRunway(foodRunway), normalizedRunway(maintenanceRunway))));
		int popCapacity = Math.max(1, settlement.getPopulationCapacity());
		int crowding = Math.max(0, settlement.getIndoorPeopleCount() - popCapacity);
		double headroomRatio = clamp((popCapacity - citizens) / (double) popCapacity, 0D, 1D);
		double runwayStrength = clamp(minRunway / 10D, 0D, 1D);
		double crowdingPenalty = clamp(crowding / (double) popCapacity, 0D, 1D);
		int expansionScore = toPriority((headroomRatio * .5D + runwayStrength * .4D + (1D - crowdingPenalty) * .1D) * 100D);
		opportunities.add(new OpportunityItem(expansionScore, "Expansion", "Approve measured growth",
				"Headroom " + (popCapacity - citizens) + " slots, minimum runway " + formatRunway(minRunway) + ".",
				this::openRunwayFocus));

		var chains = settlement.getIncidentChainManager();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);
		int activeChains = chains.getActiveChainCount();
		double chainPressure = clamp((severity * .7D) + (Math.min(3, activeChains) / 3D) * .3D, 0D, 1D);
		double stabilityStrength = 1D - chainPressure;
		int missionWindowScore = toPriority((stabilityStrength * .7D + backlogClearScore * .3D) * 100D);
		opportunities.add(new OpportunityItem(missionWindowScore, "Operations", "Green-light external missions",
				activeChains + " active chain(s), severity " + formatPercent1(severity)
						+ ", maintenance backlog " + formatOneDecimal(maintenanceBacklog) + " msol.",
				() -> selectTab(MISSION_TAB)));

		opportunities.sort((a, b) -> Integer.compare(b.score, a.score));
		List<OpportunityItem> filtered = new ArrayList<>(opportunities.size());
		for (OpportunityItem item : opportunities) {
			if (item.score >= 12) {
				filtered.add(item);
			}
		}
		if (filtered.size() > 8) {
			return new ArrayList<>(filtered.subList(0, 8));
		}
		return filtered;
	}

	/**
	 * Creates a live timeline panel of operational signals and dominant focus.
	 */
	private void createTimelinePanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(TIMELINE_TAB, panel);

		timelineSummaryLabel = new JLabel("Signal timeline");
		StyleManager.applySubHeading(timelineSummaryLabel);
		panel.add(timelineSummaryLabel, BorderLayout.NORTH);

		timelineArea = new JTextArea(12, 44);
		timelineArea.setEditable(false);
		timelineArea.setLineWrap(false);
		timelineArea.setToolTipText("Rolling health snapshots to spot trend inflection points quickly.");
		panel.add(new JScrollPane(timelineArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		timelineFocusButton = new JButton("Open Focus");
		timelineFocusButton.addActionListener(e -> {
			if (timelineFocusAction != null) {
				timelineFocusAction.run();
			}
		});
		actions.add(timelineFocusButton);

		timelineClearButton = new JButton("Clear");
		timelineClearButton.addActionListener(e -> {
			signalTimelineEntries.clear();
			lastSignalTimelineEntry = null;
			if (timelineArea != null) {
				timelineArea.setText("");
			}
		});
		actions.add(timelineClearButton);
		panel.add(actions, BorderLayout.SOUTH);
	}

	private void updateTimelinePanel() {
		if ((timelineSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		var now = masterClock.getMarsTime();
		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double foodPerCitizen = foodStored / citizens;

		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));

		MoraleSnapshot morale = collectMoraleSnapshot();
		var chains = settlement.getIncidentChainManager();
		int activeChains = chains.getActiveChainCount();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);

		double powerRisk = clamp((shortfallRatio * .7D)
				+ (Math.max(0D, (.5D - storageRatio) / .5D) * .3D), 0D, 1D);
		double oxygenRisk = clamp(Math.max(0D, (10D - oxygenPerCitizen) / 10D), 0D, 1D);
		double foodRisk = clamp(Math.max(0D, (6D - foodPerCitizen) / 6D), 0D, 1D);
		double moraleRisk = clamp((Math.max(0D, (.62D - morale.averageMorale) / .62D) * .7D)
				+ (Math.max(0D, morale.averageMistakeModifier - 1D) * .3D), 0D, 1D);
		double maintenanceRisk = clamp(maintenanceBacklog / 25D, 0D, 1D);
		double incidentRisk = clamp((severity * .75D) + (Math.min(3, activeChains) / 3D) * .25D, 0D, 1D);

		double highestRisk = powerRisk;
		String focusName = "Power";
		timelineFocusAction = this::openResourceFocus;

		if (oxygenRisk > highestRisk) {
			highestRisk = oxygenRisk;
			focusName = "Life Support";
			timelineFocusAction = this::openAgricultureFocus;
		}
		if (foodRisk > highestRisk) {
			highestRisk = foodRisk;
			focusName = "Food";
			timelineFocusAction = this::openAgricultureFocus;
		}
		if (moraleRisk > highestRisk) {
			highestRisk = moraleRisk;
			focusName = "Crew";
			timelineFocusAction = this::openSettlementDetailsFocus;
		}
		if (maintenanceRisk > highestRisk) {
			highestRisk = maintenanceRisk;
			focusName = "Maintenance";
			timelineFocusAction = () -> openRepairFocus(null);
		}
		if (incidentRisk > highestRisk) {
			highestRisk = incidentRisk;
			focusName = "Incidents";
			timelineFocusAction = this::openIncidentFocus;
		}

		String status;
		Color statusColor;
		if (highestRisk >= .65D) {
			status = "CRITICAL";
			statusColor = new Color(165, 32, 32);
		}
		else if (highestRisk >= .35D) {
			status = "WATCH";
			statusColor = new Color(168, 92, 0);
		}
		else {
			status = "STABLE";
			statusColor = new Color(34, 124, 72);
		}

		String entry = now.getTruncatedDateTimeStamp()
				+ " | " + status
				+ " | batt " + formatPercent(storageRatio)
				+ " | shortfall " + formatPercent1(shortfallRatio)
				+ " | O2 " + formatOneDecimal(oxygenPerCitizen)
				+ " | food " + formatOneDecimal(foodPerCitizen)
				+ " | morale " + formatPercent1(morale.averageMorale)
				+ " | maint " + formatOneDecimal(maintenanceBacklog)
				+ " | chains " + activeChains + "/" + formatPercent1(severity);
		if (!entry.equals(lastSignalTimelineEntry)) {
			appendSignalTimelineEntry(entry);
			lastSignalTimelineEntry = entry;
		}

		timelineSummaryLabel.setForeground(statusColor);
		timelineSummaryLabel.setText("Signal timeline for " + settlement.getName()
				+ " | status " + status + " | samples " + signalTimelineEntries.size());
		timelineFocusButton.setText("Open Focus: " + focusName);
		timelineFocusButton.setEnabled(timelineFocusAction != null);
	}

	private void appendSignalTimelineEntry(String line) {
		if ((line == null) || line.isBlank()) {
			return;
		}

		signalTimelineEntries.add(line);
		while (signalTimelineEntries.size() > SIGNAL_TIMELINE_MAX_ENTRIES) {
			signalTimelineEntries.remove(0);
		}

		if (timelineArea != null) {
			StringBuilder text = new StringBuilder(signalTimelineEntries.size() * 90);
			for (int i = 0; i < signalTimelineEntries.size(); i++) {
				if (i > 0) {
					text.append('\n');
				}
				text.append(signalTimelineEntries.get(i));
			}
			timelineArea.setText(text.toString());
			timelineArea.setCaretPosition(timelineArea.getDocument().getLength());
		}
	}

	/**
	 * Creates a planner for pre-arrival training of inbound settlers.
	 */
	private void createTrainingPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(TRAINING_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		trainingSummaryLabel = new JLabel("Transit training planner");
		StyleManager.applySubHeading(trainingSummaryLabel);
		topPanel.add(trainingSummaryLabel, BorderLayout.NORTH);

		AttributePanel inboundPanel = new AttributePanel(2, 1);
		inboundPanel.setBorder(BorderFactory.createTitledBorder("Inbound Settler Missions"));
		trainingMissionCombo = new JComboBox<>();
		trainingMissionCombo.setToolTipText("Resupply missions carrying immigrants to this settlement.");
		trainingMissionCombo.addActionListener(e -> {
			if (!suppressTrainingComboEvent) {
				updateSelectedTrainingMission();
				updateTrainingProjection();
			}
		});
		inboundPanel.addLabelledItem("Mission", trainingMissionCombo,
				"Select an inbound mission to tune pre-arrival training.");
		trainingInboundLabel = inboundPanel.addTextField("Arrival", "-", "Inbound settlers and time to landing.");
		topPanel.add(inboundPanel, BorderLayout.CENTER);

		JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		trainingOpenMissionButton = new JButton("Open Mission");
		trainingOpenMissionButton.addActionListener(e -> openSelectedTrainingMission());
		actionPanel.add(trainingOpenMissionButton);

		trainingRecommendButton = new JButton("Recommend Mix");
		trainingRecommendButton.setToolTipText("Auto-balance training modules for current colony weaknesses.");
		trainingRecommendButton.addActionListener(e -> applyRecommendedTrainingMix());
		actionPanel.add(trainingRecommendButton);
		topPanel.add(actionPanel, BorderLayout.SOUTH);

		JPanel centerPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(centerPanel, BorderLayout.CENTER);

		AttributePanel modulePanel = new AttributePanel(3, 2);
		modulePanel.setBorder(BorderFactory.createTitledBorder("Pre-Arrival Module Allocation (%)"));
		trainingHabOpsSpinner = new JSpinner(new SpinnerNumberModel(TRAINING_DEFAULT_SHARE, 0, 100, 1));
		modulePanel.addLabelledItem("Habitat operations", trainingHabOpsSpinner,
				"Hab systems, procedures, and station workflow discipline.");
		trainingEVAOpsSpinner = new JSpinner(new SpinnerNumberModel(TRAINING_DEFAULT_SHARE, 0, 100, 1));
		modulePanel.addLabelledItem("EVA & safety", trainingEVAOpsSpinner,
				"EVA protocol, emergency drills, and hazard response.");
		trainingMaintenanceSpinner = new JSpinner(new SpinnerNumberModel(TRAINING_DEFAULT_SHARE, 0, 100, 1));
		modulePanel.addLabelledItem("Repair triage", trainingMaintenanceSpinner,
				"Rapid diagnostics, part triage, and maintenance handoffs.");
		trainingLifeSupportSpinner = new JSpinner(new SpinnerNumberModel(TRAINING_DEFAULT_SHARE, 0, 100, 1));
		modulePanel.addLabelledItem("Life-support ops", trainingLifeSupportSpinner,
				"Oxygen, food, and environmental-control process training.");
		trainingCohesionSpinner = new JSpinner(new SpinnerNumberModel(TRAINING_DEFAULT_SHARE, 0, 100, 1));
		modulePanel.addLabelledItem("Cohesion & leadership", trainingCohesionSpinner,
				"Conflict de-escalation, role clarity, and team resilience.");
		centerPanel.add(modulePanel, BorderLayout.NORTH);

		AttributePanel projectionPanel = new AttributePanel(2, 2);
		projectionPanel.setBorder(BorderFactory.createTitledBorder("Projected Landing Outcomes"));
		trainingReadinessLabel = projectionPanel.addTextField("Landing readiness", "-", null);
		trainingProductivityLabel = projectionPanel.addTextField("First-sol productivity", "-", null);
		trainingMistakeLabel = projectionPanel.addTextField("First-sol mistake-rate", "-", null);
		trainingIntegrationLabel = projectionPanel.addTextField("Integration time", "-", null);
		centerPanel.add(projectionPanel, BorderLayout.CENTER);

		trainingPlanArea = new JTextArea(8, 44);
		trainingPlanArea.setEditable(false);
		trainingPlanArea.setLineWrap(true);
		trainingPlanArea.setWrapStyleWord(true);
		trainingPlanArea.setToolTipText("Actionable training rationale tied to current colony pressures.");
		centerPanel.add(new JScrollPane(trainingPlanArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER), BorderLayout.SOUTH);

		trainingHabOpsSpinner.addChangeListener(e -> updateTrainingProjection());
		trainingEVAOpsSpinner.addChangeListener(e -> updateTrainingProjection());
		trainingMaintenanceSpinner.addChangeListener(e -> updateTrainingProjection());
		trainingLifeSupportSpinner.addChangeListener(e -> updateTrainingProjection());
		trainingCohesionSpinner.addChangeListener(e -> updateTrainingProjection());
	}

	private void updateTrainingPanel() {
		if ((trainingSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		trainingSummaryLabel.setText("Transit training for " + settlement.getName()
				+ " | " + masterClock.getMarsTime().getTruncatedDateTimeStamp());

		refreshTrainingMissionOptions();
		updateTrainingProjection();
	}

	private void refreshTrainingMissionOptions() {
		if (trainingMissionCombo == null) {
			return;
		}

		Resupply previousSelection = selectedTrainingMission;
		List<TrainingTransportOption> latest = collectTrainingTransportOptions();
		trainingTransportOptions.clear();
		trainingTransportOptions.addAll(latest);

		suppressTrainingComboEvent = true;
		trainingMissionCombo.removeAllItems();

		TrainingTransportOption matchedSelection = null;
		for (TrainingTransportOption option : latest) {
			trainingMissionCombo.addItem(option);
			if ((previousSelection != null) && (option.mission == previousSelection)) {
				matchedSelection = option;
			}
		}

		if (matchedSelection != null) {
			trainingMissionCombo.setSelectedItem(matchedSelection);
		}
		else if (trainingMissionCombo.getItemCount() > 0) {
			trainingMissionCombo.setSelectedIndex(0);
		}
		suppressTrainingComboEvent = false;

		updateSelectedTrainingMission();
	}

	private List<TrainingTransportOption> collectTrainingTransportOptions() {
		List<TrainingTransportOption> options = new ArrayList<>();
		if ((context == null) || (context.getSimulation() == null) || (masterClock == null)) {
			return options;
		}

		var now = masterClock.getMarsTime();
		for (Transportable t : context.getSimulation().getTransportManager().getTransportItems()) {
			if (!(t instanceof Resupply resupply)) {
				continue;
			}
			if (resupply.getSettlement() != settlement) {
				continue;
			}
			if (resupply.getNewImmigrantNum() <= 0) {
				continue;
			}
			TransitState state = resupply.getTransitState();
			if ((state == TransitState.ARRIVED) || (state == TransitState.CANCELED)) {
				continue;
			}
			if (resupply.getArrivalDate() == null) {
				continue;
			}

			double diff = resupply.getArrivalDate().getTimeDiff(now);
			if (diff <= 0D) {
				continue;
			}
			double solsToArrival = diff / 1000D;
			options.add(new TrainingTransportOption(resupply, resupply.getNewImmigrantNum(), solsToArrival));
		}

		options.sort((a, b) -> Double.compare(a.solsToArrival, b.solsToArrival));
		return options;
	}

	private void updateSelectedTrainingMission() {
		Object selected = (trainingMissionCombo != null ? trainingMissionCombo.getSelectedItem() : null);
		if (selected instanceof TrainingTransportOption option) {
			selectedTrainingMission = option.mission;
		}
		else {
			selectedTrainingMission = null;
		}
	}

	private void updateTrainingProjection() {
		if ((trainingReadinessLabel == null) || (settlement == null)) {
			return;
		}

		updateSelectedTrainingMission();
		int incomingSettlers = (selectedTrainingMission != null ? selectedTrainingMission.getNewImmigrantNum() : 0);
		double solsToArrival = Double.NaN;
		String arrivalText = "No inbound settler mission selected.";
		if ((selectedTrainingMission != null) && (masterClock != null) && (selectedTrainingMission.getArrivalDate() != null)) {
			double diff = selectedTrainingMission.getArrivalDate().getTimeDiff(masterClock.getMarsTime());
			solsToArrival = Math.max(0D, diff / 1000D);
			TransitState state = selectedTrainingMission.getTransitState();
			arrivalText = "+" + incomingSettlers + " settlers in "
					+ formatOneDecimal(solsToArrival) + " sols (" + state.getName() + ")";
		}
		trainingInboundLabel.setText(arrivalText);
		trainingOpenMissionButton.setEnabled(selectedTrainingMission != null);

		double habShare = readSpinnerPercent(trainingHabOpsSpinner);
		double evaShare = readSpinnerPercent(trainingEVAOpsSpinner);
		double maintShare = readSpinnerPercent(trainingMaintenanceSpinner);
		double lifeShare = readSpinnerPercent(trainingLifeSupportSpinner);
		double cohesionShare = readSpinnerPercent(trainingCohesionSpinner);
		double totalShare = habShare + evaShare + maintShare + lifeShare + cohesionShare;
		if (totalShare <= .001D) {
			habShare = .2D;
			evaShare = .2D;
			maintShare = .2D;
			lifeShare = .2D;
			cohesionShare = .2D;
			totalShare = 1D;
		}
		habShare /= totalShare;
		evaShare /= totalShare;
		maintShare /= totalShare;
		lifeShare /= totalShare;
		cohesionShare /= totalShare;

		TrainingProjection projection = projectTrainingOutcome(habShare, evaShare, maintShare,
				lifeShare, cohesionShare, incomingSettlers, solsToArrival);

		String readinessVerdict = (projection.readiness >= 80 ? "READY"
				: projection.readiness >= 65 ? "MANAGEABLE"
				: "AT RISK");
		trainingReadinessLabel.setText(projection.readiness + "/100 (" + readinessVerdict + ")");
		if (projection.readiness >= 80) {
			trainingReadinessLabel.setForeground(new Color(34, 124, 72));
		}
		else if (projection.readiness >= 65) {
			trainingReadinessLabel.setForeground(new Color(168, 92, 0));
		}
		else {
			trainingReadinessLabel.setForeground(new Color(165, 32, 32));
		}

		trainingProductivityLabel.setText(formatSignedPercent(projection.productivityModifier - 1D));
		trainingProductivityLabel.setForeground(
				projection.productivityModifier >= 1D ? new Color(34, 124, 72) : new Color(165, 32, 32));

		trainingMistakeLabel.setText(formatSignedPercent(projection.mistakeModifier - 1D));
		trainingMistakeLabel.setForeground(
				projection.mistakeModifier <= 1D ? new Color(34, 124, 72) : new Color(165, 32, 32));

		trainingIntegrationLabel.setText(formatOneDecimal(projection.integrationSols) + " sols");
		trainingPlanArea.setText(projection.summary);
	}

	private TrainingProjection projectTrainingOutcome(double habitatShare, double evaShare, double maintenanceShare,
			double lifeSupportShare, double cohesionShare, int incomingSettlers, double solsToArrival) {
		double[] needsAndRisks = collectTrainingNeedsAndRisks();
		double habitatNeed = needsAndRisks[0];
		double evaNeed = needsAndRisks[1];
		double maintenanceNeed = needsAndRisks[2];
		double lifeSupportNeed = needsAndRisks[3];
		double cohesionNeed = needsAndRisks[4];
		double powerRisk = needsAndRisks[5];
		double oxygenRisk = needsAndRisks[6];
		double foodRisk = needsAndRisks[7];
		double maintenanceRisk = needsAndRisks[8];
		double moraleRisk = needsAndRisks[9];
		double incidentRisk = needsAndRisks[10];

		double coverage = (habitatShare * habitatNeed)
				+ (evaShare * evaNeed)
				+ (maintenanceShare * maintenanceNeed)
				+ (lifeSupportShare * lifeSupportNeed)
				+ (cohesionShare * cohesionNeed);
		double riskPressure = (powerRisk + oxygenRisk + foodRisk + maintenanceRisk + moraleRisk + incidentRisk) / 6D;
		double balancePenalty = (Math.abs(habitatShare - .2D) + Math.abs(evaShare - .2D)
				+ Math.abs(maintenanceShare - .2D) + Math.abs(lifeSupportShare - .2D)
				+ Math.abs(cohesionShare - .2D)) / 1.6D;
		double balanceScore = 1D - clamp(balancePenalty, 0D, 1D);
		double mismatchPenalty = Math.max(0D, riskPressure - (coverage * 1.5D));

		double readinessRaw = 52D
				+ ((1D - riskPressure) * 24D)
				+ (coverage * 30D)
				+ (balanceScore * 8D)
				- (mismatchPenalty * 35D);
		int readiness = toPriority(readinessRaw);

		double productivityModifier = clamp(1D
				+ (((readiness - 50D) / 50D) * .06D)
				+ ((cohesionShare - .2D) * .03D), .90D, 1.12D);
		double mistakeModifier = clamp(1D
				- (((readiness - 50D) / 50D) * .09D)
				- ((evaShare - .2D) * .03D), .78D, 1.18D);

		double arrivalFactor = (Double.isFinite(solsToArrival) ? clamp(solsToArrival / 8D, 0D, 1D) : .45D);
		double integrationSols = clamp(4.8D
				- ((readiness / 100D) * 2.2D)
				- (cohesionShare * 1.6D)
				- (arrivalFactor * .8D)
				+ (riskPressure * 1.4D)
				+ (Math.max(0, incomingSettlers - 8) * .08D), 1.2D, 8.5D);

		String[] moduleNames = { "Habitat operations", "EVA & safety", "Repair triage",
				"Life-support ops", "Cohesion & leadership" };
		double[] needs = { habitatNeed, evaNeed, maintenanceNeed, lifeSupportNeed, cohesionNeed };
		double[] shares = { habitatShare, evaShare, maintenanceShare, lifeSupportShare, cohesionShare };
		List<Integer> orderedModules = new ArrayList<>(5);
		for (int i = 0; i < moduleNames.length; i++) {
			orderedModules.add(i);
		}
		orderedModules.sort((a, b) -> Double.compare(needs[b], needs[a]));

		StringBuilder summary = new StringBuilder(420);
		summary.append("Transit training assessment: ")
				.append(readiness >= 80 ? "READY" : readiness >= 65 ? "MANAGEABLE" : "AT RISK")
				.append(" (").append(readiness).append("/100).").append('\n');
		if (incomingSettlers > 0 && Double.isFinite(solsToArrival)) {
			summary.append("Inbound wave: +").append(incomingSettlers)
					.append(" settlers in ").append(formatOneDecimal(solsToArrival))
					.append(" sols.").append('\n');
		}
		else {
			summary.append("No inbound settler wave selected; this acts as a baseline template.")
					.append('\n');
		}
		summary.append("Highest-value module focus right now:").append('\n');
		for (int i = 0; i < 3; i++) {
			int idx = orderedModules.get(i);
			summary.append(" - ").append(moduleNames[idx]).append(": need ")
					.append(formatPercent1(needs[idx])).append(", allocated ")
					.append(formatPercent1(shares[idx])).append('.').append('\n');
		}
		summary.append("Projected first-sol effects: productivity ")
				.append(formatSignedPercent(productivityModifier - 1D))
				.append(", mistakes ")
				.append(formatSignedPercent(mistakeModifier - 1D))
				.append(", integration ")
				.append(formatOneDecimal(integrationSols))
				.append(" sols.");

		return new TrainingProjection(readiness, productivityModifier, mistakeModifier,
				integrationSols, summary.toString());
	}

	private double[] collectTrainingNeedsAndRisks() {
		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double storageRatio = clamp(stored / capacity, 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);
		double powerRisk = clamp((shortfallRatio * .65D)
				+ (Math.max(0D, (.55D - storageRatio) / .55D) * .35D), 0D, 1D);

		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double oxygenPerCitizen = oxygenStored / citizens;
		double foodPerCitizen = foodStored / citizens;
		double oxygenSupply = Math.max(0D, readSupplyScore(ResourceUtil.OXYGEN_ID));
		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double foodSupply = Math.max(0D, readSupplyScore(ResourceUtil.FOOD_ID));
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double oxygenGap = Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand);
		double foodGap = Math.max(0D, (foodDemand - foodSupply) / foodDemand);
		double oxygenRisk = clamp((oxygenGap * .65D) + (Math.max(0D, (10D - oxygenPerCitizen) / 10D) * .35D), 0D, 1D);
		double foodRisk = clamp((foodGap * .6D) + (Math.max(0D, (6D - foodPerCitizen) / 6D) * .4D), 0D, 1D);

		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));
		double maintenanceRisk = clamp(maintenanceBacklog / 25D, 0D, 1D);

		MoraleSnapshot morale = collectMoraleSnapshot();
		double moraleRisk = clamp((Math.max(0D, (.62D - morale.averageMorale) / .62D) * .7D)
				+ (Math.max(0D, morale.averageMistakeModifier - 1D) * .3D), 0D, 1D);

		var chains = settlement.getIncidentChainManager();
		double severity = clamp(chains.getAverageSeverity(), 0D, 1D);
		int activeChains = chains.getActiveChainCount();
		double incidentRisk = clamp((severity * .75D) + ((Math.min(3, activeChains) / 3D) * .25D), 0D, 1D);

		double habitatNeed = (powerRisk * .55D) + (foodRisk * .45D);
		double evaNeed = (incidentRisk * .75D) + (maintenanceRisk * .25D);
		double repairNeed = (maintenanceRisk * .7D) + (powerRisk * .3D);
		double lifeSupportNeed = (oxygenRisk * .65D) + (foodRisk * .35D);
		double cohesionNeed = (moraleRisk * .75D) + (incidentRisk * .25D);

		return new double[] { habitatNeed, evaNeed, repairNeed, lifeSupportNeed, cohesionNeed,
				powerRisk, oxygenRisk, foodRisk, maintenanceRisk, moraleRisk, incidentRisk };
	}

	private void applyRecommendedTrainingMix() {
		if ((trainingHabOpsSpinner == null) || (settlement == null)) {
			return;
		}

		double[] needsAndRisks = collectTrainingNeedsAndRisks();
		double habitatNeed = needsAndRisks[0];
		double evaNeed = needsAndRisks[1];
		double repairNeed = needsAndRisks[2];
		double lifeSupportNeed = needsAndRisks[3];
		double cohesionNeed = needsAndRisks[4];

		double totalNeed = habitatNeed + evaNeed + repairNeed + lifeSupportNeed + cohesionNeed;
		int[] mix = new int[5];
		if (totalNeed <= .001D) {
			for (int i = 0; i < mix.length; i++) {
				mix[i] = TRAINING_DEFAULT_SHARE;
			}
		}
		else {
			mix[0] = (int) Math.round(10D + (habitatNeed / totalNeed) * 50D);
			mix[1] = (int) Math.round(10D + (evaNeed / totalNeed) * 50D);
			mix[2] = (int) Math.round(10D + (repairNeed / totalNeed) * 50D);
			mix[3] = (int) Math.round(10D + (lifeSupportNeed / totalNeed) * 50D);
			int used = mix[0] + mix[1] + mix[2] + mix[3];
			mix[4] = Math.max(0, 100 - used);

			if (used > 100) {
				double scale = 100D / used;
				used = 0;
				for (int i = 0; i < 4; i++) {
					mix[i] = (int) Math.round(mix[i] * scale);
					used += mix[i];
				}
				mix[4] = Math.max(0, 100 - used);
			}
		}

		trainingHabOpsSpinner.setValue(mix[0]);
		trainingEVAOpsSpinner.setValue(mix[1]);
		trainingMaintenanceSpinner.setValue(mix[2]);
		trainingLifeSupportSpinner.setValue(mix[3]);
		trainingCohesionSpinner.setValue(mix[4]);
		updateTrainingProjection();
	}

	private void openSelectedTrainingMission() {
		if (selectedTrainingMission == null) {
			return;
		}

		ContentPanel tool = context.openToolWindow(ResupplyWindow.NAME);
		if (tool instanceof ResupplyWindow resupplyWindow) {
			resupplyWindow.openTransportable(selectedTrainingMission);
		}
	}

	/**
	 * Creates an EVA pre-launch planner with route risk windows.
	 */
	private void createEvaPlannerPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(EVA_PLANNER_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		evaPlannerSummaryLabel = new JLabel("EVA mission planner");
		StyleManager.applySubHeading(evaPlannerSummaryLabel);
		topPanel.add(evaPlannerSummaryLabel, BorderLayout.NORTH);

		AttributePanel controls = new AttributePanel(3, 2);
		controls.setBorder(BorderFactory.createTitledBorder("Route Inputs"));
		evaDistanceSpinner = new JSpinner(new SpinnerNumberModel(3D, .5D, 50D, .5D));
		controls.addLabelledItem("Route distance (km)", evaDistanceSpinner,
				"Total EVA route length including outbound and return.");
		evaDurationSpinner = new JSpinner(new SpinnerNumberModel(2.5D, .5D, 14D, .5D));
		controls.addLabelledItem("EVA duration (hours)", evaDurationSpinner,
				"Estimated time outside habitat including contingency margin.");
		evaSafetyReserveSpinner = new JSpinner(new SpinnerNumberModel(25, 5, 70, 1));
		controls.addLabelledItem("Battery reserve (%)", evaSafetyReserveSpinner,
				"Target post-mission reserve margin.");
		evaHorizonSpinner = new JSpinner(new SpinnerNumberModel(500, 100, 1000, 50));
		controls.addLabelledItem("Search horizon (msol)", evaHorizonSpinner,
				"How far ahead to search for departure windows.");
		evaStepSpinner = new JSpinner(new SpinnerNumberModel(50, 20, 250, 10));
		controls.addLabelledItem("Window step (msol)", evaStepSpinner,
				"Granularity of departure window scan.");
		topPanel.add(controls, BorderLayout.CENTER);

		evaPlannerTableModel = new EvaPlannerTableModel();
		evaPlannerTable = new JTable(evaPlannerTableModel);
		evaPlannerTable.setAutoCreateRowSorter(false);
		evaPlannerTable.setFillsViewportHeight(true);
		evaPlannerTable.getSelectionModel().addListSelectionListener(e -> updateEvaPlannerFocusButton());

		TableColumnModel columns = evaPlannerTable.getColumnModel();
		columns.getColumn(0).setPreferredWidth(45);
		columns.getColumn(1).setPreferredWidth(75);
		columns.getColumn(2).setPreferredWidth(80);
		columns.getColumn(3).setPreferredWidth(62);
		columns.getColumn(4).setPreferredWidth(62);
		columns.getColumn(5).setPreferredWidth(62);
		columns.getColumn(6).setPreferredWidth(70);
		columns.getColumn(7).setPreferredWidth(62);
		columns.getColumn(8).setPreferredWidth(290);
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		columns.getColumn(0).setCellRenderer(right);
		columns.getColumn(1).setCellRenderer(right);
		columns.getColumn(2).setCellRenderer(right);
		columns.getColumn(3).setCellRenderer(right);
		columns.getColumn(4).setCellRenderer(right);
		columns.getColumn(5).setCellRenderer(right);
		columns.getColumn(6).setCellRenderer(right);
		columns.getColumn(7).setCellRenderer(right);

		panel.add(new JScrollPane(evaPlannerTable,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);

		JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(bottomPanel, BorderLayout.SOUTH);
		evaPlannerRecommendationLabel = new JLabel("No route simulation yet.");
		bottomPanel.add(evaPlannerRecommendationLabel, BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		evaPlannerFocusButton = new JButton("Open Focus");
		evaPlannerFocusButton.addActionListener(e -> openSelectedEvaPlannerFocus());
		actions.add(evaPlannerFocusButton);
		evaPlannerSimulateButton = new JButton("Recalculate");
		evaPlannerSimulateButton.addActionListener(e -> updateEvaPlannerPanel());
		actions.add(evaPlannerSimulateButton);
		bottomPanel.add(actions, BorderLayout.EAST);

		evaDistanceSpinner.addChangeListener(e -> updateEvaPlannerPanel());
		evaDurationSpinner.addChangeListener(e -> updateEvaPlannerPanel());
		evaSafetyReserveSpinner.addChangeListener(e -> updateEvaPlannerPanel());
		evaHorizonSpinner.addChangeListener(e -> updateEvaPlannerPanel());
		evaStepSpinner.addChangeListener(e -> updateEvaPlannerPanel());
	}

	private void updateEvaPlannerPanel() {
		if ((evaPlannerSummaryLabel == null) || (settlement == null) || (masterClock == null) || (context == null)) {
			return;
		}

		evaPlannerSummaryLabel.setText("EVA mission planner for " + settlement.getName()
				+ " | " + masterClock.getMarsTime().getTruncatedDateTimeStamp());

		List<EvaRouteWindow> windows = runEvaRouteSimulation();
		evaPlannerWindows.clear();
		evaPlannerWindows.addAll(windows);
		if (evaPlannerTableModel != null) {
			evaPlannerTableModel.update(windows);
		}

		if (windows.isEmpty()) {
			evaPlannerRecommendationLabel.setText("No valid windows found. Check route inputs.");
			evaPlannerFocusButton.setEnabled(false);
			return;
		}

		EvaRouteWindow best = windows.get(0);
		evaPlannerRecommendationLabel.setText("Safest departure: +" + best.offsetMillisols + " msol at "
				+ formatOneDecimal(best.departureMillisol) + " msol local | Risk " + best.totalRisk + "/100"
				+ " (" + best.dominantRisk + ").");

		if ((evaPlannerTable != null) && (evaPlannerTable.getSelectedRow() < 0)) {
			evaPlannerTable.setRowSelectionInterval(0, 0);
		}
		updateEvaPlannerFocusButton();
	}

	private List<EvaRouteWindow> runEvaRouteSimulation() {
		if ((settlement == null) || (masterClock == null) || (context == null) || (context.getSimulation() == null)) {
			return Collections.emptyList();
		}

		double distanceKm = readSpinnerDouble(evaDistanceSpinner, 3D);
		double durationHours = readSpinnerDouble(evaDurationSpinner, 2.5D);
		int reservePercent = readSpinnerInt(evaSafetyReserveSpinner, 25);
		int horizonMillisol = Math.max(100, readSpinnerInt(evaHorizonSpinner, 500));
		int stepMillisol = Math.max(20, readSpinnerInt(evaStepSpinner, 50));

		var sim = context.getSimulation();
		var weather = sim.getWeather();
		var surface = sim.getSurfaceFeatures();
		if ((weather == null) || (surface == null)) {
			return Collections.emptyList();
		}

		var location = settlement.getCoordinates();
		double windSpeed = Math.max(0D, weather.getWindSpeed(location));
		double opticalDepth = Math.max(0D, surface.getOpticalDepth(location));

		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double batteryRatio = clamp(grid.getStoredEnergy() / Math.max(1D, grid.getStoredEnergyCapacity()), 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);

		var exposed = settlement.getExposed();
		boolean sepEvent = (exposed != null) && exposed.isSEPEvent();
		boolean gcrEvent = (exposed != null) && exposed.isGCREvent();
		boolean baselineEvent = (exposed != null) && exposed.isBaselineEvent();
		boolean activeDustStorm = settlement.getDustStorm() != null;

		double avgSuitWear = 0D;
		double minSuitWear = 100D;
		int suitCount = 0;
		for (Equipment equipment : settlement.getSuitSet()) {
			if (equipment instanceof EVASuit suit) {
				double wear = suit.getMalfunctionManager().getWearCondition();
				avgSuitWear += wear;
				minSuitWear = Math.min(minSuitWear, wear);
				suitCount++;
			}
		}
		if (suitCount > 0) {
			avgSuitWear /= suitCount;
		}
		else {
			avgSuitWear = 100D;
		}

		double nowMillisol = masterClock.getMarsTime().getMillisol();
		int phaseSeed = settlement.getName().hashCode() * 31 + masterClock.getMarsTime().getMissionSol();
		List<EvaRouteWindow> candidates = new ArrayList<>();

		for (int offset = 0; offset <= horizonMillisol; offset += stepMillisol) {
			double departureMillisol = (nowMillisol + offset) % 1000D;
			double dayFactor = Math.max(0D, Math.sin(Math.PI * (departureMillisol / 1000D)));
			double nightFactor = 1D - dayFactor;
			double swing = .08D * (1D + Math.sin(((offset / 1000D) * (2D * Math.PI)) + (phaseSeed * .01D))) * .5D;

			double dustRisk = clamp((Math.max(0D, (opticalDepth - .35D) / 1.3D) * .55D)
					+ (Math.max(0D, (windSpeed - 12D) / 30D) * .35D)
					+ (activeDustStorm ? .18D : 0D)
					+ (swing * (.4D + nightFactor * .6D)), 0D, 1D);

			double radiationBase = (sepEvent ? .92D
					: gcrEvent ? .72D
					: baselineEvent ? .48D
					: .34D);
			double radiationRisk = clamp(radiationBase + (dayFactor * .22D) + (durationHours / 18D), 0D, 1D);

			double missionLoad = clamp((distanceKm / 20D) * .62D + (durationHours / 10D) * .38D, .05D, 1.45D);
			double reserveBuffer = clamp(reservePercent / 100D, .05D, .70D);
			double effectiveBattery = clamp(batteryRatio + (dayFactor * .20D) - reserveBuffer - (shortfallRatio * .45D),
					0D, 1D);
			double batteryRisk = clamp((missionLoad - effectiveBattery) * .95D + .25D, 0D, 1D);

			double wearPressure = (suitCount <= 0 ? 1D : clamp((80D - avgSuitWear) / 80D, 0D, 1D));
			double lowWearPenalty = (suitCount <= 0 ? .3D : clamp((70D - minSuitWear) / 70D, 0D, 1D) * .25D);
			double suitWearRisk = clamp((wearPressure * .70D) + (missionLoad * .30D) + lowWearPenalty, 0D, 1D);

			int dustScore = toPriority(dustRisk * 100D);
			int radiationScore = toPriority(radiationRisk * 100D);
			int batteryScore = toPriority(batteryRisk * 100D);
			int suitScore = toPriority(suitWearRisk * 100D);
			int totalRisk = toPriority((dustRisk * .27D + radiationRisk * .31D
					+ batteryRisk * .25D + suitWearRisk * .17D) * 100D);

			String dominantRisk = "Radiation";
			int dominantScore = radiationScore;
			if (dustScore > dominantScore) {
				dominantScore = dustScore;
				dominantRisk = "Dust";
			}
			if (batteryScore > dominantScore) {
				dominantScore = batteryScore;
				dominantRisk = "Battery";
			}
			if (suitScore > dominantScore) {
				dominantScore = suitScore;
				dominantRisk = "Suit wear";
			}

			String note = (totalRisk >= 75 ? "Unsafe. Defer unless mission-critical."
					: totalRisk >= 55 ? "Elevated risk. Prepare contingencies."
					: totalRisk >= 35 ? "Moderate risk. Proceed with caution."
					: "Low-risk launch window.");

			candidates.add(new EvaRouteWindow(0, offset, departureMillisol, totalRisk,
					dustScore, radiationScore, batteryScore, suitScore, dominantRisk, note));
		}

		candidates.sort((a, b) -> {
			int byRisk = Integer.compare(a.totalRisk, b.totalRisk);
			return (byRisk != 0 ? byRisk : Integer.compare(a.offsetMillisols, b.offsetMillisols));
		});

		int limit = Math.min(EVA_WINDOW_MAX_ROWS, candidates.size());
		List<EvaRouteWindow> ranked = new ArrayList<>(limit);
		for (int i = 0; i < limit; i++) {
			EvaRouteWindow row = candidates.get(i);
			ranked.add(new EvaRouteWindow(i + 1, row.offsetMillisols, row.departureMillisol,
					row.totalRisk, row.dustRisk, row.radiationRisk, row.batteryRisk, row.suitWearRisk,
					row.dominantRisk, row.note));
		}

		return ranked;
	}

	private void updateEvaPlannerFocusButton() {
		if (evaPlannerFocusButton == null) {
			return;
		}
		EvaRouteWindow selected = getSelectedEvaRouteWindow();
		if (selected == null) {
			evaPlannerFocusButton.setText("Open Focus");
			evaPlannerFocusButton.setEnabled(false);
			return;
		}
		evaPlannerFocusButton.setText("Open Focus: " + selected.dominantRisk);
		evaPlannerFocusButton.setEnabled(true);
	}

	private EvaRouteWindow getSelectedEvaRouteWindow() {
		if ((evaPlannerTableModel == null) || evaPlannerWindows.isEmpty()) {
			return null;
		}
		int row = (evaPlannerTable != null ? evaPlannerTable.getSelectedRow() : -1);
		if ((row < 0) && (evaPlannerTableModel.getRowCount() > 0)) {
			row = 0;
		}
		return evaPlannerTableModel.getWindowAt(row);
	}

	private void openSelectedEvaPlannerFocus() {
		EvaRouteWindow selected = getSelectedEvaRouteWindow();
		if (selected == null) {
			return;
		}

		switch (selected.dominantRisk) {
			case "Battery" -> openResourceFocus();
			case "Suit wear" -> openRepairFocus(null);
			case "Dust", "Radiation" -> openIncidentFocus();
			default -> openSettlementDetailsFocus();
		}
	}

	/**
	 * Creates a medium-term inter-colony trade contract panel.
	 */
	private void createContractPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(CONTRACT_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		contractSummaryLabel = new JLabel("Inter-colony trade contracts");
		StyleManager.applySubHeading(contractSummaryLabel);
		topPanel.add(contractSummaryLabel, BorderLayout.NORTH);

		AttributePanel controls = new AttributePanel(3, 2);
		controls.setBorder(BorderFactory.createTitledBorder("Contract Setup"));
		contractPartnerCombo = new JComboBox<>();
		controls.addLabelledItem("Partner", contractPartnerCombo,
				"Settlement this contract targets.");
		contractFocusCombo = new JComboBox<>(ContractResourceFocus.values());
		controls.addLabelledItem("Focus", contractFocusCombo,
				"Primary logistics focus for reviews.");
		contractDurationSpinner = new JSpinner(new SpinnerNumberModel(8, 3, 40, 1));
		controls.addLabelledItem("Duration (sols)", contractDurationSpinner,
				"How long this medium-term agreement stays active.");
		contractCadenceSpinner = new JSpinner(new SpinnerNumberModel(2, 1, 10, 1));
		controls.addLabelledItem("Review cadence (sols)", contractCadenceSpinner,
				"How often reliability and penalties/bonuses are evaluated.");
		contractTargetSpinner = new JSpinner(new SpinnerNumberModel(3, 1, 12, 1));
		controls.addLabelledItem("Target deliveries/review", contractTargetSpinner,
				"Expected throughput each review window.");
		topPanel.add(controls, BorderLayout.CENTER);

		tradeContractTableModel = new TradeContractTableModel();
		tradeContractTable = new JTable(tradeContractTableModel);
		tradeContractTable.setAutoCreateRowSorter(false);
		tradeContractTable.setFillsViewportHeight(true);
		tradeContractTable.getSelectionModel().addListSelectionListener(e -> updateTradeContractButtons());
		TableColumnModel columns = tradeContractTable.getColumnModel();
		columns.getColumn(0).setPreferredWidth(46);
		columns.getColumn(1).setPreferredWidth(140);
		columns.getColumn(2).setPreferredWidth(95);
		columns.getColumn(3).setPreferredWidth(90);
		columns.getColumn(4).setPreferredWidth(80);
		columns.getColumn(5).setPreferredWidth(88);
		columns.getColumn(6).setPreferredWidth(82);
		columns.getColumn(7).setPreferredWidth(95);
		columns.getColumn(8).setPreferredWidth(270);
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		columns.getColumn(0).setCellRenderer(right);
		columns.getColumn(4).setCellRenderer(right);
		columns.getColumn(5).setCellRenderer(right);
		columns.getColumn(6).setCellRenderer(right);
		columns.getColumn(7).setCellRenderer(right);
		panel.add(new JScrollPane(tradeContractTable,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED), BorderLayout.CENTER);

		JPanel bottomPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(bottomPanel, BorderLayout.SOUTH);

		contractLogArea = new JTextArea(7, 42);
		contractLogArea.setEditable(false);
		contractLogArea.setLineWrap(true);
		contractLogArea.setWrapStyleWord(true);
		contractLogArea.setToolTipText("Contract reviews, bonuses, and penalties.");
		JScrollPane logScroll = new JScrollPane(contractLogArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		new SmartScroller(logScroll, SmartScroller.VERTICAL, SmartScroller.END);
		bottomPanel.add(logScroll, BorderLayout.CENTER);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		contractCreateButton = new JButton("Create Contract");
		contractCreateButton.addActionListener(e -> createTradeContract());
		actions.add(contractCreateButton);
		contractCancelButton = new JButton("Cancel Selected");
		contractCancelButton.addActionListener(e -> cancelSelectedTradeContract());
		actions.add(contractCancelButton);
		contractOpenPartnerButton = new JButton("Open Partner");
		contractOpenPartnerButton.addActionListener(e -> openSelectedTradeContractPartner());
		actions.add(contractOpenPartnerButton);
		bottomPanel.add(actions, BorderLayout.EAST);

		refreshContractPartnerOptions();
		updateTradeContractButtons();
	}

	private void refreshContractPartnerOptions() {
		if ((contractPartnerCombo == null) || (settlement == null)) {
			return;
		}

		Integer selectedPartnerId = null;
		Object selected = contractPartnerCombo.getSelectedItem();
		if (selected instanceof Settlement s) {
			selectedPartnerId = s.getIdentifier();
		}

		contractPartnerCombo.removeAllItems();
		List<Settlement> others = new ArrayList<>(getOtherSettlements());
		Collections.sort(others);
		Settlement restore = null;
		for (Settlement partner : others) {
			contractPartnerCombo.addItem(partner);
			if ((selectedPartnerId != null) && (partner.getIdentifier() == selectedPartnerId.intValue())) {
				restore = partner;
			}
		}

		if (restore != null) {
			contractPartnerCombo.setSelectedItem(restore);
		}
		else if (contractPartnerCombo.getItemCount() > 0) {
			contractPartnerCombo.setSelectedIndex(0);
		}
	}

	private void updateTradeContractsPanel() {
		if ((contractSummaryLabel == null) || (settlement == null) || (masterClock == null)) {
			return;
		}

		refreshContractPartnerOptions();
		int ownerId = settlement.getIdentifier();
		List<TradeContract> contracts = new ArrayList<>(getContractsForSettlement(ownerId));
		contracts.sort((a, b) -> {
			if (a.active != b.active) {
				return (a.active ? -1 : 1);
			}
			return Integer.compare(b.contractId, a.contractId);
		});

		if (tradeContractTableModel != null) {
			tradeContractTableModel.update(contracts);
		}

		int active = 0;
		double reliabilityTotal = 0D;
		double netCredit = 0D;
		for (TradeContract contract : contracts) {
			netCredit += contract.netCreditDelta;
			if (contract.active) {
				active++;
				reliabilityTotal += contract.reliability;
			}
		}
		double avgReliability = (active > 0 ? reliabilityTotal / active : 0D);
		contractSummaryLabel.setText("Inter-colony contracts for " + settlement.getName()
				+ " | Active " + active + "/" + contracts.size()
				+ " | Avg reliability " + formatPercent1(avgReliability)
				+ " | Net credit " + formatContractCredit(netCredit));

		List<String> logs = getTradeContractLogs(ownerId);
		if (contractLogArea != null) {
			StringBuilder text = new StringBuilder(logs.size() * 72);
			for (String line : logs) {
				text.append(line).append('\n');
			}
			contractLogArea.setText(text.toString());
		}

		if ((tradeContractTable != null) && (tradeContractTableModel != null)
				&& (tradeContractTableModel.getRowCount() > 0) && (tradeContractTable.getSelectedRow() < 0)) {
			tradeContractTable.setRowSelectionInterval(0, 0);
		}
		updateTradeContractButtons();
	}

	private List<TradeContract> getContractsForSettlement(int settlementID) {
		return contractsBySettlement.computeIfAbsent(settlementID, id -> new ArrayList<>());
	}

	private List<String> getTradeContractLogs(int settlementID) {
		return contractLogBySettlement.computeIfAbsent(settlementID, id -> new ArrayList<>());
	}

	private void appendTradeContractLog(int settlementID, String message) {
		List<String> logs = getTradeContractLogs(settlementID);
		String timestamp = (masterClock != null
				? masterClock.getMarsTime().getTruncatedDateTimeStamp()
				: "Unknown time");
		logs.add(timestamp + " - " + message);
		while (logs.size() > TRADE_CONTRACT_MAX_LOG_ENTRIES) {
			logs.remove(0);
		}
	}

	private void createTradeContract() {
		if ((settlement == null) || (masterClock == null)
				|| (contractPartnerCombo == null) || (contractFocusCombo == null)) {
			return;
		}

		Object partnerSelection = contractPartnerCombo.getSelectedItem();
		Object focusSelection = contractFocusCombo.getSelectedItem();
		if (!(partnerSelection instanceof Settlement partner)
				|| !(focusSelection instanceof ContractResourceFocus focus)) {
			return;
		}

		int duration = Math.max(3, readSpinnerInt(contractDurationSpinner, 8));
		int cadence = Math.min(duration, Math.max(1, readSpinnerInt(contractCadenceSpinner, 2)));
		int target = Math.max(1, readSpinnerInt(contractTargetSpinner, 3));
		int ownerId = settlement.getIdentifier();
		int missionSol = masterClock.getMarsTime().getMissionSol();
		TradeContract contract = new TradeContract(contractSequence++, ownerId, partner.getIdentifier(),
				partner.getName(), focus, missionSol, duration, cadence, target);
		getContractsForSettlement(ownerId).add(contract);
		settlement.setMissionDisable(MissionType.TRADE, false);
		settlement.setAllowTradeMissionFromASettlement(partner, true);

		appendTradeContractLog(ownerId, "Contract #" + contract.contractId + " signed with "
				+ partner.getName() + " (" + focus + ", " + duration + " sol term, review every "
				+ cadence + " sol, target " + target + ").");
		updateTradeContractsPanel();
	}

	private void cancelSelectedTradeContract() {
		TradeContract contract = getSelectedTradeContract();
		if ((contract == null) || !contract.active || (settlement == null)) {
			return;
		}

		contract.active = false;
		contract.status = "Cancelled";
		contract.lastOutcome = "Cancelled by commander";
		appendTradeContractLog(settlement.getIdentifier(), "Contract #" + contract.contractId
				+ " cancelled by commander.");
		updateTradeContractsPanel();
	}

	private void openSelectedTradeContractPartner() {
		Settlement partner = null;
		TradeContract selectedContract = getSelectedTradeContract();
		if (selectedContract != null) {
			partner = resolveSettlement(selectedContract.partnerSettlementId);
		}
		if ((partner == null) && (contractPartnerCombo != null)) {
			Object selected = contractPartnerCombo.getSelectedItem();
			if (selected instanceof Settlement s) {
				partner = s;
			}
		}
		if (partner != null) {
			context.showDetails(partner);
		}
	}

	private TradeContract getSelectedTradeContract() {
		if (tradeContractTableModel == null) {
			return null;
		}

		int row = (tradeContractTable != null ? tradeContractTable.getSelectedRow() : -1);
		if ((row < 0) || (row >= tradeContractTableModel.getRowCount())) {
			return null;
		}
		return tradeContractTableModel.getContractAt(row);
	}

	private void updateTradeContractButtons() {
		boolean hasPartner = (contractPartnerCombo != null) && (contractPartnerCombo.getItemCount() > 0);
		if (contractCreateButton != null) {
			contractCreateButton.setEnabled(hasPartner);
		}

		TradeContract selected = getSelectedTradeContract();
		boolean canOpen = (selected != null) || hasPartner;
		if (contractOpenPartnerButton != null) {
			contractOpenPartnerButton.setEnabled(canOpen);
		}
		if (contractCancelButton != null) {
			contractCancelButton.setEnabled((selected != null) && selected.active);
		}
	}

	private void processTradeContracts() {
		if ((masterClock == null) || contractsBySettlement.isEmpty()) {
			return;
		}

		int missionSol = masterClock.getMarsTime().getMissionSol();
		List<Integer> ownerIDs = new ArrayList<>(contractsBySettlement.keySet());
		for (Integer ownerID : ownerIDs) {
			if (ownerID == null) {
				continue;
			}

			int lastProcessed = contractLastProcessedSol.getOrDefault(ownerID, Integer.MIN_VALUE);
			if (lastProcessed == missionSol) {
				continue;
			}
			contractLastProcessedSol.put(ownerID, missionSol);

			Settlement owner = resolveSettlement(ownerID);
			List<TradeContract> contracts = contractsBySettlement.get(ownerID);
			if ((owner == null) || (contracts == null) || contracts.isEmpty()) {
				continue;
			}

			for (TradeContract contract : contracts) {
				evaluateTradeContract(owner, contract, missionSol);
			}
		}
	}

	private void evaluateTradeContract(Settlement owner, TradeContract contract, int missionSol) {
		if ((owner == null) || (contract == null) || !contract.active || (missionSol < contract.startSol)) {
			return;
		}

		Settlement partner = resolveSettlement(contract.partnerSettlementId);
		if (partner == null) {
			finalizeTradeContract(owner, null, contract, "Partner unavailable");
			return;
		}

		while (contract.active
				&& (missionSol >= contract.nextReviewSol)
				&& (contract.nextReviewSol <= contract.getEndSol())) {
			applyTradeContractReview(owner, partner, contract);
			contract.nextReviewSol += contract.cadenceSols;
		}

		if (contract.active && (missionSol >= contract.getEndSol())) {
			finalizeTradeContract(owner, partner, contract, "Completed");
		}
	}

	private void applyTradeContractReview(Settlement owner, Settlement partner, TradeContract contract) {
		double capacityScore = computeContractCapacity(owner, partner, contract, contract.nextReviewSol);
		int target = Math.max(1, contract.targetDeliveries);
		int delivered = (int) Math.round(capacityScore * target);
		delivered = Math.max(0, Math.min(target + 2, delivered));

		double fulfillment = delivered / (double) target;
		boolean success = fulfillment >= 1D;
		double reliabilityDelta;
		if (success) {
			reliabilityDelta = .05D + Math.min(.04D, (fulfillment - 1D) * .18D);
			contract.consecutiveMisses = 0;
			contract.successfulReviews++;
		}
		else {
			double miss = 1D - fulfillment;
			reliabilityDelta = -(.07D + Math.min(.10D, miss * .22D));
			contract.consecutiveMisses++;
		}

		if (!owner.isMissionEnable(MissionType.TRADE)) {
			reliabilityDelta -= .05D;
		}
		if (!partner.isAllowedTradeMission(owner)) {
			reliabilityDelta -= .03D;
		}

		contract.reviewsCompleted++;
		contract.reliability = clamp(contract.reliability + reliabilityDelta,
				TRADE_CONTRACT_MIN_RELIABILITY, TRADE_CONTRACT_MAX_RELIABILITY);

		double baseCredit = 900D + (target * 750D);
		double creditDelta = (success
				? baseCredit * (.40D + (.70D * contract.reliability) + Math.max(0D, fulfillment - 1D) * .20D)
				: -baseCredit * (.25D + ((1D - fulfillment) * 1.05D) + ((1D - contract.reliability) * .25D)));
		creditDelta = Math.round(creditDelta * 10D) / 10D;
		applyTradeContractCredit(owner, partner, creditDelta);
		contract.netCreditDelta += creditDelta;

		if ((contract.reliability < .35D) || (contract.consecutiveMisses >= 2)) {
			contract.status = "At Risk";
			owner.setAllowTradeMissionFromASettlement(partner, false);
		}
		else if (contract.reliability >= .72D) {
			contract.status = "Reliable";
			owner.setAllowTradeMissionFromASettlement(partner, true);
		}
		else {
			contract.status = "Active";
		}

		String result = (success ? "met" : "missed");
		contract.lastOutcome = "Review " + contract.reviewsCompleted + " " + result + " target ("
				+ delivered + "/" + target + ")";
		appendTradeContractLog(owner.getIdentifier(),
				"Contract #" + contract.contractId + " review " + contract.reviewsCompleted
				+ ": delivered " + delivered + "/" + target + ", reliability "
				+ formatPercent1(contract.reliability) + ", credit "
				+ formatContractCredit(creditDelta) + ".");
	}

	private void finalizeTradeContract(Settlement owner, Settlement partner, TradeContract contract, String status) {
		if ((owner == null) || (contract == null) || !contract.active) {
			return;
		}

		contract.active = false;
		double completionRate = contract.successfulReviews / (double) Math.max(1, contract.reviewsCompleted);
		double completionDelta = 0D;
		if ((completionRate >= .85D) && (contract.reliability >= .75D)) {
			completionDelta = 2000D + (contract.targetDeliveries * 450D);
		}
		else if ((completionRate < .50D) || (contract.reliability < .40D)) {
			completionDelta = -(1600D + (contract.targetDeliveries * 500D));
		}
		completionDelta = Math.round(completionDelta * 10D) / 10D;

		if ((partner != null) && (Math.abs(completionDelta) > .01D)) {
			applyTradeContractCredit(owner, partner, completionDelta);
			contract.netCreditDelta += completionDelta;
		}

		contract.status = status;
		contract.lastOutcome = status + " | completion " + formatPercent1(completionRate)
				+ ", final reliability " + formatPercent1(contract.reliability);

		String partnerName = (partner != null ? partner.getName() : contract.partnerNameAtCreation);
		String closure = "Contract #" + contract.contractId + " with " + partnerName + " " + status.toLowerCase()
				+ ". Completion rate " + formatPercent1(completionRate)
				+ ", reliability " + formatPercent1(contract.reliability);
		if (Math.abs(completionDelta) > .01D) {
			closure += ", closeout " + formatContractCredit(completionDelta);
		}
		closure += ".";
		appendTradeContractLog(owner.getIdentifier(), closure);
	}

	private Settlement resolveSettlement(int settlementID) {
		if (unitManager == null) {
			return null;
		}
		return unitManager.getSettlementByID(settlementID);
	}

	private void applyTradeContractCredit(Settlement owner, Settlement partner, double creditDelta) {
		if ((owner == null) || (partner == null) || (Math.abs(creditDelta) <= .01D)) {
			return;
		}
		double current = CreditManager.getCredit(owner, partner);
		CreditManager.setCredit(owner, partner, current + creditDelta);
	}

	private double computeContractCapacity(Settlement owner, Settlement partner, TradeContract contract,
			int reviewSol) {
		double ownerReadiness = computeSettlementTradeReadiness(owner);
		double partnerReadiness = computeSettlementTradeReadiness(partner);
		double focusReadiness = computeFocusReadiness(owner, partner, contract.focus);

		double distanceKM = owner.getCoordinates().getDistance(partner.getCoordinates());
		double distanceFactor = clamp(1D - (Math.max(0D, distanceKM - 300D) / 2200D), .45D, 1D);

		double policyFactor = 1D;
		if (!owner.isMissionEnable(MissionType.TRADE)) {
			policyFactor *= .35D;
		}
		if (!partner.isMissionEnable(MissionType.TRADE)) {
			policyFactor *= .70D;
		}
		if (!owner.isAllowedTradeMission(partner)) {
			policyFactor *= .80D;
		}
		if (!partner.isAllowedTradeMission(owner)) {
			policyFactor *= .60D;
		}

		double baseline = (ownerReadiness * .55D) + (partnerReadiness * .25D) + (focusReadiness * .20D);
		double jitter = deterministicSignedNoise(contract.contractId, reviewSol) * .13D;
		return clamp((baseline * distanceFactor * policyFactor) + jitter, 0D, 1.35D);
	}

	private double computeSettlementTradeReadiness(Settlement target) {
		if (target == null) {
			return 0D;
		}

		var grid = target.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double storageRatio = clamp(grid.getStoredEnergy() / Math.max(1D, grid.getStoredEnergyCapacity()), 0D, 1D);
		double shortfallRatio = Math.max(0D, (required - generated) / required);
		double powerRisk = clamp((shortfallRatio * .65D)
				+ (Math.max(0D, (.55D - storageRatio) / .55D) * .35D), 0D, 1D);

		var logistics = target.getLogisticsBottleneckSimulator();
		double maintenanceBacklog = Math.max(0D, logistics.getTotalBacklog(WorkType.MAINTENANCE));
		double constructionBacklog = Math.max(0D, logistics.getTotalBacklog(WorkType.CONSTRUCTION));
		int pendingOrders = Math.max(0, logistics.getPendingOrderCount());
		double logisticsRisk = clamp((maintenanceBacklog / 30D) * .55D
				+ (constructionBacklog / 35D) * .25D
				+ (pendingOrders / 18D) * .20D, 0D, 1.25D);

		var chains = target.getIncidentChainManager();
		double incidentRisk = clamp((chains.getAverageSeverity() * .75D)
				+ (chains.getOperationalPressure() * .25D), 0D, 1D);

		double combinedRisk = clamp((powerRisk * .42D) + (logisticsRisk * .38D) + (incidentRisk * .20D), 0D, 1.15D);
		return clamp(1D - combinedRisk, .08D, 1D);
	}

	private double computeFocusReadiness(Settlement owner, Settlement partner, ContractResourceFocus focus) {
		return switch (focus) {
			case OXYGEN -> computeAmountContractReadiness(owner, partner, ResourceUtil.OXYGEN_ID);
			case FOOD -> computeAmountContractReadiness(owner, partner, ResourceUtil.FOOD_ID);
			case WATER -> computeAmountContractReadiness(owner, partner, ResourceUtil.WATER_ID);
			case SPARES -> {
				double ownerPressure = computeSparePressure(owner);
				double partnerPressure = computeSparePressure(partner);
				double readiness = clamp(((1D - (ownerPressure / 1.25D)) * .75D)
						+ ((partnerPressure / 1.25D) * .25D), .05D, 1D);
				yield readiness;
			}
			case MIXED -> {
				double oxygen = computeAmountContractReadiness(owner, partner, ResourceUtil.OXYGEN_ID);
				double food = computeAmountContractReadiness(owner, partner, ResourceUtil.FOOD_ID);
				double water = computeAmountContractReadiness(owner, partner, ResourceUtil.WATER_ID);
				double spares = computeFocusReadiness(owner, partner, ContractResourceFocus.SPARES);
				yield clamp((oxygen + food + water + spares) / 4D, .05D, 1D);
			}
		};
	}

	private double computeAmountContractReadiness(Settlement owner, Settlement partner, int resourceID) {
		double ownerAvailability = computeResourceAvailabilityScore(owner, resourceID);
		double partnerAvailability = computeResourceAvailabilityScore(partner, resourceID);
		double partnerNeed = clamp(1D - (partnerAvailability * .85D), 0D, 1D);
		return clamp((ownerAvailability * .72D) + (partnerNeed * .28D), .05D, 1D);
	}

	private double computeResourceAvailabilityScore(Settlement target, int resourceID) {
		if (target == null) {
			return 0D;
		}

		double supply = readSupplyScore(target, resourceID);
		double demand = Math.max(1D, readDemandScore(target, resourceID));
		double coverage = clamp(supply / demand, 0D, 1.5D);

		int citizens = Math.max(1, target.getNumCitizens());
		double storedPerCitizen = Math.max(0D, target.getSpecificAmountResourceStored(resourceID) / citizens);
		double preferredPerCitizen = switch (resourceID) {
			case ResourceUtil.OXYGEN_ID -> 10D;
			case ResourceUtil.FOOD_ID -> 6D;
			case ResourceUtil.WATER_ID -> 12D;
			default -> 8D;
		};
		double stockRatio = clamp(storedPerCitizen / preferredPerCitizen, 0D, 1.5D);
		return clamp((coverage * .65D) + (stockRatio * .35D), 0D, 1.2D);
	}

	private double computeSparePressure(Settlement target) {
		if (target == null) {
			return 1D;
		}

		var logistics = target.getLogisticsBottleneckSimulator();
		double maintenanceBacklog = Math.max(0D, logistics.getTotalBacklog(WorkType.MAINTENANCE));
		double constructionBacklog = Math.max(0D, logistics.getTotalBacklog(WorkType.CONSTRUCTION));
		int pendingOrders = Math.max(0, logistics.getPendingOrderCount());
		return clamp((maintenanceBacklog / 26D) * .58D
				+ (constructionBacklog / 30D) * .22D
				+ (pendingOrders / 16D) * .20D, 0D, 1.25D);
	}

	private static double deterministicSignedNoise(int contractID, int reviewSol) {
		long mixed = (contractID * 73856093L) ^ (reviewSol * 19349663L);
		mixed ^= (mixed << 13);
		mixed ^= (mixed >>> 7);
		mixed ^= (mixed << 17);
		double ratio = (mixed & 0xFFFFFFFFL) / (double) 0xFFFFFFFFL;
		return (ratio * 2D) - 1D;
	}

	private static String formatContractCredit(double value) {
		return String.format(Locale.US, "%+.0f VP", value);
	}

	/**
	 * Creates an incident-chain panel with intervention controls.
	 */
	private void createIncidentPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(INCIDENT_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		incidentSummaryLabel = new JLabel("No active incident chains.");
		StyleManager.applySubHeading(incidentSummaryLabel);
		topPanel.add(incidentSummaryLabel, BorderLayout.NORTH);

		incidentEffectsLabel = new JLabel("Effects");
		topPanel.add(incidentEffectsLabel, BorderLayout.CENTER);

		incidentChainsArea = new JTextArea(10, 42);
		incidentChainsArea.setEditable(false);
		incidentChainsArea.setLineWrap(true);
		incidentChainsArea.setWrapStyleWord(true);
		incidentChainsArea.setToolTipText(
				"Cascading incidents evolve over stages; interventions apply tradeoffs.");
		JScrollPane incidentScroll = new JScrollPane(incidentChainsArea,
				ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		panel.add(incidentScroll, BorderLayout.CENTER);

		JPanel actionPanel = new JPanel(new GridLayout(1, 3, 8, 0));
		panel.add(actionPanel, BorderLayout.SOUTH);

		incidentLoadShedButton = new JButton("Load Shedding");
		incidentLoadShedButton.setToolTipText("Cuts power stress quickly; lowers comfort/productivity.");
		incidentLoadShedButton.addActionListener(e -> applyIncidentIntervention(InterventionType.LOAD_SHEDDING));
		actionPanel.add(incidentLoadShedButton);

		incidentRecoveryButton = new JButton("Crew Recovery");
		incidentRecoveryButton.setToolTipText("Lifts morale and mistake pressure; slows maintenance throughput.");
		incidentRecoveryButton.addActionListener(e -> applyIncidentIntervention(InterventionType.CREW_RECOVERY));
		actionPanel.add(incidentRecoveryButton);

		incidentMaintenanceButton = new JButton("Maintenance Surge");
		incidentMaintenanceButton.setToolTipText("Accelerates repair response; raises accidents/ops strain.");
		incidentMaintenanceButton.addActionListener(e -> applyIncidentIntervention(InterventionType.MAINTENANCE_SURGE));
		actionPanel.add(incidentMaintenanceButton);

		updateIncidentPanel();
	}

	private void applyIncidentIntervention(InterventionType intervention) {
		if (settlement == null) {
			return;
		}

		String outcome = settlement.getIncidentChainManager().applyIntervention(intervention);
		String prefix = masterClock.getMarsTime().getTruncatedDateTimeStamp() + " - ";
		incidentChainsArea.append(prefix + outcome + "\n");
		updateIncidentPanel();
	}

	private void updateIncidentPanel() {
		if ((incidentSummaryLabel == null) || (settlement == null)) {
			return;
		}

		var chains = settlement.getIncidentChainManager();
		int activeCount = chains.getActiveChainCount();
		double avgSeverity = chains.getAverageSeverity();

		incidentSummaryLabel.setText("Active chains: " + activeCount
				+ " | Avg severity: " + formatPercent1(avgSeverity));
		incidentEffectsLabel.setText("Current effects: productivity "
				+ formatSignedPercent(chains.getProductivityModifier() - 1D)
				+ ", accidents " + formatSignedPercent(chains.getAccidentModifier() - 1D)
				+ ", maintenance " + formatSignedPercent(chains.getMaintenanceEfficiencyModifier() - 1D)
				+ ", morale penalty " + formatSignedPercent(-chains.getMoralePenalty()));

		List<String> summaries = chains.getActiveChainSummaries();
		StringBuilder text = new StringBuilder();
		if (summaries.isEmpty()) {
			text.append("No active chains.\n")
				.append("When dust storms and operational pressure align, incidents can cascade.");
		}
		else {
			text.append("Cascades in progress:\n");
			for (String summary : summaries) {
				text.append(" - ").append(summary).append('\n');
			}
		}
		incidentChainsArea.setText(text.toString());
		incidentChainsArea.setCaretPosition(0);

		boolean hasActive = activeCount > 0;
		incidentLoadShedButton.setEnabled(hasActive);
		incidentRecoveryButton.setEnabled(hasActive);
		incidentMaintenanceButton.setEnabled(hasActive);
	}

	/**
	 * Creates a what-if planning panel for projecting the next 3-10 sols.
	 * This panel is preview-only and does not change live settlement settings.
	 */
	private void createWhatIfPanel() {
		JPanel panel = new JPanel(new BorderLayout(8, 8));
		panel.setBorder(new EmptyBorder(8, 8, 8, 8));
		tabPane.add(WHAT_IF_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(8, 8));
		panel.add(topPanel, BorderLayout.NORTH);

		whatIfSummaryLabel = new JLabel("Preview only. No policy changes are committed.");
		StyleManager.applySubHeading(whatIfSummaryLabel);
		topPanel.add(whatIfSummaryLabel, BorderLayout.NORTH);

		AttributePanel controls = new AttributePanel(3, 2);
		controls.setBorder(BorderFactory.createTitledBorder("Policy Deltas (Preview)"));
		topPanel.add(controls, BorderLayout.CENTER);

		whatIfHorizonSpinner = new JSpinner(new SpinnerNumberModel(5, WHAT_IF_MIN_SOLS, WHAT_IF_MAX_SOLS, 1));
		controls.addLabelledItem("Horizon (sols)", whatIfHorizonSpinner,
				"How many sols to project (3 to 10).");

		whatIfPowerDeltaSpinner = new JSpinner(new SpinnerNumberModel(0, -40, 40, 5));
		controls.addLabelledItem("Power policy (%)", whatIfPowerDeltaSpinner,
				"Preview net power policy impact: generation/buffer tuning.");

		whatIfLifeSupportDeltaSpinner = new JSpinner(new SpinnerNumberModel(0, -35, 35, 5));
		controls.addLabelledItem("Life-support (%)", whatIfLifeSupportDeltaSpinner,
				"Preview oxygen and food throughput policy impact.");

		whatIfOpsTempoSpinner = new JSpinner(new SpinnerNumberModel(0, -30, 30, 5));
		controls.addLabelledItem("Operations tempo (%)", whatIfOpsTempoSpinner,
				"Higher tempo increases throughput pressure and maintenance burden.");

		whatIfMaintenanceDeltaSpinner = new JSpinner(new SpinnerNumberModel(0, -40, 40, 5));
		controls.addLabelledItem("Maintenance staffing (%)", whatIfMaintenanceDeltaSpinner,
				"Preview maintenance capacity shifts from staffing/prioritization.");

		whatIfMoraleSupportSpinner = new JSpinner(new SpinnerNumberModel(0, -30, 30, 5));
		controls.addLabelledItem("Morale support (%)", whatIfMoraleSupportSpinner,
				"Preview rotation/recreation/support policies affecting morale/cohesion.");

		AttributePanel projection = new AttributePanel(3, 2);
		projection.setBorder(BorderFactory.createTitledBorder("Projected End State"));
		whatIfPowerEndLabel = projection.addTextField("Power buffer", "", null);
		whatIfOxygenEndLabel = projection.addTextField("Oxygen reserve", "", null);
		whatIfFoodEndLabel = projection.addTextField("Food reserve", "", null);
		whatIfMoraleEndLabel = projection.addTextField("Morale", "", null);
		whatIfMaintenanceEndLabel = projection.addTextField("Maint backlog", "", null);
		topPanel.add(projection, BorderLayout.SOUTH);

		whatIfTableModel = new WhatIfTableModel();
		JTable table = new JTable(whatIfTableModel);
		table.setAutoCreateRowSorter(false);
		table.setFillsViewportHeight(true);
		table.setToolTipText("Projected values by sol offset. This is a non-destructive planning preview.");

		TableColumnModel columns = table.getColumnModel();
		columns.getColumn(0).setPreferredWidth(55);
		columns.getColumn(1).setPreferredWidth(85);
		columns.getColumn(2).setPreferredWidth(90);
		columns.getColumn(3).setPreferredWidth(90);
		columns.getColumn(4).setPreferredWidth(80);
		columns.getColumn(5).setPreferredWidth(110);

		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		columns.getColumn(0).setCellRenderer(right);
		columns.getColumn(1).setCellRenderer(right);
		columns.getColumn(2).setCellRenderer(right);
		columns.getColumn(3).setCellRenderer(right);
		columns.getColumn(4).setCellRenderer(right);
		columns.getColumn(5).setCellRenderer(right);

		JScrollPane scroll = new JScrollPane(table);
		scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		panel.add(scroll, BorderLayout.CENTER);

		whatIfHorizonSpinner.addChangeListener(e -> updateWhatIfProjection());
		whatIfPowerDeltaSpinner.addChangeListener(e -> updateWhatIfProjection());
		whatIfLifeSupportDeltaSpinner.addChangeListener(e -> updateWhatIfProjection());
		whatIfOpsTempoSpinner.addChangeListener(e -> updateWhatIfProjection());
		whatIfMaintenanceDeltaSpinner.addChangeListener(e -> updateWhatIfProjection());
		whatIfMoraleSupportSpinner.addChangeListener(e -> updateWhatIfProjection());

		updateWhatIfProjection();
	}

	private void updateWhatIfProjection() {
		if ((whatIfTableModel == null) || (settlement == null)) {
			return;
		}

		int horizon = readSpinnerInt(whatIfHorizonSpinner, 5);
		double powerDelta = readSpinnerPercent(whatIfPowerDeltaSpinner);
		double lifeSupportDelta = readSpinnerPercent(whatIfLifeSupportDeltaSpinner);
		double opsTempo = readSpinnerPercent(whatIfOpsTempoSpinner);
		double maintenanceDelta = readSpinnerPercent(whatIfMaintenanceDeltaSpinner);
		double moraleSupport = readSpinnerPercent(whatIfMoraleSupportSpinner);
		whatIfSummaryLabel.setText("Preview " + horizon
				+ " sols. Changes are simulated only and not committed.");

		WhatIfResult result = runWhatIfProjection(horizon, powerDelta, lifeSupportDelta,
				opsTempo, maintenanceDelta, moraleSupport);
		whatIfTableModel.update(result.points);

		if (result.points.isEmpty()) {
			whatIfPowerEndLabel.setText("-");
			whatIfOxygenEndLabel.setText("-");
			whatIfFoodEndLabel.setText("-");
			whatIfMoraleEndLabel.setText("-");
			whatIfMaintenanceEndLabel.setText("-");
			return;
		}

		WhatIfPoint last = result.points.get(result.points.size() - 1);
		whatIfPowerEndLabel.setText(formatOneDecimal(last.batteryPercent) + "% battery");
		whatIfOxygenEndLabel.setText(formatOneDecimal(last.oxygenPerCitizen) + " kg/person");
		whatIfFoodEndLabel.setText(formatOneDecimal(last.foodPerCitizen) + " kg/person");
		whatIfMoraleEndLabel.setText(formatOneDecimal(last.moralePercent) + "%");
		whatIfMaintenanceEndLabel.setText(formatOneDecimal(last.maintenanceBacklog) + " msol");
	}

	private WhatIfResult runWhatIfProjection(int horizon, double powerDelta, double lifeSupportDelta,
			double opsTempo, double maintenanceDelta, double moraleSupport) {
		var grid = settlement.getPowerGrid();
		double required = Math.max(1D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double capacity = Math.max(1D, grid.getStoredEnergyCapacity());
		double stored = Math.max(0D, grid.getStoredEnergy());

		double batteryRatio = clamp(stored / capacity, 0D, 1D);
		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID) / citizens);
		double foodPerCitizen = Math.max(0D,
				settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID) / citizens);
		double maintenanceBacklog = Math.max(0D,
				settlement.getLogisticsBottleneckSimulator().getTotalBacklog(WorkType.MAINTENANCE));

		MoraleSnapshot snapshot = collectMoraleSnapshot();
		double morale = clamp(snapshot.averageMorale, .05D, .95D);
		double baseProductivity = snapshot.averageProductivityModifier;
		double baseMistake = snapshot.averageMistakeModifier;

		double powerBalanceBase = (generated - required) / required;
		double oxygenDemand = Math.max(1D, readDemandScore(ResourceUtil.OXYGEN_ID));
		double oxygenBalanceBase = (readSupplyScore(ResourceUtil.OXYGEN_ID) - oxygenDemand) / oxygenDemand;
		double foodDemand = Math.max(1D, readDemandScore(ResourceUtil.FOOD_ID));
		double foodBalanceBase = (readSupplyScore(ResourceUtil.FOOD_ID) - foodDemand) / foodDemand;

		List<WhatIfPoint> points = new ArrayList<>(horizon);
		for (int sol = 1; sol <= horizon; sol++) {
			double effectivePowerBalance = powerBalanceBase + (powerDelta * 1.1D)
					- (opsTempo * .9D) + (maintenanceDelta * .12D);
			batteryRatio = clamp(batteryRatio + (effectivePowerBalance * .2D), 0D, 1D);

			double oxygenTrend = (oxygenBalanceBase * 2.2D) + (lifeSupportDelta * 4D) - (opsTempo * 1.8D);
			oxygenPerCitizen = Math.max(0D, oxygenPerCitizen + oxygenTrend);

			double foodTrend = (foodBalanceBase * 1.6D) + (lifeSupportDelta * 3D) - (opsTempo * 1.4D);
			foodPerCitizen = Math.max(0D, foodPerCitizen + foodTrend);

			double backlogPressure = Math.min(1D, maintenanceBacklog / 40D);
			double moraleDelta = (moraleSupport * .09D) - (opsTempo * .08D)
					+ ((batteryRatio - .5D) * .06D)
					+ (((oxygenPerCitizen - 10D) / 10D) * .04D)
					+ (((foodPerCitizen - 6D) / 6D) * .03D)
					- (backlogPressure * .05D);
			morale = clamp(morale + (moraleDelta * .35D), .05D, .95D);

			double productivity = clamp(baseProductivity
					+ ((morale - snapshot.averageMorale) * .6D)
					+ (moraleSupport * .24D)
					- (opsTempo * .22D), .7D, 1.2D);
			double mistake = clamp(baseMistake
					+ ((snapshot.averageMorale - morale) * .7D)
					+ (opsTempo * .3D)
					- (moraleSupport * .2D), .6D, 1.9D);

			double demandLoad = 2.4D * (1D + Math.max(0D, opsTempo) * 1.3D) * mistake;
			double serviceCapacity = 2.6D * (1D + maintenanceDelta * 1.4D) * productivity;
			maintenanceBacklog = Math.max(0D, maintenanceBacklog + demandLoad - serviceCapacity);

			points.add(new WhatIfPoint(sol, batteryRatio * 100D, oxygenPerCitizen,
					foodPerCitizen, morale * 100D, maintenanceBacklog));
		}

		return new WhatIfResult(points);
	}

	private static int readSpinnerInt(JSpinner spinner, int defaultValue) {
		if (spinner == null) {
			return defaultValue;
		}
		Object raw = spinner.getValue();
		if (raw instanceof Number n) {
			return n.intValue();
		}
		return defaultValue;
	}

	private static double readSpinnerPercent(JSpinner spinner) {
		if (spinner == null) {
			return 0D;
		}
		Object raw = spinner.getValue();
		if (raw instanceof Number n) {
			return n.doubleValue() / 100D;
		}
		return 0D;
	}

	private static double readSpinnerDouble(JSpinner spinner, double defaultValue) {
		if (spinner == null) {
			return defaultValue;
		}
		Object raw = spinner.getValue();
		if (raw instanceof Number n) {
			return n.doubleValue();
		}
		return defaultValue;
	}

	private List<BriefingAction> buildBriefingActions() {
		List<BriefingAction> actions = new ArrayList<>(6);
		actions.add(buildPowerAction());
		actions.add(buildOxygenAction());
		actions.add(buildFoodAction());
		actions.add(buildRepairAction());
		actions.add(buildMoraleAction());
		actions.add(buildIncidentAction());
		actions.sort((a, b) -> Integer.compare(b.priority, a.priority));
		return actions;
	}

	private BriefingAction buildPowerAction() {
		var grid = settlement.getPowerGrid();
		double required = Math.max(0D, grid.getRequiredPower());
		double generated = Math.max(0D, grid.getGeneratedPower());
		double stored = Math.max(0D, grid.getStoredEnergy());
		double capacity = Math.max(0D, grid.getStoredEnergyCapacity());
		double storageRatio = (capacity > 0D ? stored / capacity : 1D);
		double shortfallRatio = (required > 0D ? Math.max(0D, (required - generated) / required) : 0D);
		double storageRisk = Math.max(0D, (0.55D - storageRatio) / 0.55D);
		int priority = toPriority((shortfallRatio * .65D + storageRisk * .35D) * 100D);

		String title = (priority >= POWER_CRITICAL_PRIORITY ? "Stabilize power immediately"
				: priority >= POWER_ATTENTION_PRIORITY ? "Build a stronger power buffer"
				: priority >= POWER_PREP_PRIORITY ? "Top off batteries while demand is light"
				: "Power posture is healthy");
		String detail = "Supply " + formatOneDecimal(generated) + "/" + formatOneDecimal(required)
				+ " kW, battery " + formatPercent(storageRatio)
				+ " (target 55%+ for early expansion).";

		return new BriefingAction(title, detail, priority, "Open Resource Tab", this::openResourceFocus);
	}

	private BriefingAction buildOxygenAction() {
		double oxygenStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.OXYGEN_ID));
		double oxygenSupply = readSupplyScore(ResourceUtil.OXYGEN_ID);
		double oxygenDemand = readDemandScore(ResourceUtil.OXYGEN_ID);
		int citizens = Math.max(1, settlement.getNumCitizens());
		double oxygenPerCitizen = oxygenStored / citizens;
		double demandGap = (oxygenDemand > 0D ? Math.max(0D, (oxygenDemand - oxygenSupply) / oxygenDemand) : 0D);
		double reserveRisk = Math.max(0D, (10D - oxygenPerCitizen) / 10D);
		int priority = toPriority((demandGap * .65D + reserveRisk * .35D) * 100D);

		String title = (priority >= OXYGEN_CRITICAL_PRIORITY ? "Secure oxygen before growth"
				: priority >= OXYGEN_ATTENTION_PRIORITY ? "Increase oxygen buffer now"
				: priority >= OXYGEN_PREP_PRIORITY ? "Keep oxygen surplus ahead of staffing"
				: "Oxygen reserve is healthy");
		String detail = formatOneDecimal(oxygenStored) + " kg (" + formatOneDecimal(oxygenPerCitizen)
				+ " kg/person), supply " + formatOneDecimal(oxygenSupply)
				+ ", demand " + formatOneDecimal(oxygenDemand)
				+ " (target 10.0+ kg/person).";

		return new BriefingAction(title, detail, priority, "Open Settlement", this::openSettlementDetailsFocus);
	}

	private BriefingAction buildFoodAction() {
		double foodStored = Math.max(0D, settlement.getSpecificAmountResourceStored(ResourceUtil.FOOD_ID));
		double foodSupply = readSupplyScore(ResourceUtil.FOOD_ID);
		double foodDemand = readDemandScore(ResourceUtil.FOOD_ID);
		int citizens = Math.max(1, settlement.getNumCitizens());
		double foodPerCitizen = foodStored / citizens;
		double demandGap = (foodDemand > 0D ? Math.max(0D, (foodDemand - foodSupply) / foodDemand) : 0D);
		double reserveRisk = Math.max(0D, (6D - foodPerCitizen) / 6D);
		int priority = toPriority((demandGap * .6D + reserveRisk * .4D) * 100D);

		String title = (priority >= FOOD_CRITICAL_PRIORITY ? "Harden food supply chain"
				: priority >= FOOD_ATTENTION_PRIORITY ? "Grow food reserves before expansion"
				: priority >= FOOD_PREP_PRIORITY ? "Bank extra food for low-yield days"
				: "Food reserve is healthy");
		String detail = formatOneDecimal(foodStored) + " kg (" + formatOneDecimal(foodPerCitizen)
				+ " kg/person), supply " + formatOneDecimal(foodSupply)
				+ ", demand " + formatOneDecimal(foodDemand)
				+ " (target 6.0+ kg/person).";

		return new BriefingAction(title, detail, priority, "Open Agriculture", this::openAgricultureFocus);
	}

	private BriefingAction buildRepairAction() {
		Set<Building> buildingSet = settlement.getBuildingManager().getBuildingSet();
		int total = buildingSet.size();
		int malfunctioning = 0;
		int worn = 0;
		double worstWear = 100D;
		Building worstBuilding = null;

		for (Building b : buildingSet) {
			var malfunctionManager = b.getMalfunctionManager();
			if (malfunctionManager.hasMalfunction()) {
				malfunctioning++;
			}

			double wear = malfunctionManager.getWearCondition();
			if (wear < 75D) {
				worn++;
			}

			if (wear < worstWear) {
				worstWear = wear;
				worstBuilding = b;
			}
		}

		double malfunctionRisk = (total > 0 ? (double) malfunctioning / total : 0D);
		double wearRisk = (total > 0 ? (double) worn / total : 0D);
		int priority = toPriority((malfunctionRisk * .7D + wearRisk * .3D) * 100D);

		String title = (priority >= REPAIR_CRITICAL_PRIORITY ? "Fix active malfunctions now"
				: priority >= REPAIR_ATTENTION_PRIORITY ? "Run a preventive maintenance pass"
				: priority >= REPAIR_PREP_PRIORITY ? "Queue quick tune-ups before more build-out"
				: "Maintenance load is stable");
		String detail = malfunctioning + "/" + total + " malfunctioning, " + worn + " under 75% wear."
				+ (worstBuilding != null ? " Worst: " + worstBuilding.getName() + " (" + formatOneDecimal(worstWear) + "%)." : "");

		Building selectedBuilding = worstBuilding;
		return new BriefingAction(title, detail, priority, "Open Repairs", () -> openRepairFocus(selectedBuilding));
	}

	private BriefingAction buildMoraleAction() {
		MoraleSnapshot snapshot = collectMoraleSnapshot();
		double moraleRisk = Math.max(0D, (0.62D - snapshot.averageMorale) / 0.62D);
		double cohesionRisk = Math.max(0D, (0.6D - snapshot.cohesion) / 0.6D);
		double productivityRisk = Math.max(0D, (1D - snapshot.averageProductivityModifier) / 0.3D);
		double mistakeRisk = Math.max(0D, (snapshot.averageMistakeModifier - 1D) / 0.75D);

		int priority = toPriority((moraleRisk * .45D + cohesionRisk * .2D
				+ productivityRisk * .2D + mistakeRisk * .15D) * 100D);
		String title = (priority >= MORALE_CRITICAL_PRIORITY ? "Stabilize morale and cohesion now"
				: priority >= MORALE_ATTENTION_PRIORITY ? "Relieve workload pressure and rebuild cohesion"
				: priority >= MORALE_PREP_PRIORITY ? "Protect morale before output slips"
				: "Morale and cohesion are stable");
		String detail = "Morale " + formatPercent1(snapshot.averageMorale)
				+ ", cohesion " + formatPercent1(snapshot.cohesion)
				+ ", productivity " + formatSignedPercent(snapshot.averageProductivityModifier - 1D)
				+ ", mistake-rate " + formatSignedPercent(snapshot.averageMistakeModifier - 1D) + ".";

		return new BriefingAction(title, detail, priority, "Open Settlement", this::openSettlementDetailsFocus);
	}

	private BriefingAction buildIncidentAction() {
		var chains = settlement.getIncidentChainManager();
		int activeCount = chains.getActiveChainCount();
		double severity = chains.getAverageSeverity();
		double severityScore = (severity * 100D) + (activeCount * 12D);
		int priority = toPriority(severityScore);

		String title = (priority >= INCIDENT_CRITICAL_PRIORITY ? "Break incident cascade now"
				: priority >= INCIDENT_ATTENTION_PRIORITY ? "Manage cascading incidents"
				: priority >= INCIDENT_PREP_PRIORITY ? "Monitor incident pressure"
				: "No active cascades");
		String detail = activeCount + " active chain(s), avg severity "
				+ formatPercent1(severity) + ", productivity "
				+ formatSignedPercent(chains.getProductivityModifier() - 1D)
				+ ", maintenance " + formatSignedPercent(chains.getMaintenanceEfficiencyModifier() - 1D) + ".";

		return new BriefingAction(title, detail, priority, "Open Incidents", this::openIncidentFocus);
	}

	private void openResourceFocus() {
		selectTab(RESOURCE_TAB);
		ContentPanel tool = context.openToolWindow(SettlementWindow.NAME);
		if (tool instanceof SettlementWindow sw) {
			sw.chooseSettlement(settlement);
		}
	}

	private void openAgricultureFocus() {
		selectTab(AGRICULTURE_TAB);
		ContentPanel tool = context.openToolWindow(SettlementWindow.NAME);
		if (tool instanceof SettlementWindow sw) {
			sw.chooseSettlement(settlement);
		}
	}

	private void openSettlementDetailsFocus() {
		context.showDetails(settlement);
	}

	private void openIncidentFocus() {
		selectTab(INCIDENT_TAB);
	}

	private void openWhatIfFocus() {
		selectTab(WHAT_IF_TAB);
	}

	private void openRunwayFocus() {
		selectTab(RUNWAY_TAB);
	}

	private void openRepairFocus(Building worstBuilding) {
		context.openToolWindow(MonitorWindow.NAME);
		if (worstBuilding != null) {
			context.showDetails(worstBuilding);
		}
		else {
			context.showDetails(settlement);
		}
	}

	private void selectTab(String tabName) {
		int index = tabPane.indexOfTab(tabName);
		if (index >= 0) {
			tabPane.setSelectedIndex(index);
		}
	}

	private static int toPriority(double score) {
		double bounded = Math.max(0D, Math.min(100D, score));
		return (int) Math.round(bounded);
	}

	private static String formatOneDecimal(double value) {
		return String.format(Locale.US, "%.1f", value);
	}

	private static String formatPercent(double ratio) {
		return String.format(Locale.US, "%.0f%%", Math.max(0D, ratio) * 100D);
	}

	private static String formatPercent1(double ratio) {
		double bounded = Math.max(0D, ratio) * 100D;
		return String.format(Locale.US, "%.1f%%", bounded);
	}

	private static String formatSignedPercent(double valueAsFraction) {
		return String.format(Locale.US, "%+.1f%%", valueAsFraction * 100D);
	}

	private static String formatMultiplier(double multiplier) {
		return String.format(Locale.US, "x%.2f", multiplier);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	private double readSupplyScore(int resourceID) {
		return readSupplyScore(settlement, resourceID);
	}

	private double readDemandScore(int resourceID) {
		return readDemandScore(settlement, resourceID);
	}

	private static double readSupplyScore(Settlement target, int resourceID) {
		if (target == null) {
			return 1D;
		}
		try {
			return target.getGoodsManager().getSupplyScore(resourceID);
		}
		catch (RuntimeException e) {
			return 1D;
		}
	}

	private static double readDemandScore(Settlement target, int resourceID) {
		if (target == null) {
			return 1D;
		}
		try {
			return target.getGoodsManager().getDemandScoreWithID(resourceID);
		}
		catch (RuntimeException e) {
			return 1D;
		}
	}
	
	/**
	 * Creates the panel for Agriculture.
	 */
	private void createAgriculturePanel() {
  JSpinner areaSpinner;

		JPanel topPanel = new JPanel(new BorderLayout());
		tabPane.add(AGRICULTURE_TAB, topPanel);

		JPanel migPanel = new JPanel(new MigLayout());
		migPanel.setBorder(BorderFactory.createTitledBorder(" Growing Crop "));
		topPanel.add(migPanel, BorderLayout.CENTER);
		 
		JPanel buildingPanel = new JPanel();
		buildingPanel.setBorder(BorderFactory.createTitledBorder(" Select a Farm "));	
		buildingPanel.setToolTipText("Choose a farm from the building combobox in this settlement");
		
		greenhouseBldgs = settlement.getBuildingManager().getBuildings(FunctionType.FARMING);
		
		constructBuildingBox(settlement, greenhouseBldgs);
		buildingPanel.add(buildingBox);

		migPanel.add(buildingPanel, "gap unrelated");
		
		// Create spinner panel
		JPanel spinnerPanel = new JPanel();
		spinnerPanel.setBorder(BorderFactory.createTitledBorder(" Crop Area "));
	
		SpinnerModel spinnerModel = new SpinnerNumberModel(10, 1, 50, 1);

		
		// Go to that selected settlement
		Building bldg = (Building)buildingBox.getSelectedItem();
		Farming farm = null;
		int currentArea = 0;
		if (bldg != null) {
			farm = bldg.getFarming();
			currentArea = farm.getDesignatedCropArea();
		}
		spinnerModel.setValue(currentArea);
				
		areaSpinner = new JSpinner(spinnerModel);
		
		// 1. Get the editor component of your spinner:
		Component spinnerEditor = areaSpinner.getEditor();
		// 2. Get the text field of your spinner's editor:
		JFormattedTextField jftf = ((JSpinner.DefaultEditor) spinnerEditor).getTextField();
		// 3. Set a default size to the text field:
		jftf.setColumns(6);
		spinnerPanel.add(areaSpinner);
		spinnerPanel.setToolTipText("Change the growing area (in sq meters) for each crop in a selected farm");
		
		areaSpinner.addChangeListener(e -> {
			int newArea = (int)spinnerModel.getValue();
			logger.info(settlement, "Setting Growing Area per Crop (in sq meters) to " + newArea + ".");
			
			if (!greenhouseBldgs.isEmpty()) {
				for (Building b: greenhouseBldgs) {
					b.getFarming().setDesignatedCropArea(newArea);
					logger.info(b, newArea + " SM.");
				}
			}
		});
		
		migPanel.add(spinnerPanel);
		
	}

	private void createComputingPanel() {
		JPanel panel = new JPanel(new BorderLayout());
		tabPane.add(COMPUTING_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(20, 20));
		panel.add(topPanel, BorderLayout.NORTH);
	}
	
	private void createEngineeringPanel() {
		JPanel panel = new JPanel(new BorderLayout());
		tabPane.add(ENGINEERING_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(20, 20));
		panel.add(topPanel, BorderLayout.NORTH);
	}

	
	/**
	 * Creates the logistic panel for operation of tasks.
	 */
	private void createLogisticPanel() {
		JPanel mainPanel = new JPanel(new BorderLayout());
		tabPane.add(LOGISTIC_TAB, mainPanel);
		tabPane.setSelectedComponent(mainPanel);

	    JPanel centerPanel = new JPanel(new BorderLayout());
	    mainPanel.add(centerPanel, BorderLayout.CENTER);
	    mainPanel.add(new JLabel("  "), BorderLayout.WEST);
	    mainPanel.add(new JLabel("  "), BorderLayout.EAST);

		JPanel topPanel = new JPanel(new BorderLayout());
		centerPanel.add(topPanel, BorderLayout.NORTH);

		JPanel topBorderPanel = new JPanel(new BorderLayout());
		topPanel.add(topBorderPanel, BorderLayout.NORTH);

		JPanel midPanel = new JPanel(new BorderLayout());
		centerPanel.add(midPanel, BorderLayout.CENTER);

		JPanel southPanel = new JPanel(new BorderLayout());
		centerPanel.add(southPanel, BorderLayout.SOUTH);
		
		// Create the person combo box
		createPersonCombobox(topBorderPanel);

		// Create the task combo box
		createTaskCombobox(topBorderPanel);

		// Create the task queue list
		createTaskQueueList(midPanel);

		// Create the log book panel
		createLogBookPanel(midPanel);
	}

	/**
	 * Creates a digging panel.
	 * 
	 * @return
	 */
	private JPanel createDiggingOverride() {
  JCheckBox overrideDigLocalIceCB;
  JCheckBox overrideDigLocalRegolithCB;
		JPanel borderPanel = new JPanel(new BorderLayout(0, 0));
		borderPanel.setBorder(new EmptyBorder(0, 0, 0, 0));
		borderPanel.setBorder(BorderFactory.createTitledBorder(" In-Situ Resources "));
		borderPanel.setToolTipText("Override the ice and regolith digging");

		// Create override panel.
		JPanel overridePanel = new JPanel(new GridLayout(2, 1, 5, 0));
		overridePanel.setAlignmentX(CENTER_ALIGNMENT);		
		borderPanel.add(overridePanel, BorderLayout.WEST);

		// Create DIG_LOCAL_REGOLITH override check box.
		overrideDigLocalRegolithCB = new JCheckBox("Suspend Digging Regolith     ");
		overrideDigLocalRegolithCB.setAlignmentX(CENTER_ALIGNMENT);
		overrideDigLocalRegolithCB.setToolTipText("Can only execute this task as a planned EVA"); 
		overrideDigLocalRegolithCB.addActionListener(arg0 -> settlement.setProcessOverride(OverrideType.DIG_LOCAL_REGOLITH, overrideDigLocalRegolithCB.isSelected()));
		overrideDigLocalRegolithCB.setSelected(settlement.getProcessOverride(OverrideType.DIG_LOCAL_REGOLITH));
		overridePanel.add(overrideDigLocalRegolithCB);
		
		// Create DIG_LOCAL_ICE override check box.
		overrideDigLocalIceCB = new JCheckBox("Suspend Digging Ice     ");
		overrideDigLocalIceCB.setAlignmentX(CENTER_ALIGNMENT);
		overrideDigLocalIceCB.setToolTipText("Can only execute this task as a planned EVA"); 
		overrideDigLocalIceCB.addActionListener(arg0 -> settlement.setProcessOverride(OverrideType.DIG_LOCAL_ICE, overrideDigLocalIceCB.isSelected()));
		overrideDigLocalIceCB.setSelected(settlement.getProcessOverride(OverrideType.DIG_LOCAL_ICE));
		overridePanel.add(overrideDigLocalIceCB);
		
		AttributePanel probabilityPanel = new AttributePanel(2);
		probabilityPanel.setAlignmentX(CENTER_ALIGNMENT);	
		probabilityPanel.setBorder(new EmptyBorder(2, 5, 2, 5));
		probabilityPanel.setBorder(BorderFactory.createTitledBorder(" Digging Probability "));
		probabilityPanel.setToolTipText("The current ice and regolith digging probability score for this settlement");
		
		// Get the ice and regolith probability scores
		double iceProb = settlement.getIceDemandCache();
		double regolithProb = settlement.getRegolithDemandCache();
		iceProbLabel = probabilityPanel.addRow("Ice Value", "");
		regolithProbLabel = probabilityPanel.addRow("Regolith Value", "");
		iceProbLabel.setText(Math.round(iceProb * 100.0)/100.0 + "");
		regolithProbLabel.setText(Math.round(regolithProb * 100.0)/100.0 + "");
		
		borderPanel.add(probabilityPanel, BorderLayout.CENTER);
		
		return borderPanel;
	}
	
	/**
	 * Creates a water rationing emergency panel.
	 * 
	 * @param topPanel
	 */
	public JPanel createWaterRationingPanel() {
		// Create panel.
		JPanel emerPanel = new JPanel(new BorderLayout());
		emerPanel.setBorder(new EmptyBorder(0, 0, 0, 0));
		emerPanel.setBorder(BorderFactory.createTitledBorder(" State of Emergency Thresholds "));
		emerPanel.setToolTipText("Adjust the threshold for triggering the state of emergency for this settlement");
	
		AttributePanel currentPanel = new AttributePanel(2);
		currentPanel.setAlignmentX(CENTER_ALIGNMENT);	
		emerPanel.add(currentPanel, BorderLayout.CENTER);
			
		// Get the water rationing 
		int currentLevel = settlement.getRationing().getRationingLevel();
		clevelLabel = currentPanel.addRow("Current Water Rationing Level", "");
		clevelLabel.setText(currentLevel + "");
		
		// Set up a textfield for inputting water rationing emergency limit
		waterLimitTextField = new JTextField(10); 
		waterLimitTextField.setAlignmentX(Component.LEFT_ALIGNMENT);
		waterEmergencyLimitCache = Math.max(0, settlement.getRationing().getEmergencyLevel());
		waterLimitTextField.setText(Integer.toString(waterEmergencyLimitCache));
		waterLimitTextField.addActionListener(e -> applyEmergencyWaterLimit(true));
		waterLimitTextField.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				applyEmergencyWaterLimit(false);
			}
		});
		
		currentPanel.addLabelledItem("Emergency Water Rationing Level", waterLimitTextField, 
				"Please input the Emergency Water Rationing Level Limit as an integer");
	
		return emerPanel;
	}
	
	/**
	 * Is it a double number ?
	 * 
	 * @param input
	 * @return
	 */
	public static boolean isDouble(String input) {
	    try {
	        Double.parseDouble(input);
	        return true;
	    } catch (NumberFormatException e) {
	        return false;
	    }
	}
	
	/**
	 * Creates the person combo box.
	 *
	 * @param panel
	 */
	private void createPersonCombobox(JPanel panel) {
      	// Set up combo box model.
		setUpPersonComboBox(settlement);

		JPanel comboBoxPanel = new JPanel(new BorderLayout());
		comboBoxPanel.add(personBox);

		JPanel crewPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		crewPanel.add(comboBoxPanel);

		crewPanel.setBorder(BorderFactory.createTitledBorder(" Crew Member "));
		crewPanel.setToolTipText("Choose the crew member to give a task order");
		personBox.setToolTipText("Choose the crew member to give a task order");

	    panel.add(crewPanel, BorderLayout.WEST);
	}

	/**
	 * Creates the task combo box.
	 *
	 * @param panel
	 */
	private void createTaskCombobox(JPanel panel) {
		DefaultComboBoxModel<TaskFactory> taskComboBoxModel = new DefaultComboBoxModel<>();
      	// Set up combo box model.
	    taskComboBoxModel.addAll(MetaTaskUtil.getPersonTaskFactories());

		// Create comboBox.
		JComboBoxMW<TaskFactory> taskComboBox = new JComboBoxMW<>(taskComboBoxModel);
		taskComboBox.setMaximumRowCount(10);

		JPanel comboBoxPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		comboBoxPanel.add(taskComboBox);

		JPanel taskPanel = new JPanel(new BorderLayout());
		taskPanel.add(comboBoxPanel, BorderLayout.CENTER);

		taskPanel.setBorder(BorderFactory.createTitledBorder(" Task Order "));
		taskPanel.setToolTipText("Choose a task order to give");
		taskComboBox.setToolTipText("Choose a task order to give");

		// Create a button panel
	    JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
	    taskPanel.add(buttonPanel, BorderLayout.SOUTH);

		// Create the add button
	    JButton addButton = new JButton(Msg.getString("BuildingPanelFarming.addButton")); //$NON-NLS-1$
		addButton.setPreferredSize(new Dimension(80, 25));
		addButton.addActionListener(e -> {
				Person selected = (Person) personBox.getSelectedItem();
				TaskFactory task = (TaskFactory) taskComboBox.getSelectedItem();
				selected.getMind().getTaskManager().addPendingTask(new BasicTaskJob(task,
													new RatingScore(1D)), true);

				logBookTA.append(masterClock.getMarsTime().getTruncatedDateTimeStamp()
						+ " - Assigning '" + task.getName() + "' to " + selected + "\n");
		        listUpdate();
				repaint();
		});
		buttonPanel.add(addButton);
		
		// Create the delete button
		JButton delButton = new JButton(Msg.getString("BuildingPanelFarming.delButton")); //$NON-NLS-1$
		delButton.setPreferredSize(new Dimension(80, 25));
		delButton.addActionListener(evt -> {
			if (!list.isSelectionEmpty() && (list.getSelectedValue() != null)) {
				deleteATask();
				listUpdate();
		    	repaint();
			}
		});
		buttonPanel.add(delButton);

	    panel.add(taskPanel, BorderLayout.CENTER);
	}

	/**
	 * Creates the task queue list.
	 *
	 * @param panel
	 */
	private void createTaskQueueList(JPanel panel) {

	    JLabel label = new JLabel("Task Queue", SwingConstants.CENTER);
		StyleManager.applySubHeading(label);
		label.setBorder(new MarsPanelBorder());

	    JPanel taskQueuePanel = new JPanel(new BorderLayout());
	    taskQueuePanel.add(label, BorderLayout.NORTH);

	    JPanel queueListPanel = new JPanel(new BorderLayout());
		queueListPanel.add(taskQueuePanel, BorderLayout.NORTH);

		// Create scroll panel for population list.
		listScrollPanel = new JScrollPane();
		listScrollPanel.setBorder(BorderFactory.createLineBorder(Color.LIGHT_GRAY));

		// Create list model
		listModel = new ListModel();

		// Create list
		list = new JList<>(listModel);
		listScrollPanel.setViewportView(list);
		list.addListSelectionListener(event -> {
		        if (!event.getValueIsAdjusting() && event != null){
					deleteATask();
		        }
		});

		queueListPanel.add(listScrollPanel, BorderLayout.CENTER);
		
		panel.add(queueListPanel, BorderLayout.EAST); // 2nd add
	}


	/**
	 * Creates the log book panel for recording task orders.
	 *
	 * @param panel
	 */
	private void createLogBookPanel(JPanel panel) {

		JLabel logLabel = new JLabel("Log Book", SwingConstants.CENTER);
		StyleManager.applySubHeading(logLabel);
		logLabel.setBorder(new MarsPanelBorder());

	    JPanel logPanel = new JPanel(new BorderLayout());
	    logPanel.add(logLabel, BorderLayout.NORTH);

		// Create an text area
		JPanel textPanel = new JPanel(new BorderLayout()); 
	    textPanel.add(logPanel, BorderLayout.NORTH);

		logBookTA = new JTextArea(8, 25);
		logBookTA.setOpaque(false);
		logBookTA.setEditable(false);
		JScrollPane scrollTextArea = new JScrollPane (logBookTA,
				   ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
				   ScrollPaneConstants.HORIZONTAL_SCROLLBAR_ALWAYS);

		// Monitor the vertical scroll of jta
		new SmartScroller(scrollTextArea, SmartScroller.VERTICAL, SmartScroller.END);

		textPanel.add(scrollTextArea, BorderLayout.CENTER);
		
	    panel.add(textPanel, BorderLayout.CENTER);
	}
	
	/**
	 * Creates the mission tab panel.
	 */
	private void createMissionPanel() {
		JPanel panel = new JPanel(new BorderLayout());
		tabPane.add(MISSION_TAB, panel);

		policyMainPanel = new JPanel(new BorderLayout());
		panel.add(policyMainPanel, BorderLayout.NORTH);
		policyMainPanel.setPreferredSize(new Dimension(200, 125));
		policyMainPanel.setMaximumSize(new Dimension(200, 125));

		// Create a button panel
		JPanel buttonPanel = new JPanel(new GridLayout(4,1));
		policyMainPanel.add(buttonPanel, BorderLayout.CENTER);

		buttonPanel.setBorder(BorderFactory.createTitledBorder("Trading policy "));
		buttonPanel.setToolTipText("Select your trading policy with other settlements");

		ButtonGroup group0 = new ButtonGroup();
		ButtonGroup group1 = new ButtonGroup();

		missionTradeAllowInitiateRB = new JRadioButton(CAN_INITIATE, true);
		missionTradeBlockInitiateRB = new JRadioButton(CANNOT_INITIATE);

		// Set up initial conditions
		if (settlement.isMissionEnable(MissionType.TRADE)) {
			missionTradeAllowInitiateRB.setSelected(true);
			missionTradeBlockInitiateRB.setSelected(false);
		}
		else {
			missionTradeAllowInitiateRB.setSelected(false);
			missionTradeBlockInitiateRB.setSelected(true);
		}

		// Set up initial conditions
		boolean noTrading = false;

		missionTradeRejectAllRB = new JRadioButton(ACCEPT_NO, noTrading);
		missionTradeAcceptRB = new JRadioButton(ACCEPT, !noTrading);

		JLabel selectLabel = new JLabel(" Choose :");
		selectLabel.setMinimumSize(new Dimension(150, 25));
		selectLabel.setPreferredSize(new Dimension(150, 25));

		JPanel innerPanel = new JPanel(new BorderLayout());
		innerPanel.add(selectLabel, BorderLayout.NORTH);

		// Set settlement check boxes
		tradingPartnersPanel = new JPanel();
		tradingPartnersPanel.setLayout(new BoxLayout(tradingPartnersPanel, BoxLayout.Y_AXIS));

		innerPanel.add(tradingPartnersPanel, BorderLayout.CENTER);

		JScrollPane innerScroll = new JScrollPane(innerPanel);

		missionTradeRejectAllRB.setSelected(false);
		missionTradeAcceptRB.setSelected(true);
		missionTradeAcceptRB.setText(ACCEPT + SEE_RIGHT);
		policyMainPanel.add(innerScroll, BorderLayout.EAST);

		group0.add(missionTradeAllowInitiateRB);
		group0.add(missionTradeBlockInitiateRB);

		group1.add(missionTradeRejectAllRB);
		group1.add(missionTradeAcceptRB);

		buttonPanel.add(missionTradeAllowInitiateRB);
		buttonPanel.add(missionTradeBlockInitiateRB);
		buttonPanel.add(missionTradeRejectAllRB);
		buttonPanel.add(missionTradeAcceptRB);

		PolicyRadioActionListener actionListener = new PolicyRadioActionListener();
		missionTradeAllowInitiateRB.addActionListener(actionListener);
		missionTradeBlockInitiateRB.addActionListener(actionListener);
		missionTradeRejectAllRB.addActionListener(actionListener);
		missionTradeAcceptRB.addActionListener(actionListener);

		JPanel prefPanel = new JPanel(new FlowLayout());
		panel.add(prefPanel, BorderLayout.CENTER);
		prefPanel.setBorder(BorderFactory.createTitledBorder("Preferences"));
		prefPanel.setToolTipText("Modify your settlement preference");
		
		prefButton = new JButton();
		prefPanel.add(prefButton);
		prefButton.setText("Go to " + settlement.getName());
		prefButton.addActionListener(e -> {
			Settlement selected = (Settlement) settlementBox.getSelectedItem();
			context.showDetails(selected);
			repaint();
		});

	}

	/**
	 * Sets up trading settlements.
	 */
	private void setupTradingSettlements() {
  Map<String, Settlement> tradingPartners;
		tradingPartnersPanel.removeAll();

		tradingPartners = new HashMap<>();
		for(Settlement s : getOtherSettlements()) {
			JCheckBox cb = new JCheckBox(s.getName(), settlement.isAllowedTradeMission(s));
			cb.addItemListener(e -> {
				boolean selected = e.getStateChange() == ItemEvent.SELECTED;
				Settlement s1 = tradingPartners.get(((JCheckBox) e.getSource()).getText());
				settlement.setAllowTradeMissionFromASettlement(s1, selected);
			});


			tradingPartnersPanel.add(cb);
			tradingPartners.put(s.getName(), s);
		}
		tradingPartnersPanel.revalidate();
		tradingPartnersPanel.repaint();
	}

	private void ensureMissionTradingSettlementsLoaded() {
		if (tradingPartnersPanel == null || !missionTradingPartnersDirty) {
			return;
		}
		long startNanos = System.nanoTime();
		setupTradingSettlements();
		missionTradingPartnersDirty = false;
		if (!missionTradingPartnersFirstOpenLogged) {
			long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
			logger.info(FIRST_OPEN_PREFIX + "Commander mission trading partner panel initialized in "
					+ elapsedMillis + " ms");
			missionTradingPartnersFirstOpenLogged = true;
		}
	}

	/**
	 * Action Listener for trading mission policy.
	 */
	class PolicyRadioActionListener implements ActionListener {
	    @Override
	    public void actionPerformed(ActionEvent event) {
	        JRadioButton button = (JRadioButton) event.getSource();

	        if (button == missionTradeAllowInitiateRB) {
				logger.config("r0 selected");
	        	settlement.setMissionDisable(MissionType.TRADE, false);
	        } else if (button == missionTradeBlockInitiateRB) {
	        	logger.config("r1 selected");
	        	settlement.setMissionDisable(MissionType.TRADE, true);
	        } else if (button == missionTradeRejectAllRB) {
	        	logger.config("r2 selected");
		        disableAllCheckedSettlement();
				missionTradeAcceptRB.setText(ACCEPT);
				policyMainPanel.setEnabled(false);
	        } else if (button == missionTradeAcceptRB) {
	        	logger.config("r3 selected");
				missionTradeAcceptRB.setText(ACCEPT + SEE_RIGHT);
				policyMainPanel.setEnabled(true);
	        }
	    }
	}

	/**
	 * Creates the resource panel.
	 */
	private void createResourcePanel() {
		resourcePanelHost = new JPanel(new BorderLayout());
		resourcePanelHost.add(new JLabel("Open this tab to load resource controls.", SwingConstants.CENTER),
				BorderLayout.CENTER);
		tabPane.add(RESOURCE_TAB, resourcePanelHost);
	}

	private void ensureResourcePanelInitialized() {
		if (resourcePanelInitialized || resourcePanelHost == null) {
			return;
		}
		long startNanos = System.nanoTime();

		resourcePanelHost.removeAll();
		JPanel topPanel = new JPanel(new BorderLayout(20, 20));
		resourcePanelHost.add(topPanel, BorderLayout.NORTH);

		topPanel.add(createDiggingOverride(), BorderLayout.NORTH);
		topPanel.add(createWaterRationingPanel(), BorderLayout.CENTER);

		JPanel buttonPanel = new JPanel(new GridLayout(5,1));
		topPanel.add(buttonPanel, BorderLayout.SOUTH);

		buttonPanel.setBorder(BorderFactory.createTitledBorder(" Pausing Interval"));
		buttonPanel.setToolTipText("Select the time interval for automatic simulation pausing");

		ButtonGroup group = new ButtonGroup();

		JRadioButton pauseNoneRB = new JRadioButton("None", true);
		JRadioButton pause250RB = new JRadioButton("250 millisols");
		JRadioButton pause333RB = new JRadioButton("333 millisols");
		JRadioButton pause500RB = new JRadioButton("500 millisols");
		JRadioButton pause1SolRB = new JRadioButton("1 sol");

		group.add(pauseNoneRB);
		group.add(pause250RB);
		group.add(pause333RB);
		group.add(pause500RB);
		group.add(pause1SolRB);

		buttonPanel.add(pauseNoneRB);
		buttonPanel.add(pause250RB);
		buttonPanel.add(pause333RB);
		buttonPanel.add(pause500RB);
		buttonPanel.add(pause1SolRB);

		pauseNoneRB.addActionListener(e -> masterClock.setCommandPause(false, 1000));
		pause250RB.addActionListener(e -> masterClock.setCommandPause(true, 250));
		pause333RB.addActionListener(e -> masterClock.setCommandPause(true, 333.333));
		pause500RB.addActionListener(e -> masterClock.setCommandPause(true, 500));
		pause1SolRB.addActionListener(e -> masterClock.setCommandPause(true, 999.999));

		resourcePanelInitialized = true;
		resourcePanelHost.revalidate();
		resourcePanelHost.repaint();
		long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
		logger.info(FIRST_OPEN_PREFIX + "Commander resource panel initialized in " + elapsedMillis + " ms");
	}

	private void createSafetyPanel() {
		JPanel panel = new JPanel(new BorderLayout());
		tabPane.add(SAFETY_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(20, 20));
		panel.add(topPanel, BorderLayout.NORTH);
	}

	private void createSciencePanel() {
		JPanel panel = new JPanel(new BorderLayout());
		tabPane.add(SCIENCE_TAB, panel);

		JPanel topPanel = new JPanel(new BorderLayout(20, 20));
		panel.add(topPanel, BorderLayout.NORTH);
	}

    /**
     * Returns a list of other settlements.
     *
     * @return sample long list data
     */
    protected List<Settlement> getOtherSettlements() {
    	List<Settlement> list0 = new ArrayList<>(unitManager.getSettlements());
    	list0.remove(settlement);
    	
        return list0;
    }

	/**
	 * Picks a task and delete it.
	 */
	private void deleteATask() {
		PendingTask n = list.getSelectedValue();
		if (n != null) {
			((Person) personBox.getSelectedItem()).getMind().getTaskManager().removePendingTask(n);
			logBookTA.append("Delete '" + n + "' from the list of task orders.\n");
		}
		else
			listUpdate();
	}

	private void listUpdate() {
		listModel.update();
 		list.validate();
 		list.revalidate();
 		list.repaint();
 		listScrollPanel.validate();
 		listScrollPanel.revalidate();
 		listScrollPanel.repaint();
	}

	/**
	 * Updates the window as time has changed.
	 * 
	 * @param pulse The Clock advance
	 */
	@Override
	public void clockUpdate(ClockPulse pulse) {

		// Update list
		listUpdate();

		// Refresh the active tab first so user interactions stay responsive.
		refreshSelectedCommanderTab();

		// Batch background updates at a lower cadence to avoid EDT stalls.
		if (pulse == null || pulse.isNewIntMillisol()) {
			evaluateAutoContingencies();
			processTradeContracts();
			long now = System.currentTimeMillis();
			if (now - lastBackgroundDashboardRefresh >= BACKGROUND_DASHBOARD_REFRESH_MS) {
				refreshBackgroundCommanderPanels();
				lastBackgroundDashboardRefresh = now;
			}
		}
	}

	private String getSelectedCommanderTabName() {
		if (tabPane == null) {
			return null;
		}
		int selectedIndex = tabPane.getSelectedIndex();
		if (selectedIndex < 0 || selectedIndex >= tabPane.getTabCount()) {
			return null;
		}
		return tabPane.getTitleAt(selectedIndex);
	}

	private void refreshSelectedCommanderTab() {
		String tabName = getSelectedCommanderTabName();
		if (tabName == null) {
			return;
		}

		switch (tabName) {
			case BRIEFING_TAB -> updateBriefingPanel();
			case OBJECTIVE_TAB -> updateObjectivePanel();
			case DRILL_TAB -> updateDrillPanel();
			case INCIDENT_TAB -> updateIncidentPanel();
			case WHAT_IF_TAB -> updateWhatIfProjection();
			case TREND_TAB -> updateTrendPanel();
			case RUNWAY_TAB -> updateRunwayPanel();
			case CONTINGENCY_TAB -> updateContingencyPanel();
			case RISK_TAB -> updateRiskPanel();
			case OPPORTUNITY_TAB -> updateOpportunityPanel();
			case TIMELINE_TAB -> updateTimelinePanel();
			case TRAINING_TAB -> updateTrainingPanel();
			case EVA_PLANNER_TAB -> updateEvaPlannerPanel();
			case CONTRACT_TAB -> updateTradeContractsPanel();
			case DIPLOMATIC_TAB -> updateLunarPanel();
			case MISSION_TAB -> ensureMissionTradingSettlementsLoaded();
			case RESOURCE_TAB -> {
				ensureResourcePanelInitialized();
				updateIceRegolithProbability();
				updateWaterRationing();
			}
			case AGRICULTURE_TAB -> {
				updateGreenhouses();
				updateIceRegolithProbability();
				updateWaterRationing();
			}
			default -> {
				// Static tabs don't require periodic refresh.
			}
		}
	}

	private void refreshBackgroundCommanderPanels() {
		updateBriefingPanel();
		updateObjectivePanel();
		updateDrillPanel();
		updateIncidentPanel();
		updateWhatIfProjection();
		updateTrendPanel();
		updateRunwayPanel();
		updateContingencyPanel();
		updateRiskPanel();
		updateOpportunityPanel();
		updateTimelinePanel();
		updateTrainingPanel();
		updateEvaPlannerPanel();
		updateTradeContractsPanel();
		updateLunarPanel();
		updateGreenhouses();
		updateIceRegolithProbability();
		updateWaterRationing();
	}

	private void updateIceRegolithProbability() {
		if (iceProbLabel == null || regolithProbLabel == null || settlement == null) {
			return;
		}
		// Get the ice and regolith probability scores 
		double iceProb = settlement.getIceDemandCache();
		double regolithProb = settlement.getRegolithDemandCache();
		iceProbLabel.setText(Math.round(iceProb * 100.0)/100.0 + "");
		regolithProbLabel.setText(Math.round(regolithProb * 100.0)/100.0 + "");
	}
	
	private void updateWaterRationing() {
		if (settlement == null) {
			return;
		}

		// Keep labels in sync without forcing modal validation while user types.
		if (clevelLabel != null) {
			int currentLevel = settlement.getRationing().getRationingLevel();
			clevelLabel.setText(Integer.toString(currentLevel));
		}

		if (waterLimitTextField != null && !waterLimitTextField.hasFocus()) {
			int emergencyLevel = Math.max(0, settlement.getRationing().getEmergencyLevel());
			if (waterEmergencyLimitCache != emergencyLevel) {
				waterEmergencyLimitCache = emergencyLevel;
				waterLimitTextField.setText(Integer.toString(emergencyLevel));
			}
		}
	}

	private void applyEmergencyWaterLimit(boolean showErrorDialog) {
		if (settlement == null || waterLimitTextField == null) {
			return;
		}

		String raw = waterLimitTextField.getText();
		String candidate = (raw != null ? raw.trim() : "");
		if (candidate.isEmpty()) {
			restoreEmergencyWaterLimit();
			return;
		}

		int parsedLimit;
		try {
			parsedLimit = Integer.parseInt(candidate);
		}
		catch (NumberFormatException e) {
			if (isDouble(candidate)) {
				parsedLimit = (int) Math.round(Double.parseDouble(candidate));
			}
			else {
				if (showErrorDialog) {
					JOptionPane.showMessageDialog(this,
							"Please enter a valid number for the emergency water rationing level",
							"Input Error", JOptionPane.ERROR_MESSAGE);
				}
				restoreEmergencyWaterLimit();
				return;
			}
		}

		parsedLimit = Math.max(0, parsedLimit);
		settlement.getRationing().setEmergencyLevel(parsedLimit);
		waterEmergencyLimitCache = parsedLimit;
		String normalized = Integer.toString(parsedLimit);
		if (!normalized.equals(waterLimitTextField.getText().trim())) {
			waterLimitTextField.setText(normalized);
		}
	}

	private void restoreEmergencyWaterLimit() {
		if (settlement == null || waterLimitTextField == null) {
			return;
		}

		int fallback = Math.max(0, waterEmergencyLimitCache);
		if (fallback == 0 && waterEmergencyLimitCache < 0) {
			fallback = Math.max(0, settlement.getRationing().getEmergencyLevel());
		}
		waterEmergencyLimitCache = fallback;
		waterLimitTextField.setText(Integer.toString(fallback));
	}
	
	
	/**
	 * Updates the greenhouse list.
	 */
	private void updateGreenhouses() {
		if (settlement == null || greenhouseBldgs == null || buildingBox == null) {
			return;
		}
		List<Building> newList = settlement.getBuildingManager().getBuildings(FunctionType.FARMING);
		
		if (!greenhouseBldgs.equals(newList)) {
			greenhouseBldgs = newList;
			ComboBoxModel<Building> model = buildingBox.getModel();
			((BuildingComboBoxModel)model).replaceGreenhouses(settlement, newList);
		}		
	}
	
	private void disableAllCheckedSettlement() {
		if (tradingPartnersPanel == null) {
			return;
		}
		for(Component c : tradingPartnersPanel.getComponents()) {
			((JCheckBox) c).setSelected(false);
		}
	}

	/**
	 * Table model for ranked risk board rows.
	 */
	private static class RiskBoardTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private List<RiskItem> rows = new ArrayList<>();

		private void update(List<RiskItem> items) {
			rows = new ArrayList<>(items);
			fireTableDataChanged();
		}

		private RiskItem getRiskAt(int rowIndex) {
			if ((rowIndex < 0) || (rowIndex >= rows.size())) {
				return null;
			}
			return rows.get(rowIndex);
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 4;
		}

		@Override
		public String getColumnName(int column) {
			return switch (column) {
				case 0 -> "Priority";
				case 1 -> "Category";
				case 2 -> "Risk";
				case 3 -> "Detail";
				default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return switch (columnIndex) {
				case 0 -> Integer.class;
				default -> String.class;
			};
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			RiskItem row = rows.get(rowIndex);
			return switch (columnIndex) {
				case 0 -> row.priority;
				case 1 -> row.category;
				case 2 -> row.title;
				case 3 -> row.detail;
				default -> null;
			};
		}
	}

	/**
	 * Table model for ranked opportunity board rows.
	 */
	private static class OpportunityBoardTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private List<OpportunityItem> rows = new ArrayList<>();

		private void update(List<OpportunityItem> items) {
			rows = new ArrayList<>(items);
			fireTableDataChanged();
		}

		private OpportunityItem getOpportunityAt(int rowIndex) {
			if ((rowIndex < 0) || (rowIndex >= rows.size())) {
				return null;
			}
			return rows.get(rowIndex);
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 4;
		}

		@Override
		public String getColumnName(int column) {
			return switch (column) {
				case 0 -> "Score";
				case 1 -> "Category";
				case 2 -> "Opportunity";
				case 3 -> "Detail";
				default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return switch (columnIndex) {
				case 0 -> Integer.class;
				default -> String.class;
			};
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			OpportunityItem row = rows.get(rowIndex);
			return switch (columnIndex) {
				case 0 -> row.score;
				case 1 -> row.category;
				case 2 -> row.title;
				case 3 -> row.detail;
				default -> null;
			};
		}
	}

	/**
	 * Table model for EVA route launch windows.
	 */
	private static class EvaPlannerTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private List<EvaRouteWindow> rows = new ArrayList<>();

		private void update(List<EvaRouteWindow> items) {
			rows = new ArrayList<>(items);
			fireTableDataChanged();
		}

		private EvaRouteWindow getWindowAt(int rowIndex) {
			if ((rowIndex < 0) || (rowIndex >= rows.size())) {
				return null;
			}
			return rows.get(rowIndex);
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 9;
		}

		@Override
		public String getColumnName(int column) {
			return switch (column) {
				case 0 -> "Rank";
				case 1 -> "Depart +msol";
				case 2 -> "Local msol";
				case 3 -> "Total";
				case 4 -> "Dust";
				case 5 -> "Rad";
				case 6 -> "Battery";
				case 7 -> "Suit";
				case 8 -> "Assessment";
				default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return switch (columnIndex) {
				case 2 -> Double.class;
				case 8 -> String.class;
				default -> Integer.class;
			};
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			EvaRouteWindow row = rows.get(rowIndex);
			return switch (columnIndex) {
				case 0 -> row.rank;
				case 1 -> row.offsetMillisols;
				case 2 -> round1(row.departureMillisol);
				case 3 -> row.totalRisk;
				case 4 -> row.dustRisk;
				case 5 -> row.radiationRisk;
				case 6 -> row.batteryRisk;
				case 7 -> row.suitWearRisk;
				case 8 -> row.dominantRisk + " | " + row.note;
				default -> null;
			};
		}

		private static double round1(double value) {
			return Math.round(value * 10D) / 10D;
		}
	}

	/**
	 * Table model for inter-colony trade contracts.
	 */
	private static class TradeContractTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private List<TradeContract> rows = new ArrayList<>();

		private void update(List<TradeContract> contracts) {
			rows = new ArrayList<>(contracts);
			fireTableDataChanged();
		}

		private TradeContract getContractAt(int rowIndex) {
			if ((rowIndex < 0) || (rowIndex >= rows.size())) {
				return null;
			}
			return rows.get(rowIndex);
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 9;
		}

		@Override
		public String getColumnName(int column) {
			return switch (column) {
				case 0 -> "ID";
				case 1 -> "Partner";
				case 2 -> "Focus";
				case 3 -> "Status";
				case 4 -> "Reliability";
				case 5 -> "Progress";
				case 6 -> "Next";
				case 7 -> "Credit";
				case 8 -> "Last Outcome";
				default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return switch (columnIndex) {
				case 0, 4, 5, 6 -> Integer.class;
				default -> String.class;
			};
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			TradeContract row = rows.get(rowIndex);
			return switch (columnIndex) {
				case 0 -> row.contractId;
				case 1 -> row.partnerNameAtCreation;
				case 2 -> row.focus.toString();
				case 3 -> row.status;
				case 4 -> Math.round(row.reliability * 100D);
				case 5 -> row.reviewsCompleted;
				case 6 -> (row.active ? row.nextReviewSol : row.getEndSol());
				case 7 -> formatContractCredit(row.netCreditDelta);
				case 8 -> row.lastOutcome;
				default -> null;
			};
		}
	}

	/**
	 * Table model for the What-If projection rows.
	 */
	private static class WhatIfTableModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private List<WhatIfPoint> rows = new ArrayList<>();

		private void update(List<WhatIfPoint> points) {
			rows = new ArrayList<>(points);
			fireTableDataChanged();
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 6;
		}

		@Override
		public String getColumnName(int column) {
			return switch (column) {
				case 0 -> "Sol +";
				case 1 -> "Power %";
				case 2 -> "O2 kg/p";
				case 3 -> "Food kg/p";
				case 4 -> "Morale %";
				case 5 -> "Maint msol";
				default -> "";
			};
		}

		@Override
		public Class<?> getColumnClass(int columnIndex) {
			return switch (columnIndex) {
				case 0 -> Integer.class;
				default -> Double.class;
			};
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			WhatIfPoint row = rows.get(rowIndex);
			return switch (columnIndex) {
				case 0 -> row.solOffset;
				case 1 -> round1(row.batteryPercent);
				case 2 -> round1(row.oxygenPerCitizen);
				case 3 -> round1(row.foodPerCitizen);
				case 4 -> round1(row.moralePercent);
				case 5 -> round1(row.maintenanceBacklog);
				default -> null;
			};
		}

		private static double round1(double value) {
			return Math.round(value * 10D) / 10D;
		}
	}

	/**
	 * Lists model for the tasks in queue.
	 */
	private class ListModel extends AbstractListModel<PendingTask> {

	    /** default serial id. */
	    private static final long serialVersionUID = 1L;

	    private List<PendingTask> list = new ArrayList<>();

	    private ListModel() {
	    	Person selected = (Person) personBox.getSelectedItem();

	    	if (selected != null) {
	        	List<PendingTask> tasks = selected.getMind().getTaskManager().getPendingTasks();
		        if (tasks != null)
		        	list.addAll(tasks);
	    	}
	    }

        @Override
        public PendingTask getElementAt(int index) {
        	PendingTask result = null;

            if ((index >= 0) && (index < list.size())) {
                result = list.get(index);
            }

            return result;
        }

        @Override
        public int getSize() {
        	if (list == null)
        		return 0;
        	return list.size();
        }

        /**
         * Updates the list model.
         */
        public void update() {
        	Person selected = (Person) personBox.getSelectedItem();
        	
        	if (selected != null) {
	        	List<PendingTask> newTasks = selected.getMind().getTaskManager().getPendingTasks();
	
	        	if (newTasks != null) {
                // if the list contains duplicate items, it somehow pass this test
		    		    if (list.size() != newTasks.size() || !list.containsAll(newTasks) || !newTasks.containsAll(list)) {	
		                list = new ArrayList<>(newTasks);
		                fireContentsChanged(this, 0, getSize());
		    		    }
	        	}
        	}
        }
	}
	
	/**
	 * Inner class combo box model for settlements.
	 */
	public class SettlementComboBoxModel extends DefaultComboBoxModel<Settlement>
		implements EntityListener {

		/**
		 * Constructor.
		 */
		public SettlementComboBoxModel() {
			// User DefaultComboBoxModel constructor.
			super();
			// Initialize settlement list.
			updateSettlements();

			// Add addUnitListener
			Collection<Settlement> settlements = unitManager.getSettlements();
			List<Settlement> settlementList = new ArrayList<>(settlements);
			Iterator<Settlement> i = settlementList.iterator();
			while (i.hasNext()) {
				i.next().addEntityListener(this);
			}

		}

		/**
		 * Updates the list of settlements.
		 */
		private void updateSettlements() {
			// Clear all elements
			removeAllElements();

			List<Settlement> settlements = new ArrayList<>();

			// Add the command dashboard button
			if (GameManager.getGameMode() == GameMode.COMMAND) {
				settlements = unitManager.getCommanderSettlements();
			}

			else { 
				settlements.addAll(unitManager.getSettlements());
			}

			Collections.sort(settlements);

			Iterator<Settlement> i = settlements.iterator();
			while (i.hasNext()) {
				addElement(i.next());
			}
		}

		@Override
		public void entityUpdate(EntityEvent event) {
			// Note: Easily 100+ EntityEvent calls every second
			String eventType = event.getType();
			if (EntityEventType.ADD_BUILDING_EVENT.equals(eventType)) {
				Object target = event.getTarget();
				Building building = (Building) target; // overwrite the dummy building object made by the constructor
				BuildingManager mgr = building.getBuildingManager();
				Settlement s = mgr.getSettlement();
				// Set the selected settlement
				changeSettlement(s);
				// Updated ComboBox
				settlementBox.setSelectedItem(s);
			}

			else if (EntityEventType.REMOVE_ASSOCIATED_PERSON_EVENT.equals(eventType)) {
				// Update the number of citizens
				Settlement s = (Settlement) settlementBox.getSelectedItem();
				// Set the selected settlement
				changeSettlement(s);
				
				setUpPersonComboBox(s);
		
				// Set the box opaque
				settlementBox.setOpaque(false);
			}
		}

		/**
		 * Prepares class for deletion.
		 */
		public void destroy() {
			Collection<Settlement> settlements = unitManager.getSettlements();
			List<Settlement> settlementList = new ArrayList<>(settlements);
			Iterator<Settlement> i = settlementList.iterator();
			while (i.hasNext()) {
				i.next().removeEntityListener(this);
			}
		}
	}
	
	/**
	 * Inner class combo box model for buildings.
	 */
	public class BuildingComboBoxModel extends DefaultComboBoxModel<Building>
		implements EntityListener {

		private Settlement settlement;
		private List<Building> bldgs;
		
		/**
		 * Constructor.
		 */
		public BuildingComboBoxModel(Settlement settlement, List<Building> bldgs) {
			// User DefaultComboBoxModel constructor.
			super();
			this.settlement = settlement;
			this.bldgs = bldgs;

			// Add addUnitListener
			Iterator<Building> i = bldgs.iterator();
			while (i.hasNext()) {
				Building b = i.next();
				b.addEntityListener(this);
				addElement(b);
			}
		}

		public void replaceGreenhouses(Settlement newSettlement, List<Building> newBldgs) {
			// Remove previous EntityListener and elements
			Iterator<Building> i = bldgs.iterator();
			while (i.hasNext()) {
				Building b = i.next();
				b.removeEntityListener(this);
				removeElement(b);
			}
				
			this.settlement = newSettlement;
			this.bldgs = newBldgs;
			
			// Add addUnitListener
			Iterator<Building> ii = newBldgs.iterator();
			while (ii.hasNext()) {
				Building b = ii.next();
				b.addEntityListener(this);
				addElement(b);
			}
		}
		
		/**
		 * Prepares class for deletion.
		 */
		public void destroy() {
			Iterator<Building> i = bldgs.iterator();
			while (i.hasNext()) {
				i.next().removeEntityListener(this);
			}
		}

		@Override
		public void entityUpdate(EntityEvent event) {
			// Note: Easily 100+ EntityEvent calls every second
			String eventType = event.getType();
			if (EntityEventType.ADD_BUILDING_EVENT.equals(eventType)) {
				Object target = event.getTarget();
				Building b = (Building) target; // overwrite the dummy building object made by the constructor
				
				if (b.getBuildingManager().getSettlement().equals(this.settlement)) {
					b.addEntityListener(this);
					addElement(b);
				}
			}
			else if (EntityEventType.REMOVE_BUILDING_EVENT.equals(eventType)) {
				Object target = event.getTarget();
				Building b = (Building) target; // overwrite the dummy building object made by the constructor

				if (b.getBuildingManager().getSettlement().equals(this.settlement)) {
					b.removeEntityListener(this);
					removeElement(b);
				}
			}
		}
	}
}
