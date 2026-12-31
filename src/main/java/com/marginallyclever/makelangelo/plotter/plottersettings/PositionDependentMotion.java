package com.marginallyclever.makelangelo.plotter.plottersettings;

import javax.vecmath.Point2d;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Calculates bounded motion segments using speed and acceleration percentages across the machine workspace.
 */
public final class PositionDependentMotion {
	public static final int GRID_SIZE = 3;
	public static final int GRID_POINT_COUNT = GRID_SIZE * GRID_SIZE;
	public static final double MAX_SEGMENT_LENGTH_MM = 25.0;
	public static final double MIN_PERCENT = 1.0;
	public static final double MAX_SPEED_PERCENT = 200.0;
	public static final double MAX_ACCELERATION_PERCENT = 100.0;

	private final PlotterSettings settings;

	public PositionDependentMotion(PlotterSettings settings) {
		this.settings = Objects.requireNonNull(settings);
	}

	public boolean isEnabled() {
		return settings.getBoolean(PlotterSettings.POSITION_MOTION_ENABLED);
	}

	public double getSpeedPercentAt(Point2d position) {
		return getPercentAt(position, PlotterSettings.POSITION_SPEED_PERCENTAGES, MAX_SPEED_PERCENT);
	}

	public double getAccelerationPercentAt(Point2d position) {
		return getPercentAt(position, PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, MAX_ACCELERATION_PERCENT);
	}

	public double getMaximumSpeedPercent() {
		if (!isEnabled()) return 100.0;
		double[] values = getPercentages(PlotterSettings.POSITION_SPEED_PERCENTAGES, MAX_SPEED_PERCENT);
		double maximum = MIN_PERCENT;
		for (double value : values) maximum = Math.max(maximum, value);
		return maximum;
	}

	/**
	 * Splits a move into bounded segments and applies the most conservative sampled limits to each segment.
	 * @param start starting application-space position in mm
	 * @param end ending application-space position in mm
	 * @param baseFeedRateMmPerMinute configured feedrate
	 * @return segments with effective feedrate and acceleration
	 */
	public List<MotionSegment> segmentMove(Point2d start, Point2d end, double baseFeedRateMmPerMinute) {
		Objects.requireNonNull(start);
		Objects.requireNonNull(end);
		if (!Double.isFinite(start.x) || !Double.isFinite(start.y) || !Double.isFinite(end.x) || !Double.isFinite(end.y)) {
			throw new IllegalArgumentException("Motion positions must be finite");
		}
		if (!Double.isFinite(baseFeedRateMmPerMinute) || baseFeedRateMmPerMinute <= 0) {
			throw new IllegalArgumentException("Base feedrate must be finite and positive");
		}

		double dx = end.x - start.x;
		double dy = end.y - start.y;
		double length = Math.hypot(dx, dy);
		if (!Double.isFinite(length)) throw new IllegalArgumentException("Motion distance must be finite");
		int segmentCount = isEnabled() ? Math.max(1, (int)Math.ceil(length / MAX_SEGMENT_LENGTH_MM)) : 1;
		List<MotionSegment> result = new ArrayList<>(segmentCount);
		Point2d segmentStart = new Point2d(start);
		for (int i = 1; i <= segmentCount; ++i) {
			Point2d segmentEnd = new Point2d(
					start.x + dx * i / segmentCount,
					start.y + dy * i / segmentCount);
			double speedPercent = 100.0;
			double accelerationPercent = 100.0;
			if (isEnabled()) {
				Point2d midpoint = new Point2d(
						(segmentStart.x + segmentEnd.x) / 2.0,
						(segmentStart.y + segmentEnd.y) / 2.0);
				speedPercent = Math.min(getSpeedPercentAt(segmentStart), Math.min(getSpeedPercentAt(midpoint), getSpeedPercentAt(segmentEnd)));
				accelerationPercent = Math.min(getAccelerationPercentAt(segmentStart),
						Math.min(getAccelerationPercentAt(midpoint), getAccelerationPercentAt(segmentEnd)));
			}
			result.add(new MotionSegment(
					new Point2d(segmentStart), segmentEnd,
					baseFeedRateMmPerMinute * speedPercent / 100.0,
					settings.getDouble(PlotterSettings.MAX_ACCELERATION) * accelerationPercent / 100.0));
			segmentStart = segmentEnd;
		}
		return result;
	}

	/**
	 * @return sanitized row-major values ordered top-left to bottom-right
	 */
	public static double[] getPercentages(PlotterSettings settings, String key, double maximum) {
		double[] source;
		try {
			source = settings.getDoubleArray(key);
		} catch (RuntimeException e) {
			source = new double[0];
		}
		double[] result = new double[GRID_POINT_COUNT];
		for (int i = 0; i < result.length; ++i) {
			double value = source.length == GRID_POINT_COUNT ? source[i] : 100.0;
			result[i] = sanitizePercent(value, maximum);
		}
		return result;
	}

	private double[] getPercentages(String key, double maximum) {
		return getPercentages(settings, key, maximum);
	}

	private double getPercentAt(Point2d position, String key, double maximum) {
		Objects.requireNonNull(position);
		if (!Double.isFinite(position.x) || !Double.isFinite(position.y)) {
			throw new IllegalArgumentException("Motion position must be finite");
		}
		double[] values = getPercentages(key, maximum);
		double xRange = settings.getDouble(PlotterSettings.LIMIT_RIGHT) - settings.getDouble(PlotterSettings.LIMIT_LEFT);
		double yRange = settings.getDouble(PlotterSettings.LIMIT_TOP) - settings.getDouble(PlotterSettings.LIMIT_BOTTOM);
		double columnPosition = xRange <= 0 ? 1.0 : (position.x - settings.getDouble(PlotterSettings.LIMIT_LEFT)) * 2.0 / xRange;
		double rowPosition = yRange <= 0 ? 1.0 : (settings.getDouble(PlotterSettings.LIMIT_TOP) - position.y) * 2.0 / yRange;
		columnPosition = Math.clamp(columnPosition, 0.0, 2.0);
		rowPosition = Math.clamp(rowPosition, 0.0, 2.0);
		int leftColumn = Math.min(1, (int)Math.floor(columnPosition));
		int topRow = Math.min(1, (int)Math.floor(rowPosition));
		double xBlend = columnPosition - leftColumn;
		double yBlend = rowPosition - topRow;
		double top = lerp(values[topRow * GRID_SIZE + leftColumn], values[topRow * GRID_SIZE + leftColumn + 1], xBlend);
		double bottom = lerp(values[(topRow + 1) * GRID_SIZE + leftColumn], values[(topRow + 1) * GRID_SIZE + leftColumn + 1], xBlend);
		return lerp(top, bottom, yBlend);
	}

	public static double sanitizePercent(double value, double maximum) {
		if (!Double.isFinite(value)) return 100.0;
		return Math.clamp(value, MIN_PERCENT, maximum);
	}

	private static double lerp(double a, double b, double blend) {
		return a + (b - a) * blend;
	}

	public record MotionSegment(Point2d start, Point2d end, double feedRateMmPerMinute, double accelerationMmPerSecondSquared) {}
}