package com.marginallyclever.makelangelo.plotter.plottersettings;

import com.marginallyclever.makelangelo.plotter.plotterrenderer.PlotterRendererFactory;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public class PlotterProfileTest {
	private static final String ROBOT_TEST_UID = "plotter-profile-test";

	@BeforeAll
	public static void beforeAll() {
		PreferencesHelper.start();
	}

	@Test
	public void commonCommandsAreSharedAcrossRendererStyles() {
		PlotterSettings settings = new PlotterSettings();
		PlotterProfile profile = settings.getPlotterProfile();

		for (PlotterRendererFactory renderer : PlotterRendererFactory.values()) {
			settings.setString(PlotterSettings.STYLE, renderer.getName());

			Assertions.assertSame(profile, settings.getPlotterProfile());
			Assertions.assertEquals("G0 X10.500 Y-20.250", profile.getTravelToString(10.5, -20.25));
			Assertions.assertEquals("G1 X10.500 Y-20.250", profile.getDrawToString(10.5, -20.25));
			Assertions.assertEquals("M280 P0 S90.0 T250.0\nG0 F3000.0", profile.getPenUpString());
			Assertions.assertEquals("M280 P0 S25.0 T150.0\nG1 F3000.0", profile.getPenDownString());
			Assertions.assertEquals("M0 Ready red and click", profile.getToolChangeString(Color.RED.getRGB()));
			Assertions.assertEquals(PlotterSettings.DEFAULT_FIND_HOME_GCODE, profile.getFindHomeString());
		}
	}

	@Test
	public void profileReadsChangesAndSettingsMethodsRemainDelegates() {
		PlotterSettings settings = new PlotterSettings();
		PlotterProfile profile = settings.getPlotterProfile();
		settings.setString(PlotterSettings.PEN_UP_GCODE, "UP %1 %2 %3");
		settings.setString(PlotterSettings.PEN_DOWN_GCODE, "DOWN %4 %5 %6");
		settings.setDouble(PlotterSettings.PEN_ANGLE_UP, 91);
		settings.setDouble(PlotterSettings.PEN_ANGLE_UP_TIME, 122);
		settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL, 345);
		settings.setDouble(PlotterSettings.PEN_ANGLE_DOWN, 31);
		settings.setDouble(PlotterSettings.PEN_ANGLE_DOWN_TIME, 222);
		settings.setDouble(PlotterSettings.FEED_RATE_DRAW, 654);
		settings.setString(PlotterSettings.FIND_HOME_GCODE, "G28 Z");

		Assertions.assertEquals("UP 91.0 122.0 345.0", profile.getPenUpString());
		Assertions.assertEquals("DOWN 31.0 222.0 654.0", profile.getPenDownString());
		Assertions.assertEquals("G28 Z", profile.getFindHomeString());
		Assertions.assertEquals(profile.getTravelToString(1, 2), settings.getTravelToString(1, 2));
		Assertions.assertEquals(profile.getDrawToString(1, 2), settings.getDrawToString(1, 2));
		Assertions.assertEquals(profile.getPenUpString(), settings.getPenUpString());
		Assertions.assertEquals(profile.getPenDownString(), settings.getPenDownString());
		Assertions.assertEquals(profile.getToolChangeString(Color.BLUE.getRGB()), settings.getToolChangeString(Color.BLUE.getRGB()));
		Assertions.assertEquals(profile.getFindHomeString(), settings.getFindHomeString());
	}

	@Test
	public void profileReflectsSettingsLoadedFromPreferences() {
		PlotterSettings savedSettings = new PlotterSettings();
		savedSettings.setRobotUID(ROBOT_TEST_UID);
		savedSettings.setString(PlotterSettings.PEN_UP_GCODE, "UP %1");
		savedSettings.setString(PlotterSettings.PEN_DOWN_GCODE, "DOWN %4");
		savedSettings.setString(PlotterSettings.FIND_HOME_GCODE, "G28 Z");
		savedSettings.save();

		PlotterSettings loadedSettings = new PlotterSettings();
		PlotterProfile profile = loadedSettings.getPlotterProfile();
		loadedSettings.load(ROBOT_TEST_UID);

		Assertions.assertEquals("UP 90.0", profile.getPenUpString());
		Assertions.assertEquals("DOWN 25.0", profile.getPenDownString());
		Assertions.assertEquals("G28 Z", profile.getFindHomeString());
	}

	@AfterEach
	public void clean() {
		Preferences topLevelMachinesPreferenceNode = PreferencesHelper
				.getPreferenceNode(PreferencesHelper.MakelangeloPreferenceKey.MACHINES);
		Preferences uniqueMachinePreferencesNode = topLevelMachinesPreferenceNode.node(ROBOT_TEST_UID);
		if (uniqueMachinePreferencesNode != null) {
			try {
				uniqueMachinePreferencesNode.removeNode();
			} catch (BackingStoreException ignored) {}
		}
	}
}