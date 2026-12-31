package com.marginallyclever.makelangelo.plotter.plottersettings;

import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class PositionMotionPanelTest {
	@BeforeAll
	public static void setUp() {
		PreferencesHelper.start();
		Translator.start();
	}

	@Test
	public void laysOutNumberedDiagramAndMotionColumns() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			PositionMotionPanel panel = new PositionMotionPanel(new PlotterSettings(), () -> {});

			Assertions.assertEquals("PositionMotionPanel", panel.getName());
			Assertions.assertEquals("positionMotionDiagram", panel.getDiagram().getName());
			GridLayout layout = (GridLayout) panel.getPointTable().getLayout();
			Assertions.assertEquals(10, layout.getRows());
			Assertions.assertEquals(3, layout.getColumns());

			JPanel table = panel.getPointTable();
			Assertions.assertEquals(Translator.get("PlotterSettingsPanel.PositionMotion.Point"),
					((JLabel) table.getComponent(0)).getText());
			Assertions.assertEquals(Translator.get("PlotterSettingsPanel.PositionMotion.Speed"),
					((JLabel) table.getComponent(1)).getText());
			Assertions.assertEquals(Translator.get("PlotterSettingsPanel.PositionMotion.Acceleration"),
					((JLabel) table.getComponent(2)).getText());
			for (int i = 0; i < PositionDependentMotion.GRID_POINT_COUNT; ++i) {
				JLabel pointNumber = (JLabel) table.getComponent(3 + i * 3);
				Assertions.assertEquals(Integer.toString(i + 1), pointNumber.getText());
			}
		});
	}

	@Test
	public void loadsEditsAndSavesPercentagesInPointOrder() throws Exception {
		AtomicReference<PlotterSettings> settingsReference = new AtomicReference<>();
		AtomicReference<PositionMotionPanel> panelReference = new AtomicReference<>();
		AtomicInteger changes = new AtomicInteger();
		SwingUtilities.invokeAndWait(() -> {
			PlotterSettings settings = new PlotterSettings();
			settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES,
					new double[]{10, 20, 30, 40, 50, 60, 70, 80, 90});
			settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES,
					new double[]{11, 21, 31, 41, 51, 61, 71, 81, 91});
			PositionMotionPanel panel = new PositionMotionPanel(settings, changes::incrementAndGet);

			Assertions.assertEquals(10, panel.getSpeedControl(0).getValue());
			Assertions.assertEquals(90, panel.getSpeedControl(8).getValue());
			Assertions.assertEquals(11, panel.getAccelerationControl(0).getValue());
			Assertions.assertEquals(91, panel.getAccelerationControl(8).getValue());

			panel.getSpeedControl(0).setValue(250);
			panel.getAccelerationControl(8).setValue(0);
			panel.getEnabledControl().setSelected(true);
			settingsReference.set(settings);
			panelReference.set(panel);
		});

		// SelectDouble validates text edits asynchronously on the Swing event thread.
		Thread.sleep(200);
		SwingUtilities.invokeAndWait(() -> {
			panelReference.get().saveSettings(settingsReference.get());

			Assertions.assertTrue(changes.get() > 0);
			Assertions.assertTrue(settingsReference.get().getBoolean(PlotterSettings.POSITION_MOTION_ENABLED));
			Assertions.assertEquals(200, settingsReference.get().getDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES)[0]);
			Assertions.assertEquals(90, settingsReference.get().getDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES)[8]);
			Assertions.assertEquals(1,
					settingsReference.get().getDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES)[8]);
		});
	}

	@Test
	public void gradientTracksFocusedColumnAndLiveEdits() throws Exception {
		AtomicReference<PositionMotionPanel> panelReference = new AtomicReference<>();
		AtomicReference<Color> originalTopLeft = new AtomicReference<>();
		AtomicReference<Color> originalCenter = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			PlotterSettings settings = new PlotterSettings();
			double[] speed = {10, 10, 10, 10, 200, 10, 10, 10, 10};
			double[] acceleration = {100, 100, 100, 100, 1, 100, 100, 100, 100};
			settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, speed);
			settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, acceleration);
			PositionMotionPanel panel = new PositionMotionPanel(settings, () -> {});
			panelReference.set(panel);

			Color topLeft = sampleNearGridPoint(panel, 0);
			Color center = sampleNearGridPoint(panel, 4);
			originalTopLeft.set(topLeft);
			originalCenter.set(center);
			Assertions.assertTrue(topLeft.getRed() > topLeft.getGreen());
			Assertions.assertTrue(center.getGreen() > center.getRed());

			JTextComponent accelerationField = findTextComponent(panel.getPointTable().getComponent(5));
			Assertions.assertNotNull(accelerationField);
			FocusEvent focusEvent = new FocusEvent(accelerationField, FocusEvent.FOCUS_GAINED);
			for (FocusListener listener : accelerationField.getFocusListeners()) {
				listener.focusGained(focusEvent);
			}
			Color accelerationTopLeft = sampleNearGridPoint(panel, 0);
			Color accelerationCenter = sampleNearGridPoint(panel, 4);
			Assertions.assertTrue(accelerationTopLeft.getGreen() > accelerationTopLeft.getRed());
			Assertions.assertTrue(accelerationCenter.getRed() > accelerationCenter.getGreen());

			JTextComponent speedField = findTextComponent(panel.getPointTable().getComponent(4));
			Assertions.assertNotNull(speedField);
			FocusEvent speedFocusEvent = new FocusEvent(speedField, FocusEvent.FOCUS_GAINED);
			for (FocusListener listener : speedField.getFocusListeners()) {
				listener.focusGained(speedFocusEvent);
			}
			panel.getSpeedControl(0).setValue(200);
		});

		// SelectDouble validates text edits asynchronously on the Swing event thread.
		Thread.sleep(200);
		SwingUtilities.invokeAndWait(() -> {
			Color updatedTopLeft = sampleNearGridPoint(panelReference.get(), 0);
			Assertions.assertNotEquals(originalTopLeft.get(), updatedTopLeft);
			Assertions.assertEquals(originalCenter.get(), sampleNearGridPoint(panelReference.get(), 4));
		});
	}

	@Test
	public void clippedRepaintsClearBackgroundAfterSpeedAndAccelerationEdits() throws Exception {
		AtomicReference<PositionMotionPanel> panelReference = new AtomicReference<>();
		AtomicReference<BufferedImage> repaintBufferReference = new AtomicReference<>();
		AtomicReference<Rectangle> clipReference = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			PositionMotionPanel panel = new PositionMotionPanel(new PlotterSettings(), () -> {});
			JComponent diagram = panel.getDiagram();
			diagram.setSize(180, 240);
			BufferedImage repaintBuffer = new BufferedImage(diagram.getWidth(), diagram.getHeight(),
					BufferedImage.TYPE_INT_RGB);
			Graphics2D graphics = repaintBuffer.createGraphics();
			graphics.setColor(Color.MAGENTA);
			graphics.fillRect(0, 0, repaintBuffer.getWidth(), repaintBuffer.getHeight());
			graphics.dispose();
			paintDiagram(diagram, repaintBuffer, null);
			panel.getSpeedControl(0).setValue(200);

			panelReference.set(panel);
			repaintBufferReference.set(repaintBuffer);
			clipReference.set(new Rectangle(4, 6, 32, 32));
		});

		// SelectDouble validates text edits asynchronously on the Swing event thread.
		Thread.sleep(200);
		SwingUtilities.invokeAndWait(() -> {
			PositionMotionPanel panel = panelReference.get();
			assertRepaintMatchesCleanRender(panel.getDiagram(), repaintBufferReference.get(), clipReference.get());

			JTextComponent accelerationField = findTextComponent(panel.getPointTable().getComponent(5));
			Assertions.assertNotNull(accelerationField);
			FocusEvent focusEvent = new FocusEvent(accelerationField, FocusEvent.FOCUS_GAINED);
			for (FocusListener listener : accelerationField.getFocusListeners()) {
				listener.focusGained(focusEvent);
			}
			panel.getAccelerationControl(0).setValue(1);
		});

		Thread.sleep(200);
		SwingUtilities.invokeAndWait(() -> {
			PositionMotionPanel panel = panelReference.get();
			assertRepaintMatchesCleanRender(panel.getDiagram(), repaintBufferReference.get(), clipReference.get());
		});
	}

	@Test
	public void equalValuesRenderAsYellow() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			PositionMotionPanel panel = new PositionMotionPanel(new PlotterSettings(), () -> {});
			Color color = sampleNearGridPoint(panel, 0);
			Assertions.assertEquals(color.getRed(), color.getGreen());
			Assertions.assertEquals(0, color.getBlue());
		});
	}

	private void assertRepaintMatchesCleanRender(JComponent diagram, BufferedImage repaintBuffer, Rectangle clip) {
		paintDiagram(diagram, repaintBuffer, clip);

		BufferedImage cleanRender = new BufferedImage(diagram.getWidth(), diagram.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = cleanRender.createGraphics();
		graphics.setColor(diagram.getBackground());
		graphics.fillRect(0, 0, cleanRender.getWidth(), cleanRender.getHeight());
		graphics.dispose();
		paintDiagram(diagram, cleanRender, null);

		for (int y = clip.y; y < clip.y + clip.height; ++y) {
			for (int x = clip.x; x < clip.x + clip.width; ++x) {
				Assertions.assertEquals(cleanRender.getRGB(x, y), repaintBuffer.getRGB(x, y),
						"Clipped repaint differs from clean render at (" + x + ", " + y + ")");
			}
		}
	}

	private void paintDiagram(JComponent diagram, BufferedImage image, Rectangle clip) {
		Graphics2D graphics = image.createGraphics();
		if (clip != null) {
			graphics.setClip(clip);
		}
		diagram.paint(graphics);
		graphics.dispose();
	}

	private Color sampleNearGridPoint(PositionMotionPanel panel, int point) {
		JComponent diagram = panel.getDiagram();
		diagram.setSize(180, 240);
		BufferedImage image = new BufferedImage(diagram.getWidth(), diagram.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D graphics = image.createGraphics();
		diagram.paint(graphics);
		graphics.dispose();

		int rectangleWidth = 144;
		int rectangleHeight = 200;
		int left = (diagram.getWidth() - rectangleWidth) / 2;
		int top = (diagram.getHeight() - rectangleHeight) / 2;
		int row = point / PositionDependentMotion.GRID_SIZE;
		int column = point % PositionDependentMotion.GRID_SIZE;
		int x = left + rectangleWidth * column / (PositionDependentMotion.GRID_SIZE - 1);
		int y = top + rectangleHeight * row / (PositionDependentMotion.GRID_SIZE - 1);
		x += column == PositionDependentMotion.GRID_SIZE - 1 ? -13 : 13;
		y += row == PositionDependentMotion.GRID_SIZE - 1 ? -13 : 13;
		return new Color(image.getRGB(x, y));
	}

	private JTextComponent findTextComponent(Component component) {
		if (component instanceof JTextComponent textComponent) return textComponent;
		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				JTextComponent found = findTextComponent(child);
				if (found != null) return found;
			}
		}
		return null;
	}
}