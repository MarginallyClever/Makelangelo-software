package com.marginallyclever.makelangelo.plotter.marlinsimulation;

import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class MarlinSimulationTest {
	@BeforeAll
	public static void setUp() {
		PreferencesHelper.start();
	}

	@Test
	public void positionMotionMapChangesEstimatedTimeAndUsesActivePaperOrigin() {
		PlotterSettings settings = new PlotterSettings();
		settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL, 5400);
		settings.setDouble(PlotterSettings.FEED_RATE_DRAW, 5400);
		settings.setDouble(PlotterSettings.MAX_ACCELERATION, 2000);
		settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 4);
		Paper paper = new Paper();
		paper.setPaperSize(200, 200, 30, 20);
		Turtle turtle = new Turtle();
		turtle.jumpTo(100, 0);
		turtle.moveTo(200, 0);

		double centerOriginTime = new MarlinSimulation(settings, paper).getTimeEstimate(turtle);
		settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 0);
		double cornerOriginTime = new MarlinSimulation(settings, paper).getTimeEstimate(turtle);
		Assertions.assertTrue(cornerOriginTime > centerOriginTime);

		settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 4);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		double[] percentages = new double[9];
		java.util.Arrays.fill(percentages, 50);
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, percentages);
		settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, percentages);
		double reducedMotionTime = new MarlinSimulation(settings, paper).getTimeEstimate(turtle);

		Assertions.assertTrue(Double.isFinite(centerOriginTime));
		Assertions.assertTrue(Double.isFinite(cornerOriginTime));
		Assertions.assertTrue(reducedMotionTime > centerOriginTime);
	}
}