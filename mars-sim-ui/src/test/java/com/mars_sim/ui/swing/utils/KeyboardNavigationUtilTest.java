package com.mars_sim.ui.swing.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class KeyboardNavigationUtilTest {

    @Test
    void testEnhanceSetsFocusTraversalDefaults() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel root = new JPanel();
            root.add(new JButton("Open"));

            KeyboardNavigationUtil.enhance(root);

            assertTrue(root.isFocusCycleRoot(), "Expected focus cycle root to be enabled.");
            assertTrue(root.isFocusTraversalPolicyProvider(), "Expected traversal policy provider to be enabled.");
            assertNotNull(root.getFocusTraversalPolicy(), "Expected focus traversal policy to be available.");
        });
    }

    @Test
    void testEnhanceAssignsMnemonicsForCommonFormControls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel root = new JPanel();
            JButton navigator = new JButton("Navigator");
            JButton search = new JButton("Search");
            JTextField filterField = new JTextField(12);
            JLabel filter = new JLabel("Filter");
            filter.setLabelFor(filterField);

            root.add(navigator);
            root.add(search);
            root.add(filter);
            root.add(filterField);

            KeyboardNavigationUtil.enhance(root);

            assertTrue(navigator.getMnemonic() != 0, "Navigator button should get a mnemonic.");
            assertTrue(search.getMnemonic() != 0, "Search button should get a mnemonic.");
            assertTrue(filter.getDisplayedMnemonic() != 0, "Filter label should get a mnemonic.");

            Set<Integer> mnemonics = new HashSet<>();
            mnemonics.add(navigator.getMnemonic());
            mnemonics.add(search.getMnemonic());
            mnemonics.add(filter.getDisplayedMnemonic());
            assertTrue(mnemonics.size() == 3, "Expected unique mnemonics in the smoke form.");
        });
    }

    @Test
    void testRequestInitialFocusIsSafeWhenComponentIsNotVisible() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JPanel root = new JPanel();
            root.add(new JButton("Open"));
            KeyboardNavigationUtil.enhance(root);
            KeyboardNavigationUtil.requestInitialFocus(root);
        });

        assertDoesNotThrow(() -> SwingUtilities.invokeAndWait(() -> {
            // Drain EDT queue to execute deferred focus request.
        }));
    }

    @Test
    void testEnhanceTabsRegistersCyclingShortcuts() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JTabbedPane tabs = new JTabbedPane();
            tabs.addTab("One", new JPanel());
            tabs.addTab("Two", new JPanel());
            tabs.addTab("Three", new JPanel());
            tabs.setSelectedIndex(0);

            KeyboardNavigationUtil.enhanceTabs(tabs);

            var inputMap = tabs.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
            KeyStroke nextStroke = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB,
                    java.awt.event.KeyEvent.CTRL_DOWN_MASK);
            Object nextActionKey = inputMap.get(nextStroke);
            assertNotNull(nextActionKey, "Ctrl+Tab should be mapped.");

            Action nextAction = tabs.getActionMap().get(nextActionKey);
            assertNotNull(nextAction, "Ctrl+Tab action should be registered.");
            nextAction.actionPerformed(null);
            assertTrue(tabs.getSelectedIndex() == 1, "Ctrl+Tab should move to next tab.");

            KeyStroke previousStroke = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_TAB,
                    java.awt.event.KeyEvent.CTRL_DOWN_MASK | java.awt.event.KeyEvent.SHIFT_DOWN_MASK);
            Object previousActionKey = inputMap.get(previousStroke);
            assertNotNull(previousActionKey, "Ctrl+Shift+Tab should be mapped.");

            Action previousAction = tabs.getActionMap().get(previousActionKey);
            assertNotNull(previousAction, "Ctrl+Shift+Tab action should be registered.");
            previousAction.actionPerformed(null);
            assertTrue(tabs.getSelectedIndex() == 0, "Ctrl+Shift+Tab should move to previous tab.");
        });
    }
}
