package com.marginallyclever.makelangelo.plotter.plottersettings;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.vecmath.Point2d;
import java.util.List;

public class PositionDependentMotionTest {
	@Test
	public void bilinearlyInterpolatesSpeedAndAccelerationAcrossWorkspace() {
		PlotterSettings settings = new PlotterSettings();
		settings.setDouble(PlotterSettings.LIMIT_LEFT, -100);
		settings.setDouble(PlotterSettings.LIMIT_RIGHT, 100);
		settings.setDouble(PlotterSettings.LIMIT_BOTTOM, -100);
		settings.setDouble(PlotterSettings.LIMIT_TOP, 100);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES,
				new double[]{40, 60, 80, 60, 80, 100, 80, 100, 120});
		settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES,
				new double[]{100, 100, 100, 100, 50, 100, 100, 100, 100});

		PositionDependentMotion motion = new PositionDependentMotion(settings);

		Assertions.assertEquals(40, motion.getSpeedPercentAt(new Point2d(-100, 100)));
		Assertions.assertEquals(60, motion.getSpeedPercentAt(new Point2d(-50, 50)));
		Assertions.assertEquals(80, motion.getSpeedPercentAt(new Point2d(0, 0)));
		Assertions.assertEquals(50, motion.getAccelerationPercentAt(new Point2d(0, 0)));
		Assertions.assertEquals(40, motion.getSpeedPercentAt(new Point2d(-150, 150)));
	}

	@Test
	public void segmentsLongMovesAndUsesConservativeSampledLimits() {
		PlotterSettings settings = new PlotterSettings();
		settings.setDouble(PlotterSettings.MAX_ACCELERATION, 2000);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		double[] percentages = new double[PositionDependentMotion.GRID_POINT_COUNT];
		java.util.Arrays.fill(percentages, 50);
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, percentages);
		settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, percentages);

		List<PositionDependentMotion.MotionSegment> segments = new PositionDependentMotion(settings)
				.segmentMove(new Point2d(-100, 0), new Point2d(100, 0), 5400);

		Assertions.assertEquals(8, segments.size());
		for (var segment : segments) {
			Assertions.assertTrue(segment.start().distance(segment.end()) <= PositionDependentMotion.MAX_SEGMENT_LENGTH_MM);
			Assertions.assertEquals(2700, segment.feedRateMmPerMinute());
			Assertions.assertEquals(1000, segment.accelerationMmPerSecondSquared());
		}
		Assertions.assertEquals(new Point2d(100, 0), segments.getLast().end());
	}

	@Test
	public void disabledMapIsIgnoredAndInvalidPercentagesAreClamped() {
		PlotterSettings settings = new PlotterSettings();
		settings.setDouble(PlotterSettings.MAX_ACCELERATION, 2000);
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES,
				new double[]{0, 400, Double.NaN, 400, 400, 400, 400, 400, 400});
		PositionDependentMotion motion = new PositionDependentMotion(settings);

		Assertions.assertEquals(1, motion.segmentMove(new Point2d(0, 0), new Point2d(200, 0), 5400).size());
		Assertions.assertEquals(5400, motion.segmentMove(new Point2d(0, 0), new Point2d(200, 0), 5400).getFirst().feedRateMmPerMinute());

		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		Assertions.assertEquals(1, motion.getSpeedPercentAt(new Point2d(-325, 500)));
		Assertions.assertEquals(200, motion.getSpeedPercentAt(new Point2d(0, 500)));
	}
}