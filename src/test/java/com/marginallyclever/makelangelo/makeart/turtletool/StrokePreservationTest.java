package com.marginallyclever.makelangelo.makeart.turtletool;

import com.marginallyclever.makelangelo.makeart.TransformedImage;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Tools that build a new {@link Turtle} must keep the color and diameter of every layer in the source.
 */
public class StrokePreservationTest {
    private record Stroke(Color color, double diameter) {}

    private static final List<Stroke> STROKES = List.of(
            new Stroke(Color.RED, 0.5),
            new Stroke(Color.BLUE, 2.0),
            // same color as the first layer, different diameter.
            new Stroke(Color.RED, 3.0));

    /**
     * @return three horizontal lines, one per stroke.  Each has a redundant point in the middle.
     */
    private static Turtle createDrawing() {
        Turtle turtle = new Turtle();
        double y = -20;
        for (Stroke s : STROKES) {
            turtle.setStroke(s.color, s.diameter);
            turtle.jumpTo(-20, y);
            turtle.moveTo(0, y);
            turtle.moveTo(20, y);
            y += 20;
        }
        return turtle;
    }

    private static TransformedImage createBlackImage() {
        return new TransformedImage(new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB));
    }

    private static void assertStrokesKept(Turtle result) {
        // no layer may be empty, or getFirstColor() and friends would report a stroke that is never drawn.
        var actual = result.getLayers().stream()
                .map(layer -> new Stroke(layer.getColor(), layer.getDiameter()))
                .toList();
        Assertions.assertEquals(STROKES, actual);

        // each layer must still hold its own line.
        double y = -20;
        for (var layer : result.getLayers()) {
            Assertions.assertFalse(layer.hasNoPoints());
            for (var p : layer.getAllPoints()) {
                Assertions.assertEquals(y, p.y, 5.0);
            }
            y += 20;
        }
    }

    @Test
    public void spiral() {
        assertStrokesKept(new SpiralByIntensity(createBlackImage(), 2, 0.5).turtleToSpiral(createDrawing()));
    }

    @Test
    public void wave() {
        assertStrokesKept(new WaveByIntensity(createBlackImage(), 2, 0.5, 1).turtleToWave(createDrawing()));
    }

    @Test
    public void thicken() {
        assertStrokesKept(new ThickenLinesByIntensity().execute(createDrawing(), createBlackImage(), 1.0, 3.0, 0.8));
    }

    @Test
    public void mask() {
        assertStrokesKept(new MaskLineByImageIntensity().run(createDrawing(), createBlackImage(), 128, 0, 1234));
    }

    @Test
    public void simplify() {
        Turtle before = createDrawing();
        Turtle after = new SimplifyTurtleAction().run(before);
        assertStrokesKept(after);
        // the redundant point in each line is gone and nothing is drawn twice.
        Assertions.assertEquals(6, after.countPoints());
        Assertions.assertEquals(before.getDrawDistance(), after.getDrawDistance(), 1e-6);
    }

    @Test
    public void reorder() {
        assertStrokesKept(new ReorderHelper().splitAndReorderTurtle(createDrawing()));
    }

    @Test
    public void infill() {
        Turtle turtle = new Turtle();
        double y = -20;
        for (Stroke s : STROKES) {
            turtle.setStroke(s.color, s.diameter);
            turtle.jumpTo(-20, y - 4);
            turtle.moveTo(20, y - 4);
            turtle.moveTo(20, y + 4);
            turtle.moveTo(-20, y + 4);
            turtle.moveTo(-20, y - 4);
            y += 20;
        }
        assertStrokesKept(new InfillTurtle().run(turtle));
    }
}
