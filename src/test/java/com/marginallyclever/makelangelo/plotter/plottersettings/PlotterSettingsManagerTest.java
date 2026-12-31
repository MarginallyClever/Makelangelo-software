package com.marginallyclever.makelangelo.plotter.plottersettings;

import com.marginallyclever.makelangelo.plotter.plotterrenderer.PlotterRendererFactory;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;

public class PlotterSettingsManagerTest {
    private static final String MAKELANGELO_6 = "Makelangelo 6";
    private String previousMakelangelo6UID;
    private boolean hadMakelangelo6Profile;
    private String previousLastSelected;

    @BeforeAll
    public static void beforeAll() {
        PreferencesHelper.start();
    }

    @BeforeEach
    public void preservePreferences() throws Exception {
        Preferences machines = PreferencesHelper.getPreferenceNode(PreferencesHelper.MakelangeloPreferenceKey.MACHINES);
        hadMakelangelo6Profile = machines.nodeExists(MAKELANGELO_6);
        previousLastSelected = machines.get(PlotterSettingsManager.KEY_MACHINE_LAST_SELECTED, null);
        if (hadMakelangelo6Profile) {
            previousMakelangelo6UID = MAKELANGELO_6 + " test backup " + UUID.randomUUID();
            PlotterSettings existing = new PlotterSettings(MAKELANGELO_6);
            existing.setRobotUID(previousMakelangelo6UID);
            existing.save();
            machines.node(MAKELANGELO_6).removeNode();
        }
    }

    @AfterEach
    public void restorePreferences() throws Exception {
        Preferences machines = PreferencesHelper.getPreferenceNode(PreferencesHelper.MakelangeloPreferenceKey.MACHINES);
        if (hadMakelangelo6Profile) {
            PlotterSettings previous = new PlotterSettings(previousMakelangelo6UID);
            previous.setRobotUID(MAKELANGELO_6);
            previous.save();
            machines.node(previousMakelangelo6UID).removeNode();
        } else if (machines.nodeExists(MAKELANGELO_6)) {
            machines.node(MAKELANGELO_6).removeNode();
        }
        if (previousLastSelected == null) {
            machines.remove(PlotterSettingsManager.KEY_MACHINE_LAST_SELECTED);
        } else {
            machines.put(PlotterSettingsManager.KEY_MACHINE_LAST_SELECTED, previousLastSelected);
        }
    }

    @Test
    public void testDefaultProfilesExist() {
        PlotterSettingsManager plotterSettingsManager = new PlotterSettingsManager();
        Collection<String> list = plotterSettingsManager.getProfileNames();
        Assertions.assertTrue(list.contains("Makelangelo 5"));
        Assertions.assertTrue(list.contains("Makelangelo Huge"));
        Assertions.assertTrue(list.contains(MAKELANGELO_6));

        PlotterSettings profile = new PlotterSettings(MAKELANGELO_6);
        Assertions.assertEquals(-325, profile.getDouble(PlotterSettings.LIMIT_LEFT));
        Assertions.assertEquals(325, profile.getDouble(PlotterSettings.LIMIT_RIGHT));
        Assertions.assertEquals(-500, profile.getDouble(PlotterSettings.LIMIT_BOTTOM));
        Assertions.assertEquals(500, profile.getDouble(PlotterSettings.LIMIT_TOP));
        Assertions.assertEquals(5400, profile.getDouble(PlotterSettings.FEED_RATE_TRAVEL));
        Assertions.assertEquals(5400, profile.getDouble(PlotterSettings.FEED_RATE_DRAW));
        Assertions.assertEquals(3000, profile.getDouble(PlotterSettings.MAX_ACCELERATION));
        Assertions.assertEquals(PlotterRendererFactory.MAKELANGELO_5.getName(), profile.getString(PlotterSettings.STYLE));
        Assertions.assertEquals("G0 X10.000 Y20.000", profile.getPlotterProfile().getTravelToString(10, 20));
        Assertions.assertEquals("M280 P0 S90.0 T150.0\nG0 F5400.0", profile.getPlotterProfile().getPenUpString());
        Assertions.assertEquals("M280 P0 S25.0 T250.0\nG1 F5400.0", profile.getPlotterProfile().getPenDownString());

        plotterSettingsManager.setLastSelectedProfile(MAKELANGELO_6);
        Assertions.assertEquals(MAKELANGELO_6, plotterSettingsManager.getLastSelectedProfile().getUID());

        String copyUID = MAKELANGELO_6 + " copy " + UUID.randomUUID();
        try {
            Assertions.assertFalse(plotterSettingsManager.saveAs(MAKELANGELO_6, copyUID));
            PlotterSettings copy = new PlotterSettings(copyUID);
            Assertions.assertEquals(copyUID, copy.getUID());
            Assertions.assertEquals("Makelangelo 5", copy.getProgenitor());
            Assertions.assertEquals(PlotterRendererFactory.MAKELANGELO_5.getName(), copy.getString(PlotterSettings.STYLE));
            Assertions.assertEquals(-325, copy.getDouble(PlotterSettings.LIMIT_LEFT));
        } finally {
            plotterSettingsManager.deleteProfile(copyUID);
        }
    }

    @Test
    public void existingMakelangelo6ProfileIsNotOverwritten() {
        PlotterSettings existing = new PlotterSettings(MAKELANGELO_6);
        existing.setDouble(PlotterSettings.LIMIT_LEFT, -123);
        existing.setString(PlotterSettings.STYLE, PlotterRendererFactory.CARTESIAN.getName());
        existing.setString(PlotterSettings.START_GCODE, "KEEP THIS PROFILE");
        existing.save();

        new PlotterSettingsManager();

        PlotterSettings actual = new PlotterSettings(MAKELANGELO_6);
        Assertions.assertEquals(-123, actual.getDouble(PlotterSettings.LIMIT_LEFT));
        Assertions.assertEquals(PlotterRendererFactory.CARTESIAN.getName(), actual.getString(PlotterSettings.STYLE));
        Assertions.assertEquals("KEEP THIS PROFILE", actual.getString(PlotterSettings.START_GCODE));
    }

    @Test
    public void ancestryTest() {
        PlotterSettingsManager plotterSettingsManager = new PlotterSettingsManager();
        PlotterSettings m5 = new PlotterSettings("Makelangelo 5");
        // get a unique name
        String name1 = m5.getUID();
        List<String> names = new ArrayList<>(plotterSettingsManager.getProfileNames());
        String name2 = getUniqueName(names,name1);
        names.add(name2);
        String name3 = getUniqueName(names,name1);

        plotterSettingsManager.saveAs(m5.getUID(),name2);
        plotterSettingsManager.saveAs(name2,name3);
        PlotterSettings a2 = new PlotterSettings(name2);
        PlotterSettings a3 = new PlotterSettings(name2);
        String name4 = a2.getProgenitor();
        boolean b2 = a2.getProgenitor().equals(m5.getProgenitor());
        boolean b3 = a3.getProgenitor().equals(m5.getProgenitor());
        plotterSettingsManager.deleteProfile(name2);
        plotterSettingsManager.deleteProfile(name3);
        assert(!name4.isEmpty());
        assert(b2);
        assert(b3);
    }

    private String getUniqueName(List<String> names,String name1) {
        String name2;
        int i=1;
        do {
            name2 = name1 + i;
            i++;
        } while(names.contains(name2));
        return name2;
    }
}
