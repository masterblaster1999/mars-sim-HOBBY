/*
 * Mars Simulation Project
 * TabPanelExplainability.java
 * @date 2026-02-28
 */
package com.mars_sim.ui.swing.unit_window.structure;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

import com.mars_sim.core.structure.IncidentChainManager.InterventionType;
import com.mars_sim.core.structure.LogisticsBottleneckSimulator.WorkType;
import com.mars_sim.core.structure.Settlement;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.ui.swing.ImageLoader;
import com.mars_sim.ui.swing.StyleManager;
import com.mars_sim.ui.swing.TemporalComponent;
import com.mars_sim.ui.swing.UIContext;
import com.mars_sim.ui.swing.entitywindow.EntityTabPanel;
import com.mars_sim.ui.swing.utils.AttributePanel;
import com.mars_sim.ui.swing.utils.SwingHelper;

/**
 * Explainability panel for understanding active settlement failure modes.
 */
class TabPanelExplainability extends EntityTabPanel<Settlement> implements TemporalComponent {

	private static final String WARN_ICON = "warn";

	private static final double TARGET_AIR_PRESSURE = 34D;
	private static final double AIR_PRESSURE_WARNING = 30D;
	private static final double AIR_PRESSURE_CRITICAL = 26D;

	private static final double MORALE_WARNING = .52D;
	private static final double MORALE_CRITICAL = .42D;

	private static final double POWER_DEFICIT_WARNING = .10D;
	private static final double POWER_DEFICIT_CRITICAL = .25D;

	private static final double BACKLOG_WARNING = 15D;
	private static final double BACKLOG_CRITICAL = 30D;

	private JLabel riskLabel;
	private JLabel airStatusLabel;
	private JLabel moraleStatusLabel;
	private JLabel productionStatusLabel;
	private JLabel incidentEffectsLabel;

	private JTextArea whyArea;
	private JTextArea fixesArea;
	private JTextArea chainsArea;

	private JButton loadSheddingButton;
	private JButton crewRecoveryButton;
	private JButton maintenanceSurgeButton;
	private JLabel actionStatusLabel;

	/**
	 * Constructor.
	 */
	public TabPanelExplainability(Settlement settlement, UIContext context) {
		super(
			"Why Is This Happening?",
			ImageLoader.getIconByName(WARN_ICON),
			"Failure explainability and direct fixes",
			context, settlement
		);
	}

	@Override
	protected void buildUI(JPanel content) {

		AttributePanel overview = new AttributePanel(5);
		overview.setBorder(SwingHelper.createLabelBorder("Failure Diagnostics"));
		content.add(overview, BorderLayout.NORTH);

		riskLabel = overview.addTextField("Overall Risk", "", null);
		airStatusLabel = overview.addTextField("Air Pressure", "", null);
		moraleStatusLabel = overview.addTextField("Morale", "", null);
		productionStatusLabel = overview.addTextField("Production", "", null);
		incidentEffectsLabel = overview.addTextField("Incident Effects", "", null);

		JPanel details = new JPanel();
		details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
		content.add(details, BorderLayout.CENTER);

		whyArea = createTextBlock("Why is this happening?", 8);
		details.add(whyArea);
		details.add(Box.createVerticalStrut(6));

		fixesArea = createTextBlock("Direct fixes", 8);
		details.add(fixesArea);
		details.add(Box.createVerticalStrut(6));

		chainsArea = createTextBlock("Active incident chains", 6);
		details.add(chainsArea);
		details.add(Box.createVerticalStrut(6));

		JPanel actionPanel = new JPanel(new GridLayout(1, 3, 8, 0));
		actionPanel.setBorder(SwingHelper.createLabelBorder("Targeted Interventions"));
		details.add(actionPanel);
		details.add(Box.createVerticalStrut(6));

		loadSheddingButton = new JButton("Load Shedding");
		loadSheddingButton.setToolTipText("Cuts power strain quickly; comfort and productivity dip.");
		loadSheddingButton.addActionListener(e -> applyIntervention(InterventionType.LOAD_SHEDDING));
		actionPanel.add(loadSheddingButton);

		crewRecoveryButton = new JButton("Crew Recovery");
		crewRecoveryButton.setToolTipText("Improves morale and errors; slows maintenance throughput.");
		crewRecoveryButton.addActionListener(e -> applyIntervention(InterventionType.CREW_RECOVERY));
		actionPanel.add(crewRecoveryButton);

		maintenanceSurgeButton = new JButton("Maintenance Surge");
		maintenanceSurgeButton.setToolTipText("Speeds repairs; raises accidents and operations strain.");
		maintenanceSurgeButton.addActionListener(e -> applyIntervention(InterventionType.MAINTENANCE_SURGE));
		actionPanel.add(maintenanceSurgeButton);

		actionStatusLabel = new JLabel("No intervention applied.");
		details.add(actionStatusLabel);

		refreshDiagnostics();
	}

	private JTextArea createTextBlock(String title, int rows) {
		JTextArea area = new JTextArea(rows, 32);
		area.setEditable(false);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setBorder(BorderFactory.createCompoundBorder(
				SwingHelper.createLabelBorder(title),
				BorderFactory.createEmptyBorder(6, 6, 6, 6)));
		return area;
	}

	private void applyIntervention(InterventionType intervention) {
		String result = getEntity().getIncidentChainManager().applyIntervention(intervention);
		actionStatusLabel.setText(result);
		refreshDiagnostics();
	}

	@Override
	public void clockUpdate(ClockPulse pulse) {
		refreshDiagnostics();
	}

	private void refreshDiagnostics() {
		if (riskLabel == null) {
			return;
		}

		var settlement = getEntity();
		var grid = settlement.getPowerGrid();
		var morale = settlement.getColonistMoraleDynamics();
		var chains = settlement.getIncidentChainManager();
		var logistics = settlement.getLogisticsBottleneckSimulator();

		Metrics m = new Metrics();
		m.airPressure = settlement.getAirPressure();
		m.avgMorale = morale.getSettlementAverageMorale();
		m.cohesion = morale.getSettlementCohesion();
		m.powerRequired = Math.max(0D, grid.getRequiredPower());
		m.powerGenerated = Math.max(0D, grid.getGeneratedPower());
		if ((m.powerRequired > 0D) && (m.powerGenerated < m.powerRequired)) {
			m.powerDeficit = (m.powerRequired - m.powerGenerated) / m.powerRequired;
		}
		else {
			m.powerDeficit = 0D;
		}
		m.maintenanceBacklog = logistics.getTotalBacklog(WorkType.MAINTENANCE);
		m.constructionBacklog = logistics.getTotalBacklog(WorkType.CONSTRUCTION);
		m.activeChains = chains.getActiveChainCount();
		m.averageSeverity = chains.getAverageSeverity();
		m.operationalPressure = chains.getOperationalPressure();
		m.productivityModifier = chains.getProductivityModifier();
		m.maintenanceEfficiencyModifier = chains.getMaintenanceEfficiencyModifier();
		m.moralePenalty = chains.getMoralePenalty();
		var dustStorm = settlement.getDustStorm();
		m.stormType = (dustStorm != null ? dustStorm.getType().name() : "NONE");

		riskLabel.setText(buildRiskSummary(m));
		airStatusLabel.setText(StyleManager.DECIMAL_KPA.format(m.airPressure)
				+ " (target " + StyleManager.DECIMAL_KPA.format(TARGET_AIR_PRESSURE) + ")");
		moraleStatusLabel.setText(formatPercent1(m.avgMorale)
				+ " morale, " + formatPercent1(m.cohesion) + " cohesion");
		productionStatusLabel.setText(StyleManager.DECIMAL_KW.format(m.powerGenerated)
				+ " generated / " + StyleManager.DECIMAL_KW.format(m.powerRequired)
				+ ", maintenance backlog " + StyleManager.DECIMAL_MSOL.format(m.maintenanceBacklog)
				+ ", construction backlog " + StyleManager.DECIMAL_MSOL.format(m.constructionBacklog));
		incidentEffectsLabel.setText("Productivity " + formatSignedPercent(m.productivityModifier - 1D)
				+ ", maintenance " + formatSignedPercent(m.maintenanceEfficiencyModifier - 1D)
				+ ", morale penalty " + formatSignedPercent(-m.moralePenalty));

		whyArea.setText(buildWhyText(m));
		fixesArea.setText(buildFixesText(m));
		chainsArea.setText(buildChainsText(chains.getActiveChainSummaries()));
		chainsArea.setCaretPosition(0);

		boolean hasActive = (m.activeChains > 0);
		loadSheddingButton.setEnabled(hasActive);
		crewRecoveryButton.setEnabled(hasActive);
		maintenanceSurgeButton.setEnabled(hasActive);
	}

	private String buildWhyText(Metrics m) {
		StringBuilder text = new StringBuilder();

		boolean oxygenRisk = (m.airPressure < AIR_PRESSURE_WARNING);
		boolean moraleRisk = (m.avgMorale < MORALE_WARNING);
		boolean productionRisk = hasProductionStall(m);

		if (!oxygenRisk && !moraleRisk && !productionRisk && (m.activeChains == 0)) {
			text.append("No immediate failure cascade detected.\n")
				.append("Signals are inside normal range, so keep monitoring drift in pressure, morale, and backlogs.");
			return text.toString();
		}

		if (oxygenRisk) {
			text.append("Oxygen-drop risk: air pressure is ")
				.append(formatOneDecimal(m.airPressure))
				.append(" kPa, below the warning band (")
				.append(formatOneDecimal(AIR_PRESSURE_WARNING))
				.append(" kPa).\n");
			if (m.powerDeficit > 0D) {
				text.append("Power deficit is constraining life-support headroom (deficit ")
					.append(formatPercent1(m.powerDeficit)).append(").\n");
			}
			if (m.activeChains > 0) {
				text.append("Incident chain pressure is active, increasing stabilization drag.\n");
			}
			text.append('\n');
		}

		if (moraleRisk) {
			text.append("Morale-crash risk: average morale is ")
				.append(formatPercent1(m.avgMorale))
				.append(" and cohesion is ")
				.append(formatPercent1(m.cohesion))
				.append(".\n");
			if (m.operationalPressure > .45D) {
				text.append("Operational pressure is elevated (")
					.append(formatPercent1(m.operationalPressure))
					.append("), which amplifies morale decay.\n");
			}
			if (m.maintenanceBacklog > BACKLOG_WARNING) {
				text.append("Maintenance backlog is high and keeps crews in reactive mode.\n");
			}
			text.append('\n');
		}

		if (productionRisk) {
			text.append("Production-stall risk: power generated (")
				.append(StyleManager.DECIMAL_KW.format(m.powerGenerated))
				.append(") is below required load (")
				.append(StyleManager.DECIMAL_KW.format(m.powerRequired))
				.append("), or work queues are saturated.\n");
			text.append("Backlogs: maintenance ")
				.append(StyleManager.DECIMAL_MSOL.format(m.maintenanceBacklog))
				.append(", construction ")
				.append(StyleManager.DECIMAL_MSOL.format(m.constructionBacklog))
				.append(".\n");
			if (!"NONE".equals(m.stormType)) {
				text.append("Weather pressure from dust storm type ")
					.append(m.stormType.toLowerCase(Locale.US).replace('_', ' '))
					.append(" is likely contributing.\n");
			}
		}

		return text.toString().trim();
	}

	private String buildFixesText(Metrics m) {
		StringBuilder text = new StringBuilder();

		boolean oxygenRisk = (m.airPressure < AIR_PRESSURE_WARNING);
		boolean moraleRisk = (m.avgMorale < MORALE_WARNING);
		boolean productionRisk = hasProductionStall(m);

		if (oxygenRisk) {
			text.append("1) Prioritize life-support power: keep required generation above demand with a reserve margin.\n")
				.append("2) If incident chains are active, apply Load Shedding now to reduce power strain quickly.\n")
				.append("3) Clear maintenance blockers on pressure-control and life-support buildings first.\n\n");
		}

		if (moraleRisk) {
			text.append("1) Apply Crew Recovery when chains are active to lower mistake pressure and morale penalty.\n")
				.append("2) Reduce operational pressure by trimming non-critical workloads for 1-2 sols.\n")
				.append("3) Improve cohesion drivers: leadership coverage, rest windows, and recreation throughput.\n\n");
		}

		if (productionRisk) {
			text.append("1) Restore power balance first; if unresolved, apply Load Shedding to stabilize demand.\n")
				.append("2) If backlogs stay high, use Maintenance Surge to recover repair throughput.\n")
				.append("3) Burn down maintenance and construction backlog below ")
				.append(formatOneDecimal(BACKLOG_WARNING))
				.append(" msol each to remove queue drag.\n\n");
		}

		if ((m.activeChains > 0) && text.isEmpty()) {
			text.append("Incident chains are active. Apply one intervention and observe severity trend for a sol.");
		}
		else if (text.isEmpty()) {
			text.append("No urgent fixes needed right now.\n")
				.append("Keep a 10%+ power margin, maintain morale above ")
				.append(formatPercent1(MORALE_WARNING))
				.append(", and hold queues under ")
				.append(formatOneDecimal(BACKLOG_WARNING))
				.append(" msol.");
		}

		return text.toString().trim();
	}

	private String buildChainsText(List<String> summaries) {
		if ((summaries == null) || summaries.isEmpty()) {
			return "No active incident chains.\n"
				+ "Intervention buttons enable automatically when a cascade starts.";
		}

		StringBuilder text = new StringBuilder();
		text.append("Cascades in progress:\n");
		for (String summary : summaries) {
			text.append(" - ").append(summary).append('\n');
		}
		return text.toString().trim();
	}

	private boolean hasProductionStall(Metrics m) {
		return (m.powerDeficit >= POWER_DEFICIT_WARNING)
				|| (m.maintenanceBacklog >= BACKLOG_WARNING)
				|| (m.constructionBacklog >= BACKLOG_WARNING)
				|| ((m.activeChains > 0) && (m.operationalPressure >= .45D));
	}

	private String buildRiskSummary(Metrics m) {
		double oxygenRisk = clamp((TARGET_AIR_PRESSURE - m.airPressure) / TARGET_AIR_PRESSURE, 0D, 1D);
		double moraleRisk = clamp((.62D - m.avgMorale) / .62D, 0D, 1D);
		double backlogRisk = clamp((m.maintenanceBacklog + m.constructionBacklog) / 80D, 0D, 1D);
		double incidentRisk = clamp((m.activeChains * .2D) + (m.averageSeverity * .6D), 0D, 1D);
		double score = (oxygenRisk * .3D)
				+ (moraleRisk * .25D)
				+ (m.powerDeficit * .2D)
				+ (backlogRisk * .15D)
				+ (incidentRisk * .1D);

		String severity;
		if ((m.airPressure < AIR_PRESSURE_CRITICAL)
				|| (m.avgMorale < MORALE_CRITICAL)
				|| (m.powerDeficit >= POWER_DEFICIT_CRITICAL)
				|| (m.maintenanceBacklog >= BACKLOG_CRITICAL)
				|| (m.constructionBacklog >= BACKLOG_CRITICAL)
				|| (score >= .65D)) {
			severity = "Critical";
		}
		else if (score >= .35D) {
			severity = "Elevated";
		}
		else {
			severity = "Stable";
		}

		return severity + " (" + formatPercent1(score) + " composite risk)";
	}

	private static String formatOneDecimal(double value) {
		return String.format(Locale.US, "%.1f", value);
	}

	private static String formatPercent1(double ratio) {
		return String.format(Locale.US, "%.1f%%", Math.max(0D, ratio) * 100D);
	}

	private static String formatSignedPercent(double valueAsFraction) {
		return String.format(Locale.US, "%+.1f%%", valueAsFraction * 100D);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}

	private static class Metrics {
		private double airPressure;
		private double avgMorale;
		private double cohesion;
		private double powerRequired;
		private double powerGenerated;
		private double powerDeficit;
		private double maintenanceBacklog;
		private double constructionBacklog;
		private int activeChains;
		private double averageSeverity;
		private double operationalPressure;
		private double productivityModifier;
		private double maintenanceEfficiencyModifier;
		private double moralePenalty;
		private String stormType;
	}
}
