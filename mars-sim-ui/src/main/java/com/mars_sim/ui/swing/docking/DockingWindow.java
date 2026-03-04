/*
 * Mars Simulation Project
 * DockingWindow.java
 * @date 2025-12-30
 * @author Barry Evans
 */
package com.mars_sim.ui.swing.docking;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

import com.mars_sim.core.Entity;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.time.ClockListener;
import com.mars_sim.core.time.ClockPulse;
import com.mars_sim.core.time.CompressedClockListener;
import com.mars_sim.ui.swing.ContentPanel;
import com.mars_sim.ui.swing.ContentPanel.Placement;
import com.mars_sim.ui.swing.MainMenuBar;
import com.mars_sim.ui.swing.StyleManager;
import com.mars_sim.ui.swing.TemporalComponent;
import com.mars_sim.ui.swing.ToolToolBar;
import com.mars_sim.ui.swing.UIContext;
import com.mars_sim.ui.swing.UXDiagnostics;
import com.mars_sim.ui.swing.entitywindow.EntityContentFactory;
import com.mars_sim.ui.swing.entitywindow.EntityContentPanel;
import com.mars_sim.ui.swing.tool.ToolRegistry;
import com.mars_sim.ui.swing.tool.entitybrowser.EntityBrowser;
import com.mars_sim.ui.swing.tool.monitor.MonitorWindow;
import com.mars_sim.ui.swing.utils.AttributePanel;
import com.mars_sim.ui.swing.utils.KeyboardNavigationUtil;

import io.github.andrewauclair.moderndocking.Dockable;
import io.github.andrewauclair.moderndocking.DockableStyle;
import io.github.andrewauclair.moderndocking.DockingRegion;
import io.github.andrewauclair.moderndocking.app.Docking;
import io.github.andrewauclair.moderndocking.app.RootDockingPanel;
import io.github.andrewauclair.moderndocking.ext.ui.DockingUI;

/**
 * The main window for the Mars Simulation UI that uses a docking approach to the window layout.
 * It implements the UIContext interface to provide access to the simulation and other UI features.
 */
public class DockingWindow extends JFrame 
        implements ClockListener, UIContext{
    private static final long serialVersionUID = 1L;

    /**
     * A blank panel used as an anchor for docking regions.
     */
    private static class Anchor extends JPanel implements Dockable {
        private static final long serialVersionUID = 1L;

        public Anchor() {
            add(new JLabel());
        }

        @Override
        public String getPersistentID() {
            return "anchor";
        }

        @Override
        public String getTabText() {
            return "";
        }

        @Override
        public DockableStyle getStyle() {
            return DockableStyle.CENTER_ONLY;
        }
    }

    private Simulation sim;
    private Set<DockingAdapter> windows = new HashSet<>();
    private Map<Placement, Dockable> anchors = new EnumMap<>(Placement.class);
    private ToolToolBar toolToolBar;
    private JLabel loadingStatusLabel;
    private int loadingStatusDepth;
    private final AtomicReference<ClockPulse> pendingUiPulse = new AtomicReference<>();
    private final AtomicBoolean uiPulseScheduled = new AtomicBoolean(false);

    private DockingWindow(Simulation sim) {
        this.sim = sim;

        // Set up the look and feel library to be used
		StyleManager.setStyles(Collections.emptyMap());
        StyleManager.setTabPlacement(SwingConstants.TOP);

        // Enable dynamic layout for Docking windows as they are more flexible
        AttributePanel.setUseDynamicLayout(true);

        // Setup the JFrame
        setTitle("Mars Simulation");
        setSize(1200, 800);
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);

        // Initialize Docking. Force tabs for single Dockerables
        Docking.initialize(this);
        DockingUI.initialize();

        RootDockingPanel dockingPanel = new RootDockingPanel(this);

        setLayout(new BorderLayout());
        add(dockingPanel, BorderLayout.CENTER);
        toolToolBar = new ToolToolBar(this);
        add(toolToolBar, BorderLayout.NORTH);
        loadingStatusLabel = new JLabel(" ");
        loadingStatusLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 8, 2, 8));
        loadingStatusLabel.setVisible(false);
        add(loadingStatusLabel, BorderLayout.SOUTH);

        setJMenuBar(new MainMenuBar(this));

        // Add the blanks panels for docking anchors
        createBlank(Placement.CENTER);

        // Add this class to the master clock's listener but compress the pulses
		// to no more than one per second
		var clockHandler = new CompressedClockListener(this, 1000L);
        sim.getMasterClock().addClockListener(clockHandler);
        
        // Add default tools
        var emptyProps = new Properties();
        addContentPanel(new MonitorWindow(this, emptyProps));
        addContentPanel(new EntityBrowser(this));
    }

    /**
     * Add a content panel to the docking window. This will wrap the panel in a DockingAdapter
     * and dock it to the appropriate region based on its placement.
     * @param panel Content to add
     */
    private void addContentPanel(ContentPanel panel) {
        var w = new DockingAdapter(panel);

        // Check if there is a target for dockering already in the Placement
        var target = anchors.get(panel.getPlacement());
        if (target != null) {
            // Use it and place at the center relative to the target
            Docking.dock(w, target, DockingRegion.CENTER);
        }
        else {
            // Add direct to the window in the specified region
            var region = getRegion(panel.getPlacement());
            Docking.dock(w, this, region);
        }
        windows.add(w);

    }

    /**
     * Convert the Placement of a Content Panel to a DockingRegion.
     * @param placement
     * @return DockingRegion
     */
    private static DockingRegion getRegion(Placement placement) {
        return switch(placement) {
            case CENTER -> DockingRegion.CENTER;
            case RIGHT -> DockingRegion.EAST;
            case LEFT -> DockingRegion.WEST;
            case BOTTOM -> DockingRegion.SOUTH;
            case TOP -> DockingRegion.NORTH;
            default -> DockingRegion.CENTER;
        };
    }

    /**
     * Create a blank anchor panel for the given placement and register it with Docking.
     * @param placement
     */
    private void createBlank(Placement placement) {
        var anchor = new Anchor();
        Docking.registerDockingAnchor(anchor);
        Docking.dock(anchor, this, getRegion(placement));

        anchors.put(placement, anchor);
    }

    /**
     * Show the details for the given entity in a new content panel.
     * If the entity is already being shown, bring that panel to the front.
     * This uses the EntityContentFactory to create the appropriate panel for the entity type.
     * @param entity The entity to show details for.
     */
    @Override
    public void showDetails(Entity entity) {
        runOnEdtAndWait(() -> showDetailsOnEdt(entity));
    }

    private void showDetailsOnEdt(Entity entity) {
        // Is it already open?
		DockingAdapter existing = windows.stream()
						.filter(w -> w.getContent() instanceof EntityContentPanel<?> panel && panel.getEntity().equals(entity))
						.findFirst().orElse(null);
		if (existing != null) {
			Docking.bringToFront(existing);
			KeyboardNavigationUtil.requestInitialFocus(existing.getContent());
			return;
		}
				
		// Build a new window
        Properties props = new Properties();
		var panel = withBusyCursor(() -> EntityContentFactory.getEntityPanel(entity, this, props));
		if (panel != null) {
            // Cheat to shrink the window size to fit content
            var panelMin = panel.getMinimumSize();
            var newDims = new Dimension(panelMin.width, 400);
            panel.setMinimumSize(newDims);
            panel.setPreferredSize(newDims);
            addContentPanel(panel);
            KeyboardNavigationUtil.requestInitialFocus(panel);
		}
    }

    /**
     * Open a tool window by name. If the tool is already open, bring it to the front.
     * This uses the ToolRegistry to create the tool.
     * @param name The name of the tool to open.
     * @return The ContentPanel for the tool.
     */
    @Override
    public ContentPanel openToolWindow(String name) {
        return callOnEdtAndWait(() -> openToolWindowOnEdt(name));
    }

    private ContentPanel openToolWindowOnEdt(String name) {
        long openTimer = UXDiagnostics.startTimer();
        showLoadingStatus("Opening " + name + "...");
        // Is it already open?
		DockingAdapter existing = windows.stream()
						.filter(w -> w.getContent().getName().equals(name))
						.findFirst().orElse(null);
		if (existing != null) {
			Docking.bringToFront(existing);
			KeyboardNavigationUtil.requestInitialFocus(existing.getContent());
            UXDiagnostics.markDuration("ui.tool_window.open", openTimer,
                    "tool=" + name + ", created=false, mode=docking");
            hideLoadingStatus();
			return existing.getContent();
		}

        // Not found so make a new window
        Properties props = new Properties();
        var toolContent = withBusyCursor(() -> ToolRegistry.getTool(name, this, props));
        if (toolContent == null) {
            hideLoadingStatus();
            return null;
        }
        showLoadingStatus("Opening " + name + " (layout)...");
        addContentPanel(toolContent);
        KeyboardNavigationUtil.requestInitialFocus(toolContent);
        UXDiagnostics.markDuration("ui.tool_window.open", openTimer,
                "tool=" + name + ", created=true, mode=docking");
        hideLoadingStatus();

        return toolContent;
    }

    @Override
    public Simulation getSimulation() {
        return sim;
    }

    @Override
    public JFrame getTopFrame() {
        return this;
    }

    private void runOnEdtAndWait(Runnable action) {
        callOnEdtAndWait(() -> {
            action.run();
            return null;
        });
    }

    private <T> T callOnEdtAndWait(Supplier<T> action) {
        if (SwingUtilities.isEventDispatchThread()) {
            return action.get();
        }

        var result = new AtomicReference<T>();
        try {
            SwingUtilities.invokeAndWait(() -> result.set(action.get()));
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for EDT action", e);
        }
        catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException("EDT action failed", cause);
        }
        return result.get();
    }

    private <T> T withBusyCursor(Supplier<T> action) {
        if (!SwingUtilities.isEventDispatchThread()) {
            return action.get();
        }

        Cursor original = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            return action.get();
        }
        finally {
            setCursor(original);
        }
    }

    /**
     * Request to end the simulation. This will prompt the user for confirmation
     * if there are no pending saves, and then end the simulation.
     */
    @Override
	public void requestEndSimulation() {
		if (!sim.isSavePending()) {
			int reply = JOptionPane.showConfirmDialog(getTopFrame(),
					"Are you sure you want to exit?", "Exiting the Simulation", JOptionPane.YES_NO_CANCEL_OPTION);
			if (reply == JOptionPane.YES_OPTION) {

				getTopFrame().setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

				sim.endSimulation();
			}
		}
	}

    /**
     * Master clock pulse update. This will forward the pulse to all content panels
     * that implement the TemporalComponent interface.
     */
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
            if (pulse == null) {
                return;
            }

            for (var w : windows) {
                if (w.getContent() instanceof TemporalComponent listener) {
                    listener.clockUpdate(pulse);
                }
            }
            toolToolBar.incrementClocks(pulse.getMasterClock());
        }
        finally {
            uiPulseScheduled.set(false);
            if (pendingUiPulse.get() != null) {
                schedulePulseDispatch();
            }
        }
    }

    
    @Override
    public void pauseChange(boolean isPaused, boolean showPane) {
        // Do nothing
    }

    /**
     * Factory method to create and show a DockingWindow for the given simulation.
     * @param sim Simulation running.
     * @return The created DockingWindow.
     */
    public static DockingWindow create(Simulation sim) {
        var dw = new DockingWindow(sim);

        dw.setVisible(true);
        UXDiagnostics.mark("ui.docking.frame.visible");
        dw.installFirstInteractionProbe();
        return dw;
    }

    private void showLoadingStatus(String text) {
        loadingStatusDepth++;
        loadingStatusLabel.setText(text);
        loadingStatusLabel.setVisible(true);
    }

    private void hideLoadingStatus() {
        if (loadingStatusDepth <= 0) {
            return;
        }

        loadingStatusDepth--;
        if (loadingStatusDepth == 0) {
            loadingStatusLabel.setText(" ");
            loadingStatusLabel.setVisible(false);
        }
    }

    private void installFirstInteractionProbe() {
        if (!UXDiagnostics.isEnabled()) {
            return;
        }

        final long probeStart = UXDiagnostics.startTimer();
        final AWTEventListener listener = new AWTEventListener() {
            @Override
            public void eventDispatched(AWTEvent event) {
                if (!(event.getSource() instanceof Component source)) {
                    return;
                }
                if ((source != DockingWindow.this) && !javax.swing.SwingUtilities.isDescendingFrom(source, DockingWindow.this)) {
                    return;
                }

                boolean interaction = ((event instanceof MouseEvent mouse)
                        && (mouse.getID() == MouseEvent.MOUSE_PRESSED))
                        || ((event instanceof KeyEvent key)
                                && (key.getID() == KeyEvent.KEY_PRESSED));
                if (!interaction) {
                    return;
                }

                UXDiagnostics.markDuration("ui.first_interaction", probeStart,
                        "event_id=" + event.getID() + ", source=" + source.getClass().getSimpleName() + ", mode=docking");
                Toolkit.getDefaultToolkit().removeAWTEventListener(this);
            }
        };

        Toolkit.getDefaultToolkit().addAWTEventListener(listener,
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
    }

}
