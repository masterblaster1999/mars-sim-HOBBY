/*
 * Mars Simulation Project
 * NewTransportItemDialog.java
 * @date 2022-07-19
 * @author Scott Davis
 */
package com.mars_sim.ui.swing.tool.resupply;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Frame;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

import com.mars_sim.core.Simulation;
import com.mars_sim.core.logging.SimLogger;
import com.mars_sim.ui.swing.JComboBoxMW;
import com.mars_sim.ui.swing.MarsPanelBorder;


/**
 * A dialog for creating a new transport item.
 */
@SuppressWarnings("serial")
public class NewTransportItemDialog extends JDialog {

	private static final SimLogger logger = SimLogger.getLogger(NewTransportItemDialog.class.getName());
	private static final String FIRST_OPEN_PREFIX = "[UI-FIRST-OPEN] ";

	// Transport item types.
	private static final String DEFAULT_MESSAGE = "Select Transport Item Type";
	private static final String RESUPPLY_MISSION = "New Resupply Mission";
	private static final String ARRIVING_SETTLEMENT = "New Arriving Settlement";

	// Data members.
	private TransportItemEditingPanel editingPanel;
	private JPanel mainEditingPanel;
	private CardLayout mainEditingLayout;
	private JPanel emptyPanel;
	private TransportItemEditingPanel resupplyMissionPanel;
	private TransportItemEditingPanel arrivingSettlementPanel;
	private JButton createButton;
	private Simulation simulation;
	
	/**
	 * Constructor.
	 * @param parent the parent frame
	 * @param simulation the simulation instance
	 */
	@SuppressWarnings("unchecked")
	public NewTransportItemDialog(Frame parent, Simulation simulation) {

		// Use JDialog constructor
        super(parent, "New Transport Item", true); // true for modal
		this.simulation = simulation;

		setSize(580, 600);

		 // Create main panel
		JPanel mainPane = new JPanel(new BorderLayout());
        setContentPane(mainPane);

		// Create transport type panel.
		JPanel transportTypePanel = new JPanel(new FlowLayout(10, 10, FlowLayout.CENTER));
		getContentPane().add(transportTypePanel, BorderLayout.NORTH);

		// Create combo box for determining transport item type.
		JComboBoxMW<String> typeBox = new JComboBoxMW<>();
		typeBox.addItem(DEFAULT_MESSAGE);
		typeBox.addItem(RESUPPLY_MISSION);
		typeBox.addItem(ARRIVING_SETTLEMENT);
		typeBox.setSelectedItem(DEFAULT_MESSAGE);
		typeBox.addActionListener(e -> {
				JComboBox<?> cb = (JComboBox<?>) e.getSource();
				setEditingPanel((String) cb.getSelectedItem());
		});
		transportTypePanel.add(typeBox);

		// Create main editing panel.
		mainEditingLayout = new CardLayout();
		mainEditingPanel = new JPanel(mainEditingLayout);
		getContentPane().add(mainEditingPanel, BorderLayout.CENTER);

		// Create empty default panel.
		emptyPanel = new JPanel();
		emptyPanel.setBorder(new MarsPanelBorder());
		mainEditingPanel.add(emptyPanel, DEFAULT_MESSAGE);

		// Create the button pane.
		JPanel buttonPane = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
		getContentPane().add(buttonPane, BorderLayout.SOUTH);

		// Create create button.
		createButton = new JButton("Create");
		createButton.addActionListener(e ->
				// Create transport item and close dialog.
				createTransportItem());
		createButton.setEnabled(false);
		buttonPane.add(createButton);

		// Create cancel button.
		JButton cancelButton = new JButton("Cancel");
		cancelButton.addActionListener(e -> 
				// Close dialog.
				dispose()
		);
		buttonPane.add(cancelButton);
		
		// Set dialog behavior
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setLocationRelativeTo(parent);
	}

	/**
	 * Sets the editing panel.
	 * 
	 * @param panelKey the panel key string.
	 */
	private void setEditingPanel(String panelKey) {

		if (panelKey != null) {
			ensureEditingPanel(panelKey);
			mainEditingLayout.show(mainEditingPanel, panelKey);

			if (panelKey.equals(DEFAULT_MESSAGE)) {
				editingPanel = null;
				createButton.setEnabled(false);
			}
			else if (panelKey.equals(RESUPPLY_MISSION)) {
				editingPanel = resupplyMissionPanel;
				createButton.setEnabled(true);
			}
			else if (panelKey.equals(ARRIVING_SETTLEMENT)) {
				editingPanel = arrivingSettlementPanel;
				createButton.setEnabled(true);
			}
		}
	}

	private void ensureEditingPanel(String panelKey) {
		if (RESUPPLY_MISSION.equals(panelKey) && resupplyMissionPanel == null) {
			long startNanos = System.nanoTime();
			resupplyMissionPanel = new ResupplyMissionEditingPanel(simulation, null, null, this);
			mainEditingPanel.add(resupplyMissionPanel, RESUPPLY_MISSION);
			logFirstOpenDuration(RESUPPLY_MISSION, startNanos);
		}
		else if (ARRIVING_SETTLEMENT.equals(panelKey) && arrivingSettlementPanel == null) {
			long startNanos = System.nanoTime();
			arrivingSettlementPanel = new ArrivingSettlementEditingPanel(simulation, null, null, this);
			mainEditingPanel.add(arrivingSettlementPanel, ARRIVING_SETTLEMENT);
			logFirstOpenDuration(ARRIVING_SETTLEMENT, startNanos);
		}
	}

	private void logFirstOpenDuration(String subview, long startNanos) {
		long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
		logger.info(FIRST_OPEN_PREFIX + subview + " initialized in " + elapsedMillis + " ms");
	}

	public void setCreateButton(boolean value) {
		createButton.setEnabled(value);
	}

	/**
	 * Creates the new transport item and close the dialog.
	 */
	private void createTransportItem() {
		if ((editingPanel != null) && editingPanel.createTransportItem()) {
			dispose();
		}
	}
}
