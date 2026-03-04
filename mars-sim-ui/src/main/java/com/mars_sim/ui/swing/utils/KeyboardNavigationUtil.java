/*
 * Mars Simulation Project
 * KeyboardNavigationUtil.java
 * @date 2026-02-25
 */
package com.mars_sim.ui.swing.utils;

import java.awt.event.ActionEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.AbstractButton;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;

/**
 * Utility methods to keep keyboard navigation behavior consistent across Swing panels.
 * This configures focus traversal and attempts to add missing mnemonics for controls
 * that already expose text labels.
 */
public final class KeyboardNavigationUtil {

    private record MnemonicCandidate(int keyCode, int index) {}

    private KeyboardNavigationUtil() {
        // Utility class
    }

    /**
     * Applies standard keyboard navigation defaults to a UI container.
     *
     * @param root Root container
     */
    public static void enhance(Container root) {
        if (root == null) {
            return;
        }

        root.setFocusCycleRoot(true);
        root.setFocusTraversalPolicyProvider(true);
        if (root.getFocusTraversalPolicy() == null) {
            root.setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());
        }

        assignMissingMnemonics(root);
    }

    /**
     * Attempts to focus the first focusable component under the given root.
     *
     * @param root Root container
     */
    public static void requestInitialFocus(Container root) {
        if (root == null) {
            return;
        }

        SwingUtilities.invokeLater(() -> {
            Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            if (owner != null && SwingUtilities.isDescendingFrom(owner, root)) {
                return;
            }

            Component target = null;
            if (root.getFocusTraversalPolicy() != null) {
                target = root.getFocusTraversalPolicy().getDefaultComponent(root);
            }
            if (target == null) {
                target = findFirstFocusable(root);
            }
            if (target != null) {
                target.requestFocusInWindow();
            }
        });
    }

    /**
     * Applies consistent keyboard shortcuts for switching tabs on a tabbed pane.
     * Supports Ctrl+Tab/Ctrl+Shift+Tab and Ctrl+PageUp/Ctrl+PageDown.
     *
     * @param tabs Target tabbed pane
     */
    public static void enhanceTabs(JTabbedPane tabs) {
        if (tabs == null) {
            return;
        }

        InputMap ancestorMap = tabs.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        ActionMap actionMap = tabs.getActionMap();
        if (ancestorMap == null || actionMap == null) {
            return;
        }

        registerTabSwitch(tabs, ancestorMap, actionMap,
                KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.CTRL_DOWN_MASK),
                "keyboardNavigation.nextTab", +1);
        registerTabSwitch(tabs, ancestorMap, actionMap,
                KeyStroke.getKeyStroke(KeyEvent.VK_TAB, KeyEvent.CTRL_DOWN_MASK | KeyEvent.SHIFT_DOWN_MASK),
                "keyboardNavigation.prevTab", -1);
        registerTabSwitch(tabs, ancestorMap, actionMap,
                KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, KeyEvent.CTRL_DOWN_MASK),
                "keyboardNavigation.nextTabPage", +1);
        registerTabSwitch(tabs, ancestorMap, actionMap,
                KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, KeyEvent.CTRL_DOWN_MASK),
                "keyboardNavigation.prevTabPage", -1);
    }

    private static void registerTabSwitch(
            JTabbedPane tabs,
            InputMap inputMap,
            ActionMap actionMap,
            KeyStroke keyStroke,
            String actionKey,
            int direction) {

        inputMap.put(keyStroke, actionKey);
        actionMap.put(actionKey, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                cycleTab(tabs, direction);
            }
        });
    }

    private static void cycleTab(JTabbedPane tabs, int direction) {
        int tabCount = tabs.getTabCount();
        if (tabCount <= 1) {
            return;
        }

        int current = tabs.getSelectedIndex();
        if (current < 0) {
            current = 0;
        }

        int target = (current + direction) % tabCount;
        if (target < 0) {
            target += tabCount;
        }
        tabs.setSelectedIndex(target);
    }

    private static void assignMissingMnemonics(Container root) {
        Set<Integer> used = new HashSet<>();
        visit(root, c -> reserveExistingMnemonic(c, used));
        visit(root, c -> applyMissingMnemonic(c, used));
    }

    private static void reserveExistingMnemonic(Component c, Set<Integer> used) {
        if (c instanceof AbstractButton button && button.getMnemonic() != 0) {
            used.add(button.getMnemonic());
        }
        else if (c instanceof JLabel label && label.getDisplayedMnemonic() != 0) {
            used.add(label.getDisplayedMnemonic());
        }
    }

    private static void applyMissingMnemonic(Component c, Set<Integer> used) {
        if (c instanceof AbstractButton button) {
            applyButtonMnemonic(button, used);
        }
        else if (c instanceof JLabel label) {
            applyLabelMnemonic(label, used);
        }
    }

    private static void applyButtonMnemonic(AbstractButton button, Set<Integer> used) {
        if (button.getMnemonic() != 0) {
            return;
        }

        String text = button.getText();
        MnemonicCandidate candidate = findCandidate(text, used);
        if (candidate == null) {
            return;
        }

        button.setMnemonic(candidate.keyCode());
        try {
            button.setDisplayedMnemonicIndex(candidate.index());
        }
        catch (IllegalArgumentException ignored) {
            // Ignore if UI text representation cannot map the index.
        }
        used.add(candidate.keyCode());
    }

    private static void applyLabelMnemonic(JLabel label, Set<Integer> used) {
        if (label.getDisplayedMnemonic() != 0 || label.getLabelFor() == null) {
            return;
        }

        String text = label.getText();
        MnemonicCandidate candidate = findCandidate(text, used);
        if (candidate == null) {
            return;
        }

        label.setDisplayedMnemonic(candidate.keyCode());
        try {
            label.setDisplayedMnemonicIndex(candidate.index());
        }
        catch (IllegalArgumentException ignored) {
            // Ignore if UI text representation cannot map the index.
        }
        used.add(candidate.keyCode());
    }

    private static MnemonicCandidate findCandidate(String text, Set<Integer> used) {
        if (text == null || text.isBlank()) {
            return null;
        }

        // Avoid HTML-backed labels where character index mapping is unreliable.
        String lower = text.toLowerCase();
        if (lower.contains("<html")) {
            return null;
        }

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (!Character.isLetterOrDigit(ch)) {
                continue;
            }

            int keyCode = KeyEvent.getExtendedKeyCodeForChar(Character.toUpperCase(ch));
            if (keyCode == KeyEvent.VK_UNDEFINED || used.contains(keyCode)) {
                continue;
            }
            return new MnemonicCandidate(keyCode, i);
        }

        return null;
    }

    private static Component findFirstFocusable(Container root) {
        Deque<Component> queue = new ArrayDeque<>();
        queue.add(root);

        while (!queue.isEmpty()) {
            Component current = queue.removeFirst();
            if (current.isFocusable() && current.isEnabled() && current.isShowing()) {
                return current;
            }
            if (current instanceof Container container) {
                for (Component child : container.getComponents()) {
                    queue.addLast(child);
                }
            }
        }

        return null;
    }

    private static void visit(Container root, Consumer<Component> consumer) {
        Deque<Component> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            Component current = queue.removeFirst();
            consumer.accept(current);
            if (current instanceof Container container) {
                for (Component child : container.getComponents()) {
                    queue.addLast(child);
                }
            }
        }
    }
}
