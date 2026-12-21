package com.marginallyclever.makelangelo.turtle.turtlerenderer;

import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.vecmath.Point2d;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Arrays;

public class MarlinSimulationVisualizerTest {
	private static final int IMAGE_CENTER = 256;
	private static final int IMAGE_SIZE = IMAGE_CENTER * 2;

	@BeforeAll
	public static void setUp() {
		PreferencesHelper.start();
	}

	@Test
	public void positionSpeedMapMakesSlowCornerDarkerThanCenter() {
		PlotterSettings settings = createSettings();
		settings.setDouble(PlotterSettings.LIMIT_LEFT, -100);
		settings.setDouble(PlotterSettings.LIMIT_RIGHT, 100);
		settings.setDouble(PlotterSettings.LIMIT_BOTTOM, -100);
		settings.setDouble(PlotterSettings.LIMIT_TOP, 100);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		double[] speedPercentages = new double[9];
		Arrays.fill(speedPercentages, 100);
		speedPercentages[6] = 25;
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, speedPercentages);

		BufferedImage image = render(settings, new Paper(), new Point2d(0, 0), new Point2d(-90, -90));

		int centerBrightness = brightnessAt(image, -10, -10);
		int cornerBrightness = brightnessAt(image, -80, -80);
		Assertions.assertTrue(centerBrightness > cornerBrightness * 1.2,
				"Expected the slower corner to be darker; center=" + centerBrightness + ", corner=" + cornerBrightness);
	}

	@Test
	public void speedsAboveConfiguredFeedRateUseTheMapMaximumAsBrightnessScale() {
		PlotterSettings settings = createSettings();
		settings.setDouble(PlotterSettings.LIMIT_LEFT, -100);
		settings.setDouble(PlotterSettings.LIMIT_RIGHT, 100);
		settings.setDouble(PlotterSettings.LIMIT_BOTTOM, -100);
		settings.setDouble(PlotterSettings.LIMIT_TOP, 100);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		double[] speedPercentages = new double[9];
		Arrays.fill(speedPercentages, 200);
		speedPercentages[4] = 150;
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, speedPercentages);

		BufferedImage image = render(settings, new Paper(), new Point2d(0, 0), new Point2d(100, 0));

		int lowerSpeedBrightness = brightnessAt(image, 10, 0);
		int higherSpeedBrightness = brightnessAt(image, 90, 0);
		Assertions.assertTrue(higherSpeedBrightness > lowerSpeedBrightness * 1.1,
				"Expected 200% motion to remain brighter than 150% motion; lower=" + lowerSpeedBrightness + ", higher=" + higherSpeedBrightness);
	}

	@Test
	public void lowAccelerationMakesTheSimulatedMotionDarker() {
		PlotterSettings fullAcceleration = createSettings();
		PlotterSettings lowAcceleration = createSettings();
		for (PlotterSettings settings : new PlotterSettings[]{fullAcceleration, lowAcceleration}) {
			settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
		}
		double[] full = new double[9];
		Arrays.fill(full, 100);
		double[] low = new double[9];
		Arrays.fill(low, 1);
		fullAcceleration.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, full);
		lowAcceleration.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, low);

		BufferedImage fastImage = render(fullAcceleration, new Paper(), new Point2d(0, 0), new Point2d(100, 0));
		BufferedImage slowImage = render(lowAcceleration, new Paper(), new Point2d(0, 0), new Point2d(100, 0));

		int fastBrightness = brightnessAt(fastImage, 50, 0);
		int slowBrightness = brightnessAt(slowImage, 50, 0);
		Assertions.assertTrue(fastBrightness > slowBrightness * 1.2,
				"Expected lower acceleration to darken the simulated motion; full=" + fastBrightness + ", low=" + slowBrightness);
	}

	@Test
	public void speedColorsInterpolateAlongAnAcceleratingMove() {
		PlotterSettings settings = createSettings();
		settings.setDouble(PlotterSettings.MAX_ACCELERATION, 30);
		BufferedImage image = render(settings, new Paper(), new Point2d(0, 0), new Point2d(200, 0));

		int startBrightness = brightnessAt(image, 10, 0);
		int middleBrightness = brightnessAt(image, 100, 0);
		int endBrightness = brightnessAt(image, 190, 0);
		Assertions.assertTrue(middleBrightness > startBrightness,
				"Expected acceleration to brighten the middle of the move; start=" + startBrightness + ", middle=" + middleBrightness);
		Assertions.assertTrue(middleBrightness > endBrightness,
				"Expected deceleration to darken the end of the move; middle=" + middleBrightness + ", end=" + endBrightness);
	}

	@Test
	public void disabledPositionMapDoesNotAffectSpeedColors() {
		PlotterSettings baseline = createSettings();
		PlotterSettings ignoredMap = createSettings();
		double[] speedPercentages = new double[9];
		double[] accelerationPercentages = new double[9];
		Arrays.fill(speedPercentages, 1);
		Arrays.fill(accelerationPercentages, 1);
		ignoredMap.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, speedPercentages);
		ignoredMap.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, accelerationPercentages);

		BufferedImage expected = render(baseline, new Paper(), new Point2d(0, 0), new Point2d(100, 0));
		BufferedImage actual = render(ignoredMap, new Paper(), new Point2d(0, 0), new Point2d(100, 0));
		Assertions.assertArrayEquals(expected.getRGB(0, 0, IMAGE_SIZE, IMAGE_SIZE, null, 0, IMAGE_SIZE),
				actual.getRGB(0, 0, IMAGE_SIZE, IMAGE_SIZE, null, 0, IMAGE_SIZE));
	}

	@Test
	public void simulationUsesTheActivePaperOriginForTravel() {
		PlotterSettings settings = createSettings();
		settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 0);
		Paper paper = new Paper();
		paper.setPaperSize(100, 100, 0, 0);

		BufferedImage image = render(settings, paper, new Point2d(50, 50), new Point2d(100, 50));

		Assertions.assertTrue(brightnessAt(image, 0, 50) > 0,
				"Expected the paper's top-left origin to produce a travel segment through (0, 50)");
	}

	private PlotterSettings createSettings() {
		PlotterSettings settings = new PlotterSettings();
		settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL, 5400);
		settings.setDouble(PlotterSettings.FEED_RATE_DRAW, 5400);
		settings.setDouble(PlotterSettings.MAX_ACCELERATION, 3000);
		return settings;
	}

	private BufferedImage render(PlotterSettings settings, Paper paper, Point2d start, Point2d end) {
		BufferedImage image = new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
		graphics.translate(IMAGE_CENTER, IMAGE_CENTER);
		graphics.scale(1, -1);

		MarlinSimulationVisualizer visualizer = new MarlinSimulationVisualizer();
		visualizer.setSettings(settings);
		visualizer.setPaper(paper);
		visualizer.start(graphics);
		visualizer.travel(new Point2d(0, 0), start);
		visualizer.draw(start, end);
		visualizer.end();
		graphics.dispose();
		return image;
	}

	private int brightnessAt(BufferedImage image, double x, double y) {
		int centerX = IMAGE_CENTER + (int)Math.round(x);
		int centerY = IMAGE_CENTER - (int)Math.round(y);
		int maximum = 0;
		for (int dy = -2; dy <= 2; ++dy) {
			for (int dx = -2; dx <= 2; ++dx) {
				int color = image.getRGB(centerX + dx, centerY + dy);
				if ((color >>> 24) == 0) continue;
				int brightness = ((color >> 16) & 0xff) + ((color >> 8) & 0xff) + (color & 0xff);
				maximum = Math.max(maximum, brightness);
			}
		}
		return maximum;
	}
}