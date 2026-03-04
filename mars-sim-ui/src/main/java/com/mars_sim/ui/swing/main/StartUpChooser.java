/*
 * Mars Simulation Project
 * StartUpChooser.java
 * @date 2025-09-23
 * @author Barry Evans
 */
package com.mars_sim.ui.swing.main;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.filechooser.FileFilter;

import com.formdev.flatlaf.util.SystemInfo;
import com.mars_sim.core.Simulation;
import com.mars_sim.core.SimulationRuntime;
import com.mars_sim.core.authority.Authority;
import com.mars_sim.core.authority.AuthorityFactory;
import com.mars_sim.core.configuration.Scenario;
import com.mars_sim.core.configuration.ScenarioConfig;
import com.mars_sim.core.structure.SettlementTemplate;
import com.mars_sim.core.structure.SettlementTemplateConfig;
import com.mars_sim.core.tool.Msg;
import com.mars_sim.ui.swing.ImageLoader;
import com.mars_sim.ui.swing.MainWindow;
import com.mars_sim.ui.swing.tool.TexturedPanel;

/**
 * This class is a simple dialog to let user choose how to start the simulation.
 */
@SuppressWarnings("serial")
public class StartUpChooser extends JDialog {
    /**
     * Files filter for simulation files.
     */
    private static class SimFileFilter extends FileFilter {
        @Override
        public boolean accept(java.io.File f) {
            if (f.isDirectory()) {
                return true;
            }
            String name = f.getName().toLowerCase();
            return name.endsWith(Simulation.SAVE_FILE_EXTENSION);
        }

        @Override
        public String getDescription() {
            return "Saved simulation file (" + Simulation.SAVE_FILE_EXTENSION + ")";
        }
    }

    private static final String WHITESPACE  = " ";
    private static final String SHORTCUT_HINT = "ENTER confirms • 1-6 quick pick • ↑/↓/Home/End navigate • Esc exits";
    private static final String DEFAULT_SELECTION_TITLE = "No startup option selected";
    private static final String DEFAULT_SELECTION_HINT = "Use ↑/↓ or 1-6 to switch quickly.";

    private static final String[] SELECTION_HINTS = {
            "Start a new simulation using default settings.",
            "Open a previously saved simulation file.",
            "Load the last-saved simulation directly.",
            "Create a simulation from a predefined scenario.",
            "Create a settlement from a predefined template.",
            "Open the scenario editor before starting."
    };
    
    static final int NEW_SIM = 0;
    static final int LOAD_SIM = 1;
    static final int EDIT_SCENARIO = 2;
    static final int SCENARIO = 3;
    static final int TEMPLATE = 4;
    static final int EXIT = 5;
    static final int NEW_SOCIETY = 6;
    
    
    private String scenarioLabel = Msg.getString("StartUpChooser.scenario");
    private String templateLabel = Msg.getString("StartUpChooser.template");

    private ScenarioConfig scenarioConfig = null;
    private AuthorityFactory authorityConfig = null;
    private SettlementTemplateConfig templateConfig = null;

    private int selected = -1;
    private String selectedFile;
    private Scenario selectedScenario;
    private SettlementTemplate selectedTemplate;
    private Authority selectedAuthority;
    
    private List<JButton> buttonList = new ArrayList<>();
    
    private JButton currentButtonFocus;
    private JLabel statusLabel;
    private JLabel selectedOptionTitle;
    private JLabel selectedOptionHint;

    private GradientPaint gradient;
    
    private Border dashBorder;
    
    private Font font18 = new Font(Font.DIALOG, Font.BOLD, 18);
    private Font font14 = new Font(Font.DIALOG, Font.PLAIN, 14);
    
    private Color darkBrown = new Color(78, 53, 36);
    private Color bearBrown = new Color(101, 56, 24);
    
    /**
     * Shows the start chooser to the user. Pass in the various configuration pools for their selection.
     * 
     * @param scenarioConfig
     * @param templateConfig
     * @param authorityConfig
     */
    StartUpChooser(ScenarioConfig scenarioConfig, SettlementTemplateConfig templateConfig,
                    AuthorityFactory authorityConfig) {
        super(new JFrame());

        this.scenarioConfig = scenarioConfig;
        this.templateConfig = templateConfig;
        this.authorityConfig = authorityConfig;
        
		setSize(318, 392);
		
		if (SystemInfo.isMacOS) {
			final Toolkit defaultToolkit = Toolkit.getDefaultToolkit();
			Image image = defaultToolkit.getImage(getClass().getResource(MainWindow.LANDER_91_PATH));
			final Taskbar taskbar = Taskbar.getTaskbar();
			taskbar.setIconImage(image);
			// Move the menu bar out of the main window to the top of the screen
			System.setProperty( "apple.laf.useScreenMenuBar", "true" );
		}
		else {
			setIconImage(MainWindow.getIconImage());
		}

        setResizable(false);
		setTitle(Msg.getString("StartUpChooser.title")); // -NLS-1$


        Image image = ImageLoader.getImage("starter");
        
		TexturedPanel contentPanel = new TexturedPanel(image);
		
		contentPanel.setLayout(new BorderLayout());
		contentPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		
        add(contentPanel);

        JLabel instructions = new JLabel(Msg.getString("StartUpChooser.instructions"));
        instructions.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                            BorderFactory.createEmptyBorder(2, 2, 2, 2)));
        instructions.setHorizontalAlignment(SwingConstants.CENTER);
        instructions.setFont(new Font(Font.DIALOG, Font.BOLD, 12));
        instructions.setForeground(darkBrown);
        contentPanel.add(instructions, BorderLayout.NORTH);

        JPanel statusPanel = new JPanel();
        statusPanel.setLayout(new BoxLayout(statusPanel, BoxLayout.Y_AXIS));
        statusPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        statusPanel.setOpaque(false);
        statusPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(198, 146, 82), 1),
                BorderFactory.createEmptyBorder(5, 6, 5, 6)));

        JPanel selectedOptionPanel = new JPanel();
        selectedOptionPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        selectedOptionPanel.setLayout(new BoxLayout(selectedOptionPanel, BoxLayout.Y_AXIS));
        selectedOptionPanel.setOpaque(true);
        selectedOptionPanel.setBackground(new Color(250, 238, 218));
        selectedOptionPanel.setMaximumSize(new Dimension(242, 54));
        selectedOptionPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(120, 74, 34), 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));

        JLabel selectedOptionHeader = new JLabel("Selected option");
        selectedOptionHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        selectedOptionHeader.setFont(new Font(Font.DIALOG, Font.BOLD, 10));
        selectedOptionHeader.setForeground(new Color(132, 75, 29));

        selectedOptionTitle = new JLabel(DEFAULT_SELECTION_TITLE);
        selectedOptionTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        selectedOptionTitle.setFont(new Font(Font.DIALOG, Font.BOLD, 12));
        selectedOptionTitle.setForeground(new Color(72, 42, 22));

        selectedOptionHint = new JLabel(DEFAULT_SELECTION_HINT);
        selectedOptionHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        selectedOptionHint.setFont(new Font(Font.DIALOG, Font.PLAIN, 11));
        selectedOptionHint.setForeground(new Color(92, 56, 32));

        selectedOptionPanel.add(selectedOptionHeader);
        selectedOptionPanel.add(Box.createVerticalStrut(3));
        selectedOptionPanel.add(selectedOptionTitle);
        selectedOptionPanel.add(selectedOptionHint);

        statusLabel = new JLabel(SHORTCUT_HINT);
        statusLabel.setHorizontalAlignment(SwingConstants.CENTER);
        statusLabel.setFont(new Font(Font.DIALOG, Font.PLAIN, 10));
        statusLabel.setForeground(new Color(89, 53, 32));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));

        statusPanel.add(selectedOptionPanel);
        statusPanel.add(statusLabel);
        contentPanel.add(statusPanel, BorderLayout.SOUTH);

        // Sets the dialog content panel.
        TexturedPanel buttonPanel = new TexturedPanel(image);
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));
        buttonPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonPanel.setAlignmentY(Component.CENTER_ALIGNMENT);
        buttonPanel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        
        contentPanel.add(buttonPanel, BorderLayout.CENTER);

        gradient = new GradientPaint(
        	    0, 0, Color.YELLOW,
        	    80, 80, Color.ORANGE
        	);
        
        dashBorder = BorderFactory.createDashedBorder(gradient, 2.5f, 7.0f, 1.5f, true);
        
        addStartButton(buttonPanel, "newSim", e -> choiceMade(NEW_SIM), KeyEvent.VK_1);
        addStartButton(buttonPanel, "load", e -> selectSimFile(), KeyEvent.VK_2);
        addStartButton(buttonPanel, "loadDefault", e -> choiceMade(LOAD_SIM), KeyEvent.VK_3);
        addStartButton(buttonPanel, "loadScenario", e -> selectScenario(), KeyEvent.VK_4);
        addStartButton(buttonPanel, "loadTemplate", e -> selectTemplate(), KeyEvent.VK_5);
        addStartButton(buttonPanel, "editScenario", e -> choiceMade(EDIT_SCENARIO), KeyEvent.VK_6);
        
        
        
    	// Set the location of the dialog at the center of the screen.
		Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
		setLocation((screenSize.width - getWidth()) / 2, (screenSize.height - getHeight()) / 2);
		setVisible(true);
        addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent event) {
				choiceMade(EXIT);
			}
		});
        
        // Set up keyboard binding
        addKeyboardBinding(buttonPanel);
        currentButtonFocus.requestFocusInWindow();
        updateStatusLabel();
    }

    private void addKeyboardBinding(JPanel buttonPanel) {
       	InputMap inputMap = buttonPanel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
       	ActionMap actionMap = buttonPanel.getActionMap();

    	inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "moveUp");
    	inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "moveDown");
    	inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_HOME, 0), "moveFirst");
    	inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_END, 0), "moveLast");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "activateCurrent");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "exit");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_1, 0), "activateButton1");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_2, 0), "activateButton2");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_3, 0), "activateButton3");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_4, 0), "activateButton4");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_5, 0), "activateButton5");
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_6, 0), "activateButton6");

    	currentButtonFocus = buttonList.get(0);
    	
    	actionMap.put("moveUp", new AbstractAction() {
    	    public void actionPerformed(ActionEvent e) {
    	        // Logic to move focus up
    	        moveFocusUp();
    	    }
    	});

    	actionMap.put("moveDown", new AbstractAction() {
    	    public void actionPerformed(ActionEvent e) {
    	        // Logic to move focus down
    	        moveFocusDown();
    	    }
    	});
    	actionMap.put("moveFirst", new AbstractAction() {
    	    public void actionPerformed(ActionEvent e) {
    	        moveFocusTo(0);
    	    }
    	});
    	actionMap.put("moveLast", new AbstractAction() {
    	    public void actionPerformed(ActionEvent e) {
    	        moveFocusTo(buttonList.size() - 1);
    	    }
    	});
    	
        actionMap.put("activateCurrent", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                activateCurrentSelection();
            }
        });
        
        actionMap.put("exit", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                choiceMade(EXIT);
            }
        });
        
        actionMap.put("activateButton1", quickButtonAction(0));
        actionMap.put("activateButton2", quickButtonAction(1));
        actionMap.put("activateButton3", quickButtonAction(2));
        actionMap.put("activateButton4", quickButtonAction(3));
        actionMap.put("activateButton5", quickButtonAction(4));
        actionMap.put("activateButton6", quickButtonAction(5));
    }

    private AbstractAction quickButtonAction(int index) {
        return new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                activateButton(index);
            }
        };
    }

    private void activateButton(int index) {
        if (index >= 0 && index < buttonList.size()) {
            buttonList.get(index).doClick();
        }
    }

    private void activateCurrentSelection() {
        if (currentButtonFocus != null) {
            currentButtonFocus.doClick();
        }
    }
    
    private void moveFocusUp() {
    	int index = buttonList.indexOf(currentButtonFocus);
        if (index == -1) {
            moveFocusTo(0);
            return;
        }
    	int nextIndex = index - 1;
    	int size = buttonList.size();
    	if (nextIndex == -1) {
    		nextIndex = size - 1;
    	}
        moveFocusTo(nextIndex);
    }

    private void moveFocusDown() {
    	int index = buttonList.indexOf(currentButtonFocus);
        if (index == -1) {
            moveFocusTo(0);
            return;
        }
    	int nextIndex = index + 1;
    	int size = buttonList.size();
    	if (nextIndex == size) {
    		nextIndex = 0;
    	}
        moveFocusTo(nextIndex);
    }

    private void moveFocusTo(int index) {
    	int size = buttonList.size();
    	if (size == 0) {
    		return;
    	}
        int safeIndex = Math.max(0, Math.min(index, size - 1));
        currentButtonFocus = buttonList.get(safeIndex);
        currentButtonFocus.requestFocusInWindow();
        updateStatusLabel();
    }
    
    private void addStartButton(JPanel panel, String labelKey, ActionListener action, int hotKey) {
        JButton button = new JButton(WHITESPACE + Msg.getString("StartUpChooser." + labelKey) + WHITESPACE);
        buttonList.add(button);
        button.setFocusable(true);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setAlignmentY(Component.CENTER_ALIGNMENT);
        button.putClientProperty( "JButton.buttonType", "roundRect" );
        button.setOpaque(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setPreferredSize(new Dimension(235, 34));
        button.setMinimumSize(button.getPreferredSize());
        button.setMaximumSize(button.getPreferredSize());
        button.setFont(font14);
        button.setForeground(bearBrown);
        button.setMnemonic(hotKey);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(145, 95, 40), 1, true),
                BorderFactory.createEmptyBorder(3, 10, 3, 10)));
        button.setToolTipText(Msg.getString("StartUpChooser." + labelKey + ".tooltip")
                + " (Shortcut: " + KeyEvent.getKeyText(hotKey) + ")");
        button.addActionListener(action);

        if (!panel.getComponents().isEmpty()) {
            panel.add(Box.createVerticalStrut(6));         
        }
        panel.add(button);
        
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.requestFocusInWindow();
            }
        });
        
        button.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
            	button.setFont(font18);
                button.setBorderPainted(true);
                button.setBorder(dashBorder);
                currentButtonFocus = button;
                updateStatusLabel();
            }

            @Override
            public void focusLost(FocusEvent e) {
            	button.setFont(font14);
            	// Remove the border
            	button.setBorderPainted(false);
            }
        });
        
        // Note: By default, a JButton is triggered by the Spacebar when it has focus, 
        // as Swing automatically binds the SPACE key to the button's action.
        
        // Trigger the button with the Enter key,
    	button.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
    	button.getActionMap().put("pressed", button.getAction());
    }

    private void selectTemplate() {
        var content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        content.add(new JLabel());
        		
        content.add(SelectionDialog.createComboPane(templateLabel, templateConfig.getKnownItems(),
                                                s -> selectedTemplate = s));
        content.add(SelectionDialog.createComboPane(Msg.getString("StartUpChooser.authority"), authorityConfig.getKnownItems(),
                                                s -> selectedAuthority = s));
        if (SelectionDialog.showDialog(this, content, templateLabel)) {
            choiceMade(TEMPLATE);
        }
        else {
            selectedTemplate = null;
            selectedAuthority = null;
            returnToChooser();
        }
    }

    private void selectScenario() {
        var content = SelectionDialog.createComboPane(scenarioLabel, scenarioConfig.getKnownItems(), s -> selectedScenario = s);

        if (SelectionDialog.showDialog(this, content, scenarioLabel)) {
            choiceMade(SCENARIO);
        }
        else {
            selectedScenario = null;
            returnToChooser();
        }
    }

    /**
	 * Performs the process of loading a simulation.
	 */
    private void selectSimFile() {
		JFileChooser chooser = new JFileChooser(SimulationRuntime.getSaveDir());
        chooser.setFileFilter(new SimFileFilter());
		chooser.setDialogTitle(Msg.getString("MainWindow.dialogLoadSavedSim")); // -NLS-1$
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			selectedFile = chooser.getSelectedFile().getAbsolutePath();
            choiceMade(LOAD_SIM);
		}
        else {
            selectedFile = null;
            returnToChooser();
        }
	}

    private void returnToChooser() {
        if (currentButtonFocus == null) {
            currentButtonFocus = buttonList.get(0);
        }
        final JButton buttonToFocus = currentButtonFocus;
        SwingUtilities.invokeLater(buttonToFocus::requestFocusInWindow);
        updateStatusLabel();
    }

    private void updateStatusLabel() {
        if (statusLabel != null && currentButtonFocus != null) {
            int index = buttonList.indexOf(currentButtonFocus);
            if (index >= 0 && index < SELECTION_HINTS.length) {
                String optionText = currentButtonFocus.getText().trim();
                if (selectedOptionTitle != null) {
                    selectedOptionTitle.setText("→ " + optionText);
                }
                if (selectedOptionHint != null) {
                    selectedOptionHint.setText(SELECTION_HINTS[index]);
                }
                statusLabel.setText(SHORTCUT_HINT);
            }
            else {
                if (selectedOptionTitle != null) {
                    selectedOptionTitle.setText("Current: " + currentButtonFocus.getText().trim());
                }
                if (selectedOptionHint != null) {
                    selectedOptionHint.setText("");
                }
                statusLabel.setText("Press Enter to select | Shortcuts: 1-6, ↑/↓, Esc");
            }
        }
        else {
            statusLabel.setText(SHORTCUT_HINT);
            if (selectedOptionTitle != null) {
                selectedOptionTitle.setText(DEFAULT_SELECTION_TITLE);
            }
            if (selectedOptionHint != null) {
                selectedOptionHint.setText(DEFAULT_SELECTION_HINT);
            }
        }
    }

    private synchronized void choiceMade(int choice) {
        selected = choice;
        dispose();
		notifyAll();
	}

    /**
     * Gets the choice made by the user. This method blocks until a choice is made.
     * @return The choice made by the user.
     */
    public synchronized int getChoice() {
        while (selected == -1) {
            try {
                wait();
            } catch (InterruptedException e)  {
                Thread.currentThread().interrupt();
            }
        }
        return selected;
    }

    /**
     * Gets the selected file if the user chose to load a simulation.
     * @return Path to the selected file to load; may be null if default is to be used.
     */
    public String getSelectedFile() {
        return selectedFile;
    }

    /**
     * Return the selected Scenario if the user chose to load a scenario.
     * @return Scenario selected.
     */
    public Scenario getScenario() {
        return selectedScenario;
    }

    /**
     * Return the selected Template if the user chose to load a settlement template.
     * @return Template selected.
     */
    public SettlementTemplate getTemplate() {
        return selectedTemplate;
    }

    /**
     * Return the selected Authority if the user chose to load a settlement template.
     * This may be null if the default authority is to be used.
     * @return Authority selected; may be null.
     */
    public Authority getAuthority() {
        return selectedAuthority;
    }
}

