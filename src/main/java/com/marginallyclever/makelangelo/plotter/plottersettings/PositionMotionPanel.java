package com.marginallyclever.makelangelo.plotter.plottersettings;

import com.marginallyclever.donatello.select.SelectBoolean;
import com.marginallyclever.donatello.select.SelectDouble;
import com.marginallyclever.donatello.select.SelectPanel;
import com.marginallyclever.donatello.select.SelectReadOnlyText;
import com.marginallyclever.makelangelo.Translator;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.Objects;

/**
 * Controls position-dependent speed and acceleration across a numbered workspace grid.
 */
public class PositionMotionPanel extends JPanel {
	private final SelectBoolean enabled;
	private final SelectDouble[] speedPercentages = new SelectDouble[PositionDependentMotion.GRID_POINT_COUNT];
	private final SelectDouble[] accelerationPercentages = new SelectDouble[PositionDependentMotion.GRID_POINT_COUNT];
	private final Runnable changeListener;
	private final NumberedGridDiagram diagram;
	private final JPanel pointTable;
	private boolean speedColumnFocused = true;

	public PositionMotionPanel(PlotterSettings settings, Runnable changeListener) {
		super(new BorderLayout(8, 8));
		Objects.requireNonNull(settings);
		this.changeListener = Objects.requireNonNull(changeListener);
		setName("PositionMotionPanel");
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		enabled = new SelectBoolean("positionMotionEnabled",
				Translator.get("PlotterSettingsPanel.PositionMotionEnabled"),
				settings.getBoolean(PlotterSettings.POSITION_MOTION_ENABLED));
		enabled.addSelectListener(event -> this.changeListener.run());

		SelectPanel instructions = new SelectPanel();
		instructions.add(enabled);
		instructions.add(new SelectReadOnlyText("positionMotionHelp",
				Translator.get("PlotterSettingsPanel.PositionMotionHelp")));
		add(instructions, BorderLayout.NORTH);

		double[] speedValues = PositionDependentMotion.getPercentages(settings,
				PlotterSettings.POSITION_SPEED_PERCENTAGES, PositionDependentMotion.MAX_SPEED_PERCENT);
		double[] accelerationValues = PositionDependentMotion.getPercentages(settings,
				PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, PositionDependentMotion.MAX_ACCELERATION_PERCENT);
		diagram = new NumberedGridDiagram(this);
		diagram.setName("positionMotionDiagram");
		pointTable = buildPointTable(speedValues, accelerationValues);

		JPanel content = new JPanel(new GridLayout(1, 2, 12, 0));
		content.setName("positionMotionContent");
		content.add(diagram);
		content.add(pointTable);
		add(content, BorderLayout.CENTER);
	}

	private JPanel buildPointTable(double[] speedValues, double[] accelerationValues) {
		JPanel table = new JPanel(new GridLayout(PositionDependentMotion.GRID_POINT_COUNT + 1, 3, 6, 3));
		table.setName("positionMotionTable");
		table.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		table.add(createColumnHeading("PlotterSettingsPanel.PositionMotion.Point"));
		table.add(createColumnHeading("PlotterSettingsPanel.PositionMotion.Speed"));
		table.add(createColumnHeading("PlotterSettingsPanel.PositionMotion.Acceleration"));

		for (int i = 0; i < PositionDependentMotion.GRID_POINT_COUNT; ++i) {
			JLabel pointNumber = new JLabel(Integer.toString(i + 1), SwingConstants.CENTER);
			pointNumber.setName("positionMotionPoint" + (i + 1));
			table.add(pointNumber);

			speedPercentages[i] = new SelectDouble("positionSpeed" + i, "", speedValues[i]);
			speedPercentages[i].setName("positionSpeed" + i);
			speedPercentages[i].addSelectListener(event -> onPercentageChanged());
			SelectPanel speedCell = new SelectPanel();
			speedCell.add(speedPercentages[i]);
			addFocusListenerToTextComponents(speedCell, true);
			table.add(speedCell);

			accelerationPercentages[i] = new SelectDouble("positionAcceleration" + i, "", accelerationValues[i]);
			accelerationPercentages[i].setName("positionAcceleration" + i);
			accelerationPercentages[i].addSelectListener(event -> onPercentageChanged());
			SelectPanel accelerationCell = new SelectPanel();
			accelerationCell.add(accelerationPercentages[i]);
			addFocusListenerToTextComponents(accelerationCell, false);
			table.add(accelerationCell);
		}
		return table;
	}

	private void onPercentageChanged() {
		diagram.repaint();
		changeListener.run();
	}

	private void addFocusListenerToTextComponents(Component component, boolean speedColumn) {
		if (component instanceof JTextComponent textComponent) {
			textComponent.addFocusListener(new FocusAdapter() {
				@Override
				public void focusGained(FocusEvent event) {
					speedColumnFocused = speedColumn;
					diagram.repaint();
				}
			});
		}
		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				addFocusListenerToTextComponents(child, speedColumn);
			}
		}
	}

	private JLabel createColumnHeading(String translationKey) {
		JLabel heading = new JLabel(Translator.get(translationKey), SwingConstants.CENTER);
		heading.setFont(heading.getFont().deriveFont(Font.BOLD));
		return heading;
	}

	/** Copies the current controls into the given settings object. */
	public void saveSettings(PlotterSettings settings) {
		Objects.requireNonNull(settings);
		settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, enabled.isSelected());
		double[] speedValues = new double[PositionDependentMotion.GRID_POINT_COUNT];
		double[] accelerationValues = new double[PositionDependentMotion.GRID_POINT_COUNT];
		for (int i = 0; i < PositionDependentMotion.GRID_POINT_COUNT; ++i) {
			speedValues[i] = PositionDependentMotion.sanitizePercent(
					speedPercentages[i].getValue(), PositionDependentMotion.MAX_SPEED_PERCENT);
			accelerationValues[i] = PositionDependentMotion.sanitizePercent(
					accelerationPercentages[i].getValue(), PositionDependentMotion.MAX_ACCELERATION_PERCENT);
		}
		settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, speedValues);
		settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, accelerationValues);
	}

	SelectBoolean getEnabledControl() {
		return enabled;
	}

	SelectDouble getSpeedControl(int index) {
		return speedPercentages[index];
	}

	SelectDouble getAccelerationControl(int index) {
		return accelerationPercentages[index];
	}

	JComponent getDiagram() {
		return diagram;
	}

	JPanel getPointTable() {
		return pointTable;
	}

	private static final class NumberedGridDiagram extends JPanel {
		private static final int GRID_SIZE = PositionDependentMotion.GRID_SIZE;
		private static final int DOT_RADIUS = 12;
		private final PositionMotionPanel owner;

		private NumberedGridDiagram(PositionMotionPanel owner) {
			this.owner = owner;
			setPreferredSize(new Dimension(180, 240));
			setMinimumSize(new Dimension(120, 160));
			setOpaque(true);
			setBackground(UIManager.getColor("Panel.background"));
			setForeground(UIManager.getColor("Panel.foreground"));
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			super.paintComponent(graphics);
			Graphics2D g = (Graphics2D) graphics.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				int availableWidth = Math.max(1, getWidth() - 36);
				int availableHeight = Math.max(1, getHeight() - 36);
				double aspect = 0.72;
				int rectangleWidth = Math.min(availableWidth, (int) (availableHeight * aspect));
				int rectangleHeight = (int) (rectangleWidth / aspect);
				int left = (getWidth() - rectangleWidth) / 2;
				int top = (getHeight() - rectangleHeight) / 2;

				double[] percentages = owner.getFocusedPercentages();
				double minimum = percentages[0];
				double maximum = percentages[0];
				for (double percentage : percentages) {
					minimum = Math.min(minimum, percentage);
					maximum = Math.max(maximum, percentage);
				}
				for (int y = top; y <= top + rectangleHeight; ++y) {
					double gridY = (y - top) * (GRID_SIZE - 1.0) / rectangleHeight;
					for (int x = left; x <= left + rectangleWidth; ++x) {
						double gridX = (x - left) * (GRID_SIZE - 1.0) / rectangleWidth;
						double percentage = interpolate(percentages, gridX, gridY);
						g.setColor(colorForPercentage(percentage, minimum, maximum));
						g.fillRect(x, y, 1, 1);
					}
				}
				g.setColor(getForeground());
				g.setStroke(new BasicStroke(2.0f));
				g.drawRect(left, top, rectangleWidth, rectangleHeight);
				g.setStroke(new BasicStroke(1.0f));
				for (int i = 1; i < GRID_SIZE - 1; ++i) {
					int x = left + rectangleWidth * i / (GRID_SIZE - 1);
					int y = top + rectangleHeight * i / (GRID_SIZE - 1);
					g.drawLine(x, top, x, top + rectangleHeight);
					g.drawLine(left, y, left + rectangleWidth, y);
				}

				FontMetrics metrics = g.getFontMetrics();
				for (int row = 0; row < GRID_SIZE; ++row) {
					for (int column = 0; column < GRID_SIZE; ++column) {
						int x = left + rectangleWidth * column / (GRID_SIZE - 1);
						int y = top + rectangleHeight * row / (GRID_SIZE - 1);
						int number = row * GRID_SIZE + column + 1;
						g.setColor(new Color(45, 115, 175));
						g.fillOval(x - DOT_RADIUS, y - DOT_RADIUS, DOT_RADIUS * 2, DOT_RADIUS * 2);
						g.setColor(Color.WHITE);
						String label = Integer.toString(number);
						int textX = x - metrics.stringWidth(label) / 2;
						int textY = y + (metrics.getAscent() - metrics.getDescent()) / 2;
						g.drawString(label, textX, textY);
					}
				}
			} finally {
				g.dispose();
			}
		}

		private static double interpolate(double[] values, double columnPosition, double rowPosition) {
			int leftColumn = Math.min(GRID_SIZE - 2, (int) Math.floor(columnPosition));
			int topRow = Math.min(GRID_SIZE - 2, (int) Math.floor(rowPosition));
			double xBlend = columnPosition - leftColumn;
			double yBlend = rowPosition - topRow;
			double top = lerp(values[topRow * GRID_SIZE + leftColumn],
					values[topRow * GRID_SIZE + leftColumn + 1], xBlend);
			double bottom = lerp(values[(topRow + 1) * GRID_SIZE + leftColumn],
					values[(topRow + 1) * GRID_SIZE + leftColumn + 1], xBlend);
			return lerp(top, bottom, yBlend);
		}

		private static Color colorForPercentage(double value, double minimum, double maximum) {
			double blend = maximum == minimum ? 0.5 : (value - minimum) / (maximum - minimum);
			blend = Math.clamp(blend, 0.0, 1.0);
			return new Color((int) Math.round(255 * (1.0 - blend)), (int) Math.round(255 * blend), 0);
		}

		private static double lerp(double a, double b, double blend) {
			return a + (b - a) * blend;
		}
	}

	private double[] getFocusedPercentages() {
		SelectDouble[] controls = speedColumnFocused ? speedPercentages : accelerationPercentages;
		double maximum = speedColumnFocused ? PositionDependentMotion.MAX_SPEED_PERCENT
				: PositionDependentMotion.MAX_ACCELERATION_PERCENT;
		double[] values = new double[PositionDependentMotion.GRID_POINT_COUNT];
		for (int i = 0; i < values.length; ++i) {
			values[i] = PositionDependentMotion.sanitizePercent(controls[i].getValue(), maximum);
		}
		return values;
	}
}