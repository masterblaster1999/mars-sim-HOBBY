package com.mars_sim.ui.swing.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.mars_sim.ui.swing.astroarts.OrbitViewer;
import com.mars_sim.ui.swing.tool.commander.CommanderWindow;
import com.mars_sim.ui.swing.tool.entitybrowser.EntityBrowser;
import com.mars_sim.ui.swing.tool.guide.GuideWindow;
import com.mars_sim.ui.swing.tool.monitor.MonitorWindow;
import com.mars_sim.ui.swing.tool.navigator.NavigatorWindow;
import com.mars_sim.ui.swing.tool.resupply.ResupplyWindow;
import com.mars_sim.ui.swing.tool.search.SearchWindow;
import com.mars_sim.ui.swing.tool.settlement.SettlementWindow;
import com.mars_sim.ui.swing.tool.time.TimeTool;

class ToolWindowMetadataSmokeTest {

    private static final Class<?>[] TOOL_TYPES = {
        EntityBrowser.class,
        OrbitViewer.class,
        TimeTool.class,
        GuideWindow.class,
        SearchWindow.class,
        CommanderWindow.class,
        ResupplyWindow.class,
        SettlementWindow.class,
        NavigatorWindow.class,
        MonitorWindow.class
    };

    @Test
    void testToolNamesArePresentAndUnique() throws Exception {
        Set<String> names = new HashSet<>();
        for (Class<?> toolType : TOOL_TYPES) {
            String name = readToolName(toolType);
            assertFalse(name.isBlank(), toolType.getSimpleName() + ".NAME should not be blank.");
            assertTrue(names.add(name), "Duplicate tool name detected: " + name);
        }
    }

    @Test
    void testExpectedRegistryToolNamesHaventDrifted() throws Exception {
        Set<String> actual = new HashSet<>();
        for (Class<?> toolType : TOOL_TYPES) {
            actual.add(readToolName(toolType));
        }

        Set<String> expected = Set.of(
            "entitybrowser",
            "astro",
            "time",
            "guide",
            "search",
            "dashboard",
            "resupply",
            "settlement_map",
            "navigator",
            "monitor"
        );

        assertEquals(expected, actual, "Tool names changed. Update smoke checklist and toolbar/menu wiring as needed.");
    }

    private static String readToolName(Class<?> toolType) throws NoSuchFieldException, IllegalAccessException {
        Field nameField = toolType.getField("NAME");
        Object rawValue = nameField.get(null);
        assertTrue(rawValue instanceof String,
                () -> "Expected " + toolType.getSimpleName() + ".NAME to be a String but was "
                        + (rawValue == null ? "null" : rawValue.getClass().getName())
                        + ". Available fields: " + Arrays.toString(toolType.getFields()));
        return ((String) rawValue).trim();
    }
}
