/*
 * Mars Simulation Project
 * ToolToolBar.java
 * @date 2025-10-18
 * @author Scott Davis
 */
package com.mars_sim.ui.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.LinearGradientPaint;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.time.format.DateTimeFormatter;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import javax.swing.SwingConstants;
import javax.swing.border.BevelBorder;
import javax.swing.border.SoftBevelBorder;

import com.mars_sim.core.time.MarsTime;
import com.mars_sim.core.time.MarsTimeFormat;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.core.tool.Msg;
import com.mars_sim.ui.swing.astroarts.OrbitViewer;
import com.mars_sim.ui.swing.tool.commander.CommanderWindow;
import com.mars_sim.ui.swing.tool.entitybrowser.EntityBrowser;
import com.mars_sim.ui.swing.tool.guide.GuideWindow;
import com.mars_sim.ui.swing.tool.missionwizard.MissionCreate;
import com.mars_sim.ui.swing.tool.monitor.MonitorWindow;
import com.mars_sim.ui.swing.tool.navigator.NavigatorWindow;
import com.mars_sim.ui.swing.tool.resupply.ResupplyWindow;
import com.mars_sim.ui.swing.tool.search.SearchWindow;
import com.mars_sim.ui.swing.tool.settlement.SettlementWindow;
import com.mars_sim.ui.swing.tool.time.MarsCalendarDisplay;
import com.mars_sim.ui.swing.tool.time.TimeTool;
import com.mars_sim.ui.swing.utils.SaveDialog;
import com.mars_sim.ui.swing.utils.SwingHelper;

/**
 * The ToolToolBar class is a UI toolbar for holding tool buttons. There should
 * only be one instance and it is contained in the top level window.
 */
public class ToolToolBar extends JToolBar implements ActionListener {

	/** default serial id. */
	private static final long serialVersionUID = 1L;
	
	// May add back: private static final Logger logger = Logger.getLogger(ToolToolBar.class.getName())
	
	private static final String SAVE = "SAVE";
	private static final String SAVEAS = "SAVEAS";
	private static final String EXIT = "EXIT";
	private static final String MARSCAL = "MARS-CAL";
	private static final int TOOL_BUTTON_SIZE = 25;

	private static final DateTimeFormatter SHORT_TIMESTAMP_FORMATTER = 
			DateTimeFormatter.ofPattern("yyyy-MMM-dd HH:mm");

	private static final String SOL = "Sol:";
	private static final String MONTH_PREFIX = "Month : ";
	private static final String WEEKSOL_PREFIX = "Weeksol : ";
	private static final String MAIN_WIKI = "main-wiki";
	
	private static final String WIKI_URL = Msg.getString("ToolToolBar.wiki.url"); //$NON-NLS-1$
	
	private UIContext context;

	private MarsCalendarDisplay calendarDisplay; 
	
	private JLabel monthLabel;
	private JLabel weeksolLabel;

	private JLabel earthDate;
	private JLabel missionSol;
	private JLabel marsTime;
	
	private JPanel calendarPane;
	private JDialog calendarPopup;
	private MasterClock masterClock;
	private String lastMissionSolText;
	private String lastEarthDateText;
	private String lastMarsTimeText;

	/**
	 * Constructs a ToolToolBar object.
	 * 
	 * @param parentMainWindow the main window pane
	 */
	public ToolToolBar(UIContext context) {

		// Use JToolBar constructor
		super();

		// Initialize data members
		this.context = context;
		masterClock = context.getSimulation().getMasterClock();

		// Set name
		setName(Msg.getString("ToolToolBar.toolbar")); //$NON-NLS-1$

		setRollover(true);
		
		setAlignmentY(Component.CENTER_ALIGNMENT);
		setAlignmentX(Component.CENTER_ALIGNMENT);
		
		addSeparator(new Dimension(20, 20));
		
		// Prepare tool buttons
		prepareToolButtons();

		createDatePanel();
	
		addSeparator(new Dimension(20, 20));
		
		calendarPane = setupCalendarPanel(masterClock.getMarsTime());	

		addToolButton(MARSCAL, "Mars Calendar", "schedule");
		
		addSeparator(new Dimension(20, 20));

		addToolButton(SAVE, withShortcut(Msg.getString("mainMenu.save"), "Ctrl+S"), "action/save"); //$NON-NLS-1$
		addToolButton(SAVEAS, withShortcut(Msg.getString("mainMenu.saveAs"), "Ctrl+A"), "action/saveAs"); //$NON-NLS-1$
		addToolButton(EXIT, withShortcut(Msg.getString("mainMenu.exit"), "Ctrl+X"), "action/exit"); //$NON-NLS-1$

		addSeparator(new Dimension(20, 20));

		// Add wiki button
		addToolButton(MAIN_WIKI, "Wiki Guide", GuideWindow.wikiIcon);
		// Add orbit viewer
		addToolButton(OrbitViewer.NAME, "Orbit Viewer", OrbitViewer.ICON);
		// Add guide button
		addToolButton(GuideWindow.NAME, withShortcut("Help Guide", "Ctrl+G"), GuideWindow.guideIcon);
		
		addSeparator(new Dimension(20, 20));
		
		incrementClocks(masterClock);
	}

	/** 
	 * Prepares tool buttons.
	 */
	private void prepareToolButtons() {

		// Add Tools buttons
		addToolButton(NavigatorWindow.NAME, withShortcut(NavigatorWindow.TITLE, "F1"), NavigatorWindow.ICON);
		addToolButton(SearchWindow.NAME, withShortcut(SearchWindow.TITLE, "F2"), SearchWindow.ICON);
		addToolButton(TimeTool.NAME, withShortcut(TimeTool.TITLE, "F3"), TimeTool.ICON);
		addToolButton(MonitorWindow.NAME, withShortcut(MonitorWindow.TITLE, "F4"), MonitorWindow.ICON);
		addToolButton(MissionCreate.NAME, withShortcut(MissionCreate.TITLE, "F5"), MissionCreate.ICON);
		addToolButton(SettlementWindow.NAME, withShortcut(SettlementWindow.TITLE, "F6"), SettlementWindow.ICON);
		addToolButton(ResupplyWindow.NAME, withShortcut(ResupplyWindow.TITLE, "F8"), ResupplyWindow.ICON);
		addToolButton(CommanderWindow.NAME, withShortcut(CommanderWindow.TITLE, "F9"), CommanderWindow.ICON);
		addToolButton(EntityBrowser.NAME, "Entity Browser", EntityBrowser.ICON);

		addSeparator(new Dimension(20, 20));
	}
  
	
	/**
	 * Creates the date panel and add it to the tool tool bar.
	 */
	private void createDatePanel() {
		
		JPanel timePanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
		
		marsTime = createTextLabel(12, Font.PLAIN, true, true, "Mars Coordinated Time (MCT) for Mars. Format: 'Orbit-Month-Sol:Millisols Weeksol'");
		timePanel.add(marsTime);		
	
		missionSol = createTextLabel(12, Font.BOLD, false, false, "Simulation Sol Count");
		timePanel.add(missionSol);
		
		earthDate = createTextLabel(12, Font.PLAIN, false, true, "Greenwich Mean Time (GMT) for Earth");
		timePanel.add(earthDate);
		
		add(timePanel);
	}
	
	/**
	 * Adds a tool bar button.
	 * 
	 * @param toolName
	 * @param tooltip
	 * @param iconKey
	 */
	private void addToolButton(String toolName, String tooltip, String iconKey) {
		addToolButton(toolName, tooltip, ImageLoader.getIconByName(iconKey));
	}

	/**
	 * Adds a tool bar button.
	 * 
	 * @param toolName
	 * @param tooltip
	 * @param icon
	 */
	private void addToolButton(String toolName, String tooltip, Icon icon) {
		JButton toolButton = new JButton(icon);
		toolButton.setActionCommand(toolName);
		toolButton.setPreferredSize(new Dimension(TOOL_BUTTON_SIZE, TOOL_BUTTON_SIZE));
		toolButton.setMaximumSize(new Dimension(TOOL_BUTTON_SIZE, TOOL_BUTTON_SIZE));
		toolButton.setMargin(new Insets(2, 2, 2, 2));
		toolButton.setFocusable(false);
		toolButton.putClientProperty("JButton.buttonType", "toolBarButton");
		toolButton.setToolTipText(tooltip);
		toolButton.getAccessibleContext().setAccessibleName(toolName);
		toolButton.getAccessibleContext().setAccessibleDescription(tooltip);
		toolButton.addActionListener(this);
		add(toolButton);
	}

	private static String withShortcut(String label, String shortcut) {
		if (shortcut == null || shortcut.isBlank()) {
			return label;
		}
		return label + " (" + shortcut + ")";
	}
	
	
	/**
	 * Creates text label.
	 * 
	 * @param size
	 * @param style
	 * @param tooltip
	 * @return
	 */
	private JLabel createTextLabel(int size, int style, boolean isFront, boolean haveBorder, String tooltip) {
		Icon icon = null;
		if (haveBorder) {
			icon = new Icon() {
				@Override public void paintIcon(Component c, Graphics g, int x, int y) {
					Graphics2D g2  = (Graphics2D)g.create();
			        Point2D start  = new Point2D.Float(0f, 0f);
			        Point2D end    = new Point2D.Float(99f, 0f);
			        float[] dist   = {0.0f, 0.5f, 1.0f};
			        Color[] colors = { Color.YELLOW, Color.ORANGE, Color.WHITE};
			        g2.setPaint(new LinearGradientPaint(start, end, dist, colors));
			        g2.fillRect(x, y, 100, 10);
			        g2.dispose();
				}
			      @Override public int getIconWidth()  { return 10; }
			      @Override public int getIconHeight() { return 10; }
			};
		}
		
		JLabel label = new JLabel();
		label.setVerticalAlignment(SwingConstants.CENTER);
		label.setAlignmentY(SwingConstants.CENTER);
		label.setFont(new Font(Font.SANS_SERIF, style, size));
		if (haveBorder) {
			if (isFront) {
				label.setBorder(BorderFactory.createMatteBorder(2, 2, 2, 0, icon));
			}
			else {
				label.setBorder(BorderFactory.createMatteBorder(2, 0, 2, 2, icon));
			}
		}
		else {
			label.setBorder(new SoftBevelBorder(BevelBorder.RAISED));
		}
		label.setToolTipText(tooltip);
		return label;
	}

	private JPanel setupCalendarPanel(MarsTime marsClock) {
		JPanel innerPane = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 2));

		calendarDisplay = new MarsCalendarDisplay(marsClock);
		innerPane.add(calendarDisplay);

		final JPanel midPane = new JPanel(new BorderLayout(2, 2));

		midPane.add(innerPane, BorderLayout.CENTER);
		midPane.setBorder(new BevelBorder(BevelBorder.LOWERED, Color.ORANGE, new Color(210, 105, 30)));

		final JPanel outerPane = new JPanel(new BorderLayout(2, 2));
		outerPane.add(midPane, BorderLayout.CENTER);

		// Create Martian month/weeksol labels
    	monthLabel = new JLabel("", SwingConstants.CENTER);
    	weeksolLabel = new JLabel("", SwingConstants.CENTER);
		updateCalendarLabels(marsClock);

		JPanel monthPane = new JPanel(new GridLayout(2, 1));
		monthPane.add(weeksolLabel, SwingConstants.CENTER);
		monthPane.add(monthLabel, SwingConstants.CENTER);
		midPane.add(monthPane, BorderLayout.NORTH);
		
    	return outerPane;
	}

	/**
	 * Increments the label of both the earth and mars clocks.
	 * 
	 * @param master
	 */
	public void incrementClocks(MasterClock master) {
		String missionSolText = SOL + master.getMarsTime().getMissionSol();
		if (!missionSolText.equals(lastMissionSolText)) {
			missionSol.setText(missionSolText);
			lastMissionSolText = missionSolText;
		}

		String earthDateText = master.getEarthTime().format(SHORT_TIMESTAMP_FORMATTER);
		if (!earthDateText.equals(lastEarthDateText)) {
			earthDate.setText(earthDateText);
			lastEarthDateText = earthDateText;
		}

		String marsTimeText = master.getMarsTime().getTruncatedDateTimeStamp();
		if (!marsTimeText.equals(lastMarsTimeText)) {
			marsTime.setText(marsTimeText);
			lastMarsTimeText = marsTimeText;
		}
	}

	/** 
	 * ActionListener method overridden.
	 */
	@Override
	public void actionPerformed(ActionEvent event) {

		switch(event.getActionCommand()) {
			case SAVE:
				SaveDialog.create(context.getTopFrame(), context.getSimulation(), true);
				break;

			case SAVEAS:
				SaveDialog.create(context.getTopFrame(), context.getSimulation(), false);
				break;

			case EXIT:
				context.requestEndSimulation();
				break;
			
			case MARSCAL:
				toggleCalendarPopup();
				break;
				
			case MAIN_WIKI:
				SwingHelper.openBrowser(WIKI_URL);
				break;
				
			case MissionCreate.NAME:
				MissionCreate.create(context);
				break;
				
			default:
				context.openToolWindow(event.getActionCommand());
				break;
		}
	}

	private void toggleCalendarPopup() {
		if (calendarPopup != null && calendarPopup.isDisplayable()) {
			calendarPopup.dispose();
			calendarPopup = null;
			return;
		}

		MarsTime mc = masterClock.getMarsTime();
		calendarDisplay.update(mc);
		updateCalendarLabels(mc);

		calendarPopup = SwingHelper.createPopupWindow(calendarPane, -1, -1, -75, 20);
		calendarPopup.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				calendarPopup = null;
			}
		});
		calendarPopup.setVisible(true);
	}

	private void updateCalendarLabels(MarsTime marsClock) {
		monthLabel.setText(MONTH_PREFIX + marsClock.getMonthName());
		weeksolLabel.setText(WEEKSOL_PREFIX + MarsTimeFormat.getSolOfWeekName(marsClock));
	}
}
