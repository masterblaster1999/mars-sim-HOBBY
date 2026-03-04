/*
 * Mars Simulation Project
 * MainWindow.java
 * @date 2025-10-18
 * @author Scott Davis
 */
package com.mars_sim.ui.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.AWTEvent;
import java.awt.Frame;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ItemEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.AbstractButton;
import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import javax.swing.text.JTextComponent;

import com.formdev.flatlaf.util.SystemInfo;
import com.mars_sim.core.Entity;
import com.mars_sim.core.GameManager;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.core.time.ClockListener;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.CompressedClockListener;
import com.mars_sim.core.time.MasterClock;
import com.mars_sim.ui.swing.components.JMemoryMeter;
import com.mars_sim.ui.swing.entitywindow.EntityToolBar;
import com.mars_sim.ui.swing.sound.AudioPlayer;
import com.mars_sim.ui.swing.terminal.MarsTerminal;
import com.mars_sim.ui.swing.tool.JStatusBar;
import com.mars_sim.ui.swing.tool.guide.GuideWindow;
import com.mars_sim.ui.swing.utils.SwingHelper;

/**
 * The MainWindow class is the primary UI frame for the project. It contains the
 * main desktop pane window are, status bar and tool bars.
 */
public class MainWindow
		extends JComponent implements ClockListener {

	private static final long serialVersionUID = 1L;

	private static final Logger logger = Logger.getLogger(MainWindow.class.getName());

	public static final int HEIGHT_STATUS_BAR = 25;
	
	/** Icon image filename for frame */
    private static final String ICON_DIR = "/icons/";
	public static final String LANDER_91_PNG = "lander_hab91.png";
	public static final String LANDER_64_PNG = "lander_hab64.png";
	public static final String LANDER_16 = "lander16";
	
	public static final String LANDER_91_PATH = ICON_DIR + LANDER_91_PNG;
	
	private static final String SHOW_UNIT_BAR = "show-unit-bar";
	private static final String SHOW_TOOL_BAR = "show-tool-bar";
	private static final String MAIN_PROPS = "main-window";
	private static final String EXTERNAL_BROWSER = "use-external";
	private static final String ACTION_TOGGLE_PAUSE = "main.togglePause";
	private static final String ACTION_INCREASE_SPEED = "main.increaseSpeed";
	private static final String ACTION_DECREASE_SPEED = "main.decreaseSpeed";

	private static final String SOUND = "sound";
	private static final String MUSIC = "music";
	private static final String MUTE = "_mute";
	
	/** The main window frame. */
	private static JFrame frame;

	private transient UIConfig uiconfigs;

	private MarsTerminal terminal;

	// Data members
	private boolean isIconified = false;
    
	private int millisolIntCache;
	
	private List<Integer> volCache = new ArrayList<>();
	
	private static final int PANEL_WIDTH = 40;
    private static final int BAR_LENGTH = 200;
    private static final Dimension SPEED_CONTROL_SIZE = new Dimension(28, 26);
    
	/** The unit tool bar. */
	private EntityToolBar unitToolbar;
	/** The tool bar. */
	private ToolToolBar toolToolbar;
	/** The main desktop. */
	private MainDesktopPane desktop;

	private Dimension selectedSize;
	
	private Simulation sim;
	
	private MasterClock masterClock;

	private JMemoryMeter memoryBar;
	private JLabel autosaveStatusLabel;
	
	/** The control of play or pause the simulation. */
	private JToggleButton playPauseSwitch;
	private JButton decreaseSpeedButton;
	private JButton increaseSpeedButton;

	private boolean useExternalBrowser;

	private ClockListener clockHandler;

	// Coalesce pulse updates so Swing work only runs on EDT and never floods while windows open.
	private final AtomicReference<ClockPulse> pendingUiPulse = new AtomicReference<>();
	private final AtomicBoolean uiPulseScheduled = new AtomicBoolean(false);

	/**
	 * Constructor 1.
	 *
	 * @param cleanUI true if window should display a clean UI.
	 */
	public MainWindow(boolean cleanUI, Simulation sim) {
		this.sim = sim;

		logger.config("Starting as " + GameManager.getGameMode());

		// Set Apache Batik library system property so that it doesn't output:
		// "Graphics2D from BufferedImage lacks BUFFERED_IMAGE hint" in system err.
		System.setProperty("org.apache.batik.warn_destination", "false");

		// Load a UI Config instance according to the user's choice
		boolean loadConfig = true;
		if (cleanUI) {
			loadConfig = askScreenConfig();
		}
		uiconfigs = new UIConfig();
		if (loadConfig) {
			uiconfigs.parseFile();
		}

		// Set up the look and feel library to be used
		StyleManager.setStyles(uiconfigs.getPropSets());

		GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
		GraphicsDevice[] gd = ge.getScreenDevices();
		GraphicsDevice graphicsDevice = null;

		if (gd.length == 1) {
			logger.log(Level.CONFIG, "Detecting only one screen.");
			logger.config("1 screen detected.");
		} else if (gd.length == 0) {
			throw new IllegalStateException("No Screens Found.");
			// NOTE: what about the future server version of mars-sim in which no screen is
			// needed.
		} else {
			logger.config(gd.length + " screens detected.");
		}

		graphicsDevice = gd[0];
		logger.config("Use the first screen.");
		
		int screenWidth = graphicsDevice.getDisplayMode().getWidth();
		int screenHeight = graphicsDevice.getDisplayMode().getHeight();

		// Set up the frame
		frame = new JFrame();
		frame.setResizable(true);
		frame.setMinimumSize(new Dimension(640, 640));

		// Setup before loading defaults
		terminal = new MarsTerminal(sim);

		// Set the UI configuration
		boolean useDefault = uiconfigs.useUIDefault();

		if (useDefault) {
			logger.config("Will calculate screen size for default display instead.");
			setUpDefaultScreen(graphicsDevice, screenWidth, screenHeight, useDefault);
		} else {
			setUpSavedScreen();
		}

		// Set up MainDesktopPane
		desktop = new MainDesktopPane(this, sim);

		// Set up other elements
		masterClock = sim.getMasterClock();
		
		init();

		// Show frame
		frame.setVisible(true);
		UXDiagnostics.mark("ui.main.frame.visible");
		installFirstInteractionProbe();

		// Open all initial windows.
		long openInitialWindowsTimer = UXDiagnostics.startTimer();
		desktop.openInitialWindows();
		UXDiagnostics.markDuration("ui.startup.initial_windows.opened", openInitialWindowsTimer, null);
		
		if (desktop.getSoundPlayer() == null)
			return;
		
		// Starts a background sound track.
		desktop.playBackgroundMusic();
	}

	/**
	 * Asks if the player wants to use last saved screen configuration.
	 */
	private boolean askScreenConfig() {

		logger.config("Do you want to use the last saved screen configuration ?");
		logger.config("To proceed, please choose 'Yes' or 'No' button in the dialog box.");

		int reply = JOptionPane.showConfirmDialog(frame,
				"Do you want to use the last saved screen configuration",
				"Screen Configuration",
				JOptionPane.YES_NO_OPTION);
		return (reply == JOptionPane.YES_OPTION);
	}

	/**
	 * Sets up the screen config used from last saved session.
	 */
	private void setUpSavedScreen() {
		// For the Main Window	
		selectedSize = uiconfigs.getMainWindowDimension();

		// Set frame size
		frame.setSize(selectedSize);
		logger.config("Last saved window dimension: "
				+ selectedSize.width
				+ " x "
				+ selectedSize.height
				+ ".");

		// Display screen at a certain location
		frame.setLocation(uiconfigs.getMainWindowLocation());
		logger.config("Last saved main window's frame starts at ("
				+ uiconfigs.getMainWindowLocation().x
				+ ", "
				+ uiconfigs.getMainWindowLocation().y
				+ ").");
		
		
		// For Mars Terminal
		// Set frame size
		terminal.positionTerminal(uiconfigs.getMarsTerminalLocation(), uiconfigs.getMarsTerminalDimension());
	}

	/**
	 * Sets up the default screen config.
	 * 
	 * @param gd
	 * @param screenWidth
	 * @param screenHeight
	 * @param useDefaults
	 */
	private void setUpDefaultScreen(GraphicsDevice gd, int screenWidth, int screenHeight, boolean useDefaults) {
  int initY;
  int initX;
		
		// Set main window frame size
		selectedSize = calculatedScreenSize(gd, screenWidth, screenHeight, useDefaults, uiconfigs.getMainWindowDimension());

		frame.setSize(selectedSize);

		logger.config("Default main window dimension: "
				+ selectedSize.width
				+ " x "
				+ selectedSize.height
				+ ".");

		initX = (int)(screenWidth - selectedSize.width) / 2;
		initY = (int)(screenHeight - selectedSize.height) / 2;
		frame.setLocation(initX, initY);

		logger.config("Use default configuration to set main window's frame to the center of the screen.");
		logger.config("The main window frame is centered and starts at ("
				+ (screenWidth - selectedSize.width) / 2
				+ ", "
				+ (screenHeight - selectedSize.height) / 2
				+ ").");
		
		
		// Set Mars Terminal frame size
		var terminalSize = calculatedScreenSize(gd, screenWidth, screenHeight, useDefaults, uiconfigs.getMarsTerminalDimension());

		terminal.positionTerminal(new Point(((screenWidth - terminalSize.width) / 2),
										((screenHeight - terminalSize.height) / 2)),
				terminalSize);
	}


	/**
	 * Calculates the screen size.
	 * 
	 * @param screenWidth
	 * @param screenHeight
	 * @param useDefault
	 * @return
	 */
	private Dimension calculatedScreenSize(GraphicsDevice gd, int screenWidth, int screenHeight, boolean useDefault,
			Dimension dimension) {
		logger.config("Current screen size is " + screenWidth + " x " + screenHeight);

		Dimension frameSize = null;
		if (useDefault) {
			var mode = gd.getDisplayMode();
			frameSize = new Dimension(mode.getWidth(), mode.getHeight());
			logger.config("Use default screen configuration.");
			logger.config("Selected screen size is " + frameSize.width + " x " + frameSize.height);
		} else {
			// Use any stored size
			frameSize = dimension;
			logger.config("Use last saved window size " + frameSize.width + " x " + frameSize.height);
		}

		Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
		if (screenSize != null) {
			logger.config("Current toolkit screen size is " + screenSize.width + " x " + screenSize.height);

			if (frameSize != null) {
				// Check selected is not bigger than the screen
				if (frameSize.width > screenSize.width
						|| frameSize.height > screenSize.height) {
					logger.warning("Selected screen size cannot be larger than physical screen size.");
					frameSize = null;
				}
			}

			if (frameSize == null) {
				// Make frame size 80% of screen size.
				if (screenSize.width > 800) {
					frameSize = new Dimension(
							(int) Math.round(screenSize.getWidth() * .8),
							(int) Math.round(screenSize.getHeight() * .8));
					logger.config("New window size is " + frameSize.width + " x " + frameSize.height);
				} else {
					frameSize = new Dimension(screenSize);
					logger.config("New window size is " + frameSize.width + " x " + frameSize.height);
				}
			}
		}

		return frameSize;
	}

	/**
	 * Get the selected screen size for the main window.
	 * 
	 * @return
	 */
	Dimension getSelectedSize() {
		return selectedSize;
	}
	
	/**
	 * Initializes UI elements for the frame
	 */
	private void init() {
	
		frame.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent event) {
				// Save simulation and UI configuration when window is closed.
				exitSimulation();
			}
		});

		frame.addWindowStateListener(e -> {
			int state = e.getNewState();
			isIconified = (state == Frame.ICONIFIED);
			if (state == Frame.MAXIMIZED_HORIZ
					|| state == Frame.MAXIMIZED_VERT)
				logger.log(Level.CONFIG, "MainWindow set to maximum.");
			repaint();
		});
	
		frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

		changeTitle(false);

		if (SystemInfo.isMacOS) {
			final Toolkit defaultToolkit = Toolkit.getDefaultToolkit();
			Image image = defaultToolkit.getImage(getClass().getResource(LANDER_91_PATH));
			final Taskbar taskbar = Taskbar.getTaskbar();
			taskbar.setIconImage(image);
			
			// Move the menu bar out of the main window to the top of the screen
			System.setProperty( "apple.laf.useScreenMenuBar", "true" );
		}
		else {
			frame.setIconImage(getIconImage());
		}
		

		// Set up the main pane
		JPanel mainPane = new JPanel(new BorderLayout());
		frame.add(mainPane);

		// Set up the overlay pane
		JPanel contentPane = new JPanel(new BorderLayout());

		// Add desktop to the content pane
		// context pane should be blocked when paused
		contentPane.add(desktop, BorderLayout.CENTER);
		mainPane.add(contentPane, BorderLayout.CENTER);

		// Add a sliding left panel menu
		if (desktop.getSoundPlayer() != null) {
			createSlidingLeftPanel(contentPane);
		}	
    	
     	// Add toolbar pane
		JPanel toolbarPane = new JPanel(new BorderLayout()); 
		// Note: use BorderLayout for now since it has the advantage of 
		// centering the earth/Mars date stamp on the screen
		// while FlowLayout(FlowLayout.CENTER)) will result in icons clump together
		// Cannot use toolbarPane.setLayout(new BoxLayout(toolbarPane, BoxLayout.X_AXIS)) since 
		// it makes icons not stretching out enough
		toolbarPane.setAlignmentX(Component.LEFT_ALIGNMENT);
		contentPane.add(toolbarPane, BorderLayout.NORTH);
		
		 // Add a floating speed bar
     	JToolBar floatingSpeedBar = new JToolBar(SwingConstants.HORIZONTAL);
     	floatingSpeedBar.setAlignmentX(Component.LEFT_ALIGNMENT);
     	// Note: do NOT use floatingSpeedBar.setFloatable(true).
     	// If user clicks close while it's floating, it does not re-positioning itself
     	// back to top left corner. Rather it creates the unintended consequence 
     	// of having two rows of tool bar
     	floatingSpeedBar.add(createSpeedBar());	
	
    	// Add floatingSpeedBar to toolbarPane
		toolbarPane.add(floatingSpeedBar, BorderLayout.WEST);
	
     	// Prepare tool toolbar
     	toolToolbar = new ToolToolBar(desktop);
     	toolToolbar.requestFocusInWindow();
     	// Add toolToolbar to toolbarPane
     	toolbarPane.add(toolToolbar, BorderLayout.CENTER);
    
		// Add bottomPane for holding unitToolbar and statusBar
		JPanel bottomPane = new JPanel(new BorderLayout());

		// Prepare unit toolbar
		unitToolbar = new EntityToolBar(desktop);

		unitToolbar.setBorder(new MarsPanelBorder());
		// Remove the toolbar border, to blend into figure contents
		unitToolbar.setBorderPainted(true);

		mainPane.add(bottomPane, BorderLayout.SOUTH);
		bottomPane.add(unitToolbar, BorderLayout.CENTER);

		// set the visibility of tool and unit bars from preferences
		Properties props = uiconfigs.getPropSet(MAIN_PROPS);
		unitToolbar.setVisible(UIConfig.extractBoolean(props, SHOW_UNIT_BAR, false));
		toolToolbar.setVisible(UIConfig.extractBoolean(props, SHOW_TOOL_BAR, true));
		useExternalBrowser = UIConfig.extractBoolean(props, EXTERNAL_BROWSER, false);

		// Prepare menu
		MainWindowMenu mainWindowMenu = new MainWindowMenu(desktop);
		frame.setJMenuBar(mainWindowMenu);
		
		// Close the unit bar when starting up
		unitToolbar.setVisible(false);

		// Create the status bar
		JStatusBar statusBar = new JStatusBar(1, 1, HEIGHT_STATUS_BAR);
		bottomPane.add(statusBar, BorderLayout.SOUTH);

		// Create memory bar
		autosaveStatusLabel = new JLabel("Auto: pending");
		autosaveStatusLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
		autosaveStatusLabel.setBorder(BorderFactory.createEmptyBorder(1, 0, 0, 6));
		autosaveStatusLabel.setPreferredSize(new Dimension(280, 22));
		statusBar.addRightComponent(autosaveStatusLabel, false);

		// Create memory bar
		memoryBar = new JMemoryMeter();
		memoryBar.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		memoryBar.setBorder(BorderFactory.createEmptyBorder(1, 0, 0, 5));
		memoryBar.setPreferredSize(new Dimension(235, 22));
		statusBar.addRightComponent(memoryBar, false);

		// Add this class to the master clock's listener but compress the pulses
		// to no more than one per second
		clockHandler = new CompressedClockListener(this, 1000L);
		masterClock.addClockListener(clockHandler);

		// Keep core simulation controls available from keyboard in all windows.
		installGlobalSimulationShortcuts();
	}
	  
	public JPanel createSlidingLeftPanel(JPanel contentPane) {
        JPanel leftSlidingPanel;
	
        // Create left sliding panel
        leftSlidingPanel = new JPanel();
        setUpSize(PANEL_WIDTH, BAR_LENGTH * 2, leftSlidingPanel);
        leftSlidingPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

	 	volCache.add((int)(getAudioPlayer().getMusicVolume() * 100));
	 	volCache.add((int)(getAudioPlayer().getSoundEffectVolume() * 100));
 	
     	// Add a floating volume bar
     	JToolBar musicBar = createSoundMusicSlider(0, volCache);
     	leftSlidingPanel.add(musicBar);

     	// Add a floating volume bar
     	JToolBar soundBar = createSoundMusicSlider(1, volCache);
     	leftSlidingPanel.add(soundBar);
     	
        // Add components
        contentPane.add(leftSlidingPanel, BorderLayout.WEST);

        return contentPane;
    }
	
	/**
	 * Creates the speed bar and buttons.
	 * 
	 * @return
	 */
	private JPanel createSpeedBar() {
		
		JPanel speedPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 2));
		speedPanel.setToolTipText("Speed Control (Space pause/resume, Ctrl+= faster, Ctrl+- slower)");
		speedPanel.setOpaque(false);
		speedPanel.setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
		
		// Add the decrease speed button
		decreaseSpeedButton = new JButton("\u2212");
		styleSimulationControlButton(decreaseSpeedButton, SPEED_CONTROL_SIZE,
				"Decrease the simulation speed (Ctrl+-, disabled while paused)");
		
		decreaseSpeedButton.addActionListener(e -> decreaseSimulationSpeed());
		
		// Create pause switch
		createPauseSwitch(SPEED_CONTROL_SIZE);

		increaseSpeedButton = new JButton("+");
		styleSimulationControlButton(increaseSpeedButton, SPEED_CONTROL_SIZE,
				"Increase the simulation speed (Ctrl+=, disabled while paused)");

		increaseSpeedButton.addActionListener(e -> increaseSimulationSpeed());
		
		// Add the increase speed button
		speedPanel.add(decreaseSpeedButton);
		speedPanel.add(playPauseSwitch);
		speedPanel.add(increaseSpeedButton);
		updateSimulationControls(masterClock.isPaused());
		
		return speedPanel;
	}
	
	/**
	 * Creates the pause button.
	 * 
	 * @param d1
	 */
	private JToggleButton createPauseSwitch(Dimension d1) {
		playPauseSwitch = new JToggleButton("\u23E8");
		styleSimulationControlButton(playPauseSwitch, d1, "Pause or Resume the Simulation (Space)");
		playPauseSwitch.addActionListener(e -> {
				setSimulationPaused(playPauseSwitch.isSelected());	
			});
		updateSimulationControls(masterClock.isPaused());
		
		return playPauseSwitch;
	}

	private void styleSimulationControlButton(AbstractButton button, Dimension size, String tooltip) {
		button.setAlignmentX(SwingConstants.CENTER);
		button.setFont(new Font(Font.DIALOG, Font.BOLD, 12));
		button.setPreferredSize(size);
		button.setMinimumSize(size);
		button.setMaximumSize(size);
		button.setFocusable(false);
		button.setMargin(new Insets(0, 0, 0, 0));
		button.putClientProperty("JButton.buttonType", "roundRect");
		button.putClientProperty("JButton.squareSize", true);
		button.setToolTipText(tooltip);
	}

	private void installGlobalSimulationShortcuts() {
		var rootPane = frame.getRootPane();
		if (rootPane == null) {
			return;
		}

		var inputMap = rootPane.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		var actionMap = rootPane.getActionMap();

		inputMap.put(KeyStroke.getKeyStroke("SPACE"), ACTION_TOGGLE_PAUSE);
		inputMap.put(KeyStroke.getKeyStroke("ctrl EQUALS"), ACTION_INCREASE_SPEED);
		inputMap.put(KeyStroke.getKeyStroke("ctrl PLUS"), ACTION_INCREASE_SPEED);
		inputMap.put(KeyStroke.getKeyStroke("ctrl ADD"), ACTION_INCREASE_SPEED);
		inputMap.put(KeyStroke.getKeyStroke("ctrl MINUS"), ACTION_DECREASE_SPEED);
		inputMap.put(KeyStroke.getKeyStroke("ctrl SUBTRACT"), ACTION_DECREASE_SPEED);

		actionMap.put(ACTION_TOGGLE_PAUSE, new AbstractAction() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				if (shouldIgnoreSimulationShortcutFocus()) {
					return;
				}
				toggleSimulationPaused();
			}
		});
		actionMap.put(ACTION_INCREASE_SPEED, new AbstractAction() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				if (shouldIgnoreSimulationShortcutFocus()) {
					return;
				}
				increaseSimulationSpeed();
			}
		});
		actionMap.put(ACTION_DECREASE_SPEED, new AbstractAction() {
			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				if (shouldIgnoreSimulationShortcutFocus()) {
					return;
				}
				decreaseSimulationSpeed();
			}
		});
	}

	private static boolean shouldIgnoreSimulationShortcutFocus() {
		Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		if (focusOwner == null) {
			return false;
		}
		if (focusOwner instanceof JTextComponent) {
			return true;
		}
		if (focusOwner instanceof JComboBox<?> combo && combo.isEditable()) {
			return true;
		}
		return false;
	}

	private void toggleSimulationPaused() {
		setSimulationPaused(!masterClock.isPaused());
	}

	private void setSimulationPaused(boolean isPaused) {
		updateSimulationControls(isPaused);
		masterClock.setPaused(isPaused, false);
	}

	private void decreaseSimulationSpeed() {
		if (!masterClock.isPaused()) {
			masterClock.decreaseSpeed();
		}
	}

	private void increaseSimulationSpeed() {
		if (!masterClock.isPaused()) {
			masterClock.increaseSpeed();
		}
	}

	/**
	 * Updates the pause indicator and speed controls from the clock state.
	 *
	 * @param isPaused true if the simulation is paused
	 */
	private void updateSimulationControls(boolean isPaused) {
		if (playPauseSwitch != null) {
			playPauseSwitch.setSelected(isPaused);
			// Show play icon while paused so players can resume quickly.
			playPauseSwitch.setText(isPaused ? "\u23F5" : "\u23F8");
		}

		if (decreaseSpeedButton != null) {
			decreaseSpeedButton.setEnabled(!isPaused);
		}
		if (increaseSpeedButton != null) {
			increaseSpeedButton.setEnabled(!isPaused);
		}
	}
	
	public JToggleButton getPlayPauseSwitch() {
		return playPauseSwitch;
	}
	
	/**
	 * Creates the sound and music volume slider.
	 * 
	 * @param d1
	 * @return 
	 */
	private JToolBar createSoundMusicSlider(int index, List<Integer> volCache) {
		JToolBar bar = new JToolBar(SwingConstants.VERTICAL);
		setUpSize(PANEL_WIDTH, BAR_LENGTH, bar);
     	bar.setAlignmentX(Component.CENTER_ALIGNMENT);
     	bar.setFloatable(true);
     	
     	JLabel emptyLabel = new JLabel("  ");
     	setUpSize(10, 10, emptyLabel);
     	bar.add(emptyLabel);
     	
     	String type = null;
     	int volSlider = 0;
     	if (index == 0) {
     		type = MUSIC;
     		volSlider = (int)(getAudioPlayer().getMusicVolume() * 100);
     	}
     	else {
     		type = SOUND;
     		volSlider = (int)(getAudioPlayer().getSoundEffectVolume() * 100);
     	}
		
		Icon icon = ImageLoader.getIconByName(type);
		Icon musicMuteIcon = ImageLoader.getIconByName(type + MUTE);
		JToggleButton toggleButton = new JToggleButton(icon);
		setUpSize(PANEL_WIDTH - 5, PANEL_WIDTH - 5, toggleButton);
		toggleButton.setAlignmentX(SwingConstants.CENTER);
		toggleButton.setToolTipText("Toggle on and off " + type + " volume");
		toggleButton.setSelected(true);
		toggleButton.setSelectedIcon(icon);
		toggleButton.setIcon(musicMuteIcon);
		bar.add(toggleButton);
		
        JSlider slider = new JSlider(SwingConstants.VERTICAL);
        bar.add(slider);
        
        toggleButton.addItemListener(e -> {
        	final int i = index;

		    if (e.getStateChange() == ItemEvent.SELECTED) {	
		    	if (volCache.get(i) == 0)
		    		slider.setValue(25);
		    	else
		    		slider.setValue(volCache.get(i));
		    } 
		    else if (e.getStateChange() == ItemEvent.DESELECTED) {
		    	volCache.set(i, slider.getValue());
			    slider.setValue(0);
		    }
		});
		
        slider.setMajorTickSpacing(50);
        slider.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 8));
        slider.setPaintLabels(true);
        slider.setToolTipText(type + " volume slider");
        setUpSize(PANEL_WIDTH, BAR_LENGTH - PANEL_WIDTH - 10, slider);
        slider.setAlignmentX(SwingConstants.CENTER);

        //this is for setting the value
        slider.addChangeListener(e -> {
            int value = ((JSlider)e.getSource()).getValue();         
            if (icon != null) {
                if (value == 0) {
                	toggleButton.setSelected(false);
                }
                else if (!toggleButton.isSelected()) {
                	toggleButton.setSelected(true);
                }   
            }
            
            try {
            	if (index == 0)
            		getAudioPlayer().setMusicVolume(value / 100.0);
            	else
            		getAudioPlayer().setSoundVolume(value / 100.0);
            	
            } catch (Exception ex) {
            	logger.severe("Unable to set new music volume: " + ex);
            }
        });
        

        try {
            slider.setValue(volSlider);
        } catch (Exception e) {
        	logger.severe("Unable to set new " + type + " volume: " + e);
        }
        
        
        return bar;
    }
	
	/**
	 * Sets up the size of a component.
	 * 
	 * @param x
	 * @param y
	 * @param comp
	 */
	private void setUpSize(int x, int y, Component comp) {
		Dimension d1 = new Dimension(x, y);
		comp.setSize(d1);
		comp.setMinimumSize(d1);
		comp.setPreferredSize(d1);
		comp.setMaximumSize(d1);
	}
	
	/**
	 * Get the window's frame.
	 *
	 * @return the frame.
	 */
	public JFrame getFrame() {
		return frame;
	}

	/**
	 * Gets the main desktop panel.
	 *
	 * @return desktop
	 */
	public MainDesktopPane getDesktop() {
		return desktop;
	}

	/**
	 * Gets the audio player.
	 * 
	 * @return
	 */
	public AudioPlayer getAudioPlayer() {
		return desktop.getSoundPlayer();
	}

	/**
	 * Create a new unit button in toolbar.
	 *
	 * @param unit the unit the button is for.
	 */
	public void createUnitButton(Entity unit) {
		unitToolbar.createButton(unit);
	}

	/**
	 * Disposes a unit button in toolbar.
	 *
	 * @param unit the unit to dispose.
	 */
	public void disposeUnitButton(Entity unit) {
		unitToolbar.disposeButton(unit);
	}

	/**
	 * Exits the running simulation.
	 */
	public void exitSimulation() {
		// Save the UI configuration.
		sim.endSimulation();
		uiconfigs.saveFile(this);
		masterClock.exitProgram();
		frame.dispose();
		destroy();
		System.exit(0);
	}

	/**
	 * Gets the unit toolbar.
	 *
	 * @return unit toolbar.
	 */
	public EntityToolBar getUnitToolBar() {
		return unitToolbar;
	}

	/**
	 * Gets the tool toolbar.
	 *
	 * @return tool toolbar.
	 */
	public ToolToolBar getToolToolBar() {
		return toolToolbar;
	}

	/**
	 * Gets the lander hab icon instance.
	 *
	 * @return
	 */
	public static Icon getLanderIcon() {
		return ImageLoader.getIconByName(LANDER_16);
	}

	/**
	 * Gets the lander hab image icon instance.
	 *
	 * @return
	 */
	public static Image getIconImage() {
		return ImageLoader.getImage(LANDER_91_PNG);
	}

	/**
	 * Changes the title.
	 * 
	 * @param isPaused
	 */
	private void changeTitle(boolean isPaused) {
		String suffix = switch (GameManager.getGameMode()) {
			case COMMAND -> "Command Mode";
			case SANDBOX -> "Sandbox Mode";
			case SPONSOR -> "Sponsor Mode";
			case SOCIETY ->  "Society Mode";	
		};
		frame.setTitle(SimulationRuntime.SHORT_TITLE + "  -  " + suffix + (isPaused ? "  -  [ P A U S E ]" : ""));
	}

	/**
	 * Is it iconified ?
	 * 
	 * @return
	 */
	public boolean isIconified() {
		return isIconified;
	}

	/**
	 * Gets the UIConfig for this UI.
	 */
	public UIConfig getConfig() {
		return uiconfigs;
	}

	/**
	 * Gets the UI properties of the application.
	 */
	public Map<String, Properties> getUIProps() {
		Map<String, Properties> result = new HashMap<>();

		// Add the Style manager details
		result.putAll(StyleManager.getStyles());

		// Add any Desktop properties
		result.putAll(desktop.getUIProps());

		// Local details
		Properties desktopProps = new Properties();
		desktopProps.setProperty(SHOW_TOOL_BAR, Boolean.toString(toolToolbar.isVisible()));
		desktopProps.setProperty(SHOW_UNIT_BAR, Boolean.toString(unitToolbar.isVisible()));
		desktopProps.setProperty(EXTERNAL_BROWSER, Boolean.toString(useExternalBrowser));

		result.put(MAIN_PROPS, desktopProps);
		return result;
	}

	@Override
	public void clockPulse(ClockPulse pulse) {
		pendingUiPulse.set(pulse);
		schedulePulseDispatch();
	}

	private void schedulePulseDispatch() {
		if (uiPulseScheduled.compareAndSet(false, true)) {
			SwingUtilities.invokeLater(this::applyPendingPulseOnEDT);
		}
	}

	private void applyPendingPulseOnEDT() {
		try {
			ClockPulse pulse = pendingUiPulse.getAndSet(null);
			if (pulse == null || pulse.getElapsed() <= 0 || isIconified) {
				return;
			}
			UXDiagnostics.markOnce("ui.main.first_pulse", "ui.main.first_pulse",
					"elapsed_millisols=" + pulse.getElapsed());

			// Increments the Earth and Mars clock labels.
			toolToolbar.incrementClocks(pulse.getMasterClock());

			memoryBar.refresh();
			updateAutosaveStatusIndicator();

			// Cascade the pulse
			desktop.clockPulse(pulse);

			if (desktop.getSoundPlayer() == null) {
				return;
			}

			int now = pulse.getMarsTime().getMillisolInt();
			if (now != millisolIntCache && now != 1000 && now % 15 == 2) {
				desktop.getSoundPlayer().loopThruBackgroundMusic();
				millisolIntCache = now;
			}
		}
		finally {
			uiPulseScheduled.set(false);
			if (pendingUiPulse.get() != null) {
				schedulePulseDispatch();
			}
		}
	}

	private void updateAutosaveStatusIndicator() {
		if (autosaveStatusLabel == null) {
			return;
		}

		boolean savePending = sim.isSavePending();
		boolean autosaveQueued = sim.isAutoSaveQueued();
		Date lastAuto = sim.getLastAutoSaveTimeStamp();
		Date lastAutoFailure = sim.getLastAutoSaveFailureTimeStamp();

		String label;
		if (savePending) {
			label = "Auto: save pending";
		}
		else if (autosaveQueued) {
			label = "Auto: queued";
		}
		else if ((lastAutoFailure != null) && ((lastAuto == null) || lastAutoFailure.after(lastAuto))) {
			label = "Auto: failed " + formatElapsed(lastAutoFailure) + " ago";
		}
		else if (lastAuto != null) {
			label = "Auto: " + formatElapsed(lastAuto) + " ago";
		}
		else {
			label = "Auto: not yet";
		}
		autosaveStatusLabel.setText(label);

		String failureReason = sim.getLastAutoSaveFailureReason();
		autosaveStatusLabel.setToolTipText("Last save: " + formatDate(sim.getLastSaveTimeStamp())
				+ " | Last autosave: " + formatDate(lastAuto)
				+ (failureReason == null || failureReason.isBlank() ? ""
						: " | Last autosave failure: " + failureReason));
	}

	private static String formatElapsed(Date value) {
		if (value == null) {
			return "n/a";
		}

		long elapsedMs = Math.max(0L, System.currentTimeMillis() - value.getTime());
		long seconds = elapsedMs / 1000L;
		if (seconds < 60L) {
			return seconds + "s";
		}
		long minutes = seconds / 60L;
		if (minutes < 60L) {
			return minutes + "m";
		}
		long hours = minutes / 60L;
		if (hours < 24L) {
			return hours + "h";
		}
		long days = hours / 24L;
		return days + "d";
	}

	private static String formatDate(Date value) {
		if (value == null) {
			return "not available";
		}
		return java.text.DateFormat.getDateTimeInstance().format(value);
	}

	private void installFirstInteractionProbe() {
		if (!UXDiagnostics.isEnabled()) {
			return;
		}

		final long probeStart = UXDiagnostics.startTimer();
		final AWTEventListener listener = new AWTEventListener() {
			@Override
			public void eventDispatched(AWTEvent event) {
				if (!(event.getSource() instanceof Component source) || (frame == null)) {
					return;
				}
				if ((source != frame) && !SwingUtilities.isDescendingFrom(source, frame)) {
					return;
				}

				boolean interaction = ((event instanceof MouseEvent mouse)
						&& (mouse.getID() == MouseEvent.MOUSE_PRESSED))
						|| ((event instanceof KeyEvent key)
								&& (key.getID() == KeyEvent.KEY_PRESSED));
				if (!interaction) {
					return;
				}

				String detail = "event_id=" + event.getID() + ", source=" + source.getClass().getSimpleName();
				UXDiagnostics.markDuration("ui.first_interaction", probeStart, detail);
				Toolkit.getDefaultToolkit().removeAWTEventListener(this);
			}
		};

		Toolkit.getDefaultToolkit().addAWTEventListener(listener,
				AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
	}

	/**
	 * Changes the pause status.
	 *
	 * @param isPaused true if set to pause
	 * @param showPane true if the pane will show up
	 */
	@Override
	public void pauseChange(boolean isPaused, boolean showPane) {
		SwingUtilities.invokeLater(() -> {
			changeTitle(isPaused);
			updateSimulationControls(isPaused);
		});
		
		if (desktop.getSoundPlayer() == null)
			return;
		
		if (isPaused) {
			desktop.getSoundPlayer().muteMusic();
		}
		else {
			desktop.getSoundPlayer().unmuteMusic();
		}
	}

	/**
	 * Returns the reference of the Mars Terminal.
	 * 
	 * @return
	 */
	public MarsTerminal getMarsTerminal() {
		return terminal;
	}
	
	/**
	 * Uses the external browser for help.
	 * 
	 * @param selected
	 */
	public void setExternalBrowser(boolean selected) {
		useExternalBrowser = selected;
	}

	/**
	 * Is the external browser being used ?
	 * 
	 * @return
	 */
	public boolean useExternalBrowser() {
		return useExternalBrowser;
	}

	/**
	 * Displays a help page.
	 * 
	 * @param helpPage
	 */
	public void showHelp(String helpPage) {
		var library = GuideWindow.getHelp(sim.getConfig());

		var  helpURI = library.getPage(helpPage);	
		if (useExternalBrowser) {
			SwingHelper.openBrowser(helpURI);
		}
		else {
			var contentWindow = desktop.openToolWindow(GuideWindow.NAME);
			GuideWindow ourGuide = (GuideWindow) contentWindow;
			ourGuide.displayURI(helpURI);
		}
    }

	/**
	 * Prepares the panel for deletion.
	 */
	public void destroy() {
		
		masterClock.removeClockListener(clockHandler);

		desktop.destroy();
	}
}
