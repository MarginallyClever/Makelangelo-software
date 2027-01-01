package com.marginallyclever.makelangelo.makeart.turtletool;

import com.marginallyclever.makelangelo.turtle.StrokeLayer;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.vecmath.Point2d;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.util.List;

public class TestCropTurtle {
    private Turtle testCropAB(double x0,double y0,double x1,double y1) {
        Rectangle2D.Double rectangle = new Rectangle2D.Double(0, 0, 100, 100);

        Turtle turtle = new Turtle();
        turtle.penUp();
        turtle.moveTo(x0, y0);
        turtle.penDown();
        turtle.moveTo(x1, y1);

        CropTurtle.run(turtle, rectangle);
        return turtle;
    }

    @Test
    public void testCropEntireTurtle() {
        Turtle turtle = testCropAB(200,200,200,0);
        Assertions.assertEquals("[]",turtle.generateHistory());
    }

    @Test
    public void testCropVertical1() {
        Turtle turtle = testCropAB(50,-50,50,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y0.000, DRAW_LINE X50.000 Y50.000]",turtle.generateHistory());
    }

    @Test
    public void testCropVertical2() {
        Turtle turtle = testCropAB(50,150,50,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y100.000, DRAW_LINE X50.000 Y50.000]",turtle.generateHistory());
    }

    @Test
    public void testCropVertical3() {
        Turtle turtle = testCropAB(50,50,50,150);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y50.000, DRAW_LINE X50.000 Y100.000]",turtle.generateHistory());
    }

    @Test
    public void testCropVertical4() {
        Turtle turtle = testCropAB(50,50,50,-50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y50.000, DRAW_LINE X50.000 Y0.000]",turtle.generateHistory());
    }

    @Test
    public void testCropHorizontal1() {
        Turtle turtle = testCropAB(-50,50,50,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y50.000, DRAW_LINE X50.000 Y50.000]",turtle.generateHistory());
    }

    @Test
    public void testCropHorizontal2() {
        Turtle turtle = testCropAB(150,50,50,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X100.000 Y50.000, DRAW_LINE X50.000 Y50.000]",turtle.generateHistory());
    }

    @Test
    public void testCropHorizontal3() {
        Turtle turtle = testCropAB(50,50,150,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y50.000, DRAW_LINE X100.000 Y50.000]",turtle.generateHistory());
    }

    @Test
    public void testCropHorizontal4() {
        Turtle turtle = testCropAB(50,50,-50,50);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y50.000, DRAW_LINE X0.000 Y50.000]",turtle.generateHistory());
    }

    private static final Rectangle2D.Double SQUARE = new Rectangle2D.Double(0, 0, 100, 100);

    /** Draw one connected line through x,y pairs. */
    private static Turtle polyline(double... xy) {
        Turtle turtle = new Turtle();
        turtle.jumpTo(xy[0], xy[1]);
        for(int i=2;i<xy.length;i+=2) turtle.moveTo(xy[i], xy[i+1]);
        return turtle;
    }

    /** A new {@link Turtle} starts with an empty layer, which is not interesting here. */
    private static List<StrokeLayer> drawnLayers(Turtle turtle) {
        return turtle.getLayers().stream().filter(layer -> !layer.isEmpty()).toList();
    }

    private static void assertInside(Turtle turtle, Rectangle2D.Double r) {
        for(var layer : drawnLayers(turtle)) {
            for(var p : layer.getAllPoints()) {
                Assertions.assertTrue(p.x>=r.getMinX() && p.x<=r.getMaxX() && p.y>=r.getMinY() && p.y<=r.getMaxY(),
                        ()->p+" is outside "+r);
            }
        }
    }

    @Test
    public void testLineInsideIsUnchanged() {
        // crosses itself, and has corners on the boundary.
        Turtle turtle = polyline(10,10, 90,90, 90,10, 10,90, 0,50, 10,10);
        Turtle before = new Turtle(turtle);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals(drawnLayers(before), drawnLayers(turtle));
    }

    @Test
    public void testSegmentCrossingWholeRectangle() {
        Turtle turtle = polyline(-50,-50, 150,150);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X100.000 Y100.000]",turtle.generateHistory());
    }

    @Test
    public void testLineThatLeavesAndReturnsIsSplit() {
        Turtle turtle = polyline(50,20, 150,20, 150,80, 50,80, 50,70);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X50.000 Y20.000, DRAW_LINE X100.000 Y20.000,"
                +" TRAVEL X100.000 Y80.000, DRAW_LINE X50.000 Y80.000, DRAW_LINE X50.000 Y70.000]",turtle.generateHistory());
    }

    @Test
    public void testTouchingFromOutsideLeavesNothing() {
        // the peak touches the right edge, then a diagonal touches the top right corner.
        Turtle turtle = polyline(150,0, 100,50, 150,50, 50,150);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertFalse(turtle.hasDrawing());
    }

    @Test
    public void testLineOnBoundaryIsKept() {
        Turtle turtle = polyline(-10,100, 110,100);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals(100, turtle.getDrawDistance(), 1e-9);
    }

    @Test
    public void testSinglePointLines() {
        Turtle turtle = new Turtle();
        turtle.jumpTo(50,50);
        turtle.jumpTo(100,100);  // on the corner
        turtle.jumpTo(150,50);  // outside
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals(2, turtle.countLoops());
        assertInside(turtle, SQUARE);
        for(var line : drawnLayers(turtle).getFirst()) {
            // one point is never drawn, so each must be a tiny stroke.
            Assertions.assertEquals(2, line.size());
            Assertions.assertTrue(line.getFirst().distance(line.getLast())<1e-6);
        }
        Assertions.assertEquals(new Point2d(50,50), drawnLayers(turtle).getFirst().getFirst().getFirst());
    }

    @Test
    public void testZeroLengthLineIsRemoved() {
        // some truchet tiles draw arcs with no length.  They must not become dots.
        Turtle turtle = polyline(50,50, 50,50, 50,50);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertFalse(turtle.hasDrawing());
    }

    @Test
    public void testNegativeSizeRectangle() {
        // LoadOSM does this.
        Turtle turtle = polyline(50,50, 150,50);
        CropTurtle.run(turtle, new Rectangle2D.Double(100,100,-100,-100));
        Assertions.assertEquals(50, turtle.getDrawDistance(), 1e-9);
    }

    @Test
    public void testBadPointDoesNotLoseOtherLines() {
        Turtle turtle = polyline(10,10, 20,10, Double.NaN,50, 30,10, 40,10);
        turtle.jumpTo(10,20);
        turtle.moveTo(20,20);
        CropTurtle.run(turtle, SQUARE);
        Assertions.assertEquals(3, turtle.countLoops());
        Assertions.assertEquals(30, turtle.getDrawDistance(), 1e-9);
    }

    /**
     * Same spiral as Converter_SpiralPulse with a 1mm pen.  Where one ring ends and the next begins there are two
     * points that are almost, but not quite, the same.  JTS used to throw a TopologyException here.
     */
    private static void drawDenseSpiral(Turtle turtle, double r) {
        turtle.jumpTo(r, 0);
        for(; r>2; r-=2) {
            double steps = Math.floor((2.0 * r - 1.0) * Math.PI);
            for(int i=0;i<=steps;++i) {
                double r2 = r - 2.0 * i / steps;
                double angle = Math.PI * 2.0 * i / steps;
                turtle.moveTo(Math.cos(angle) * r2, Math.sin(angle) * r2);
            }
        }
    }

    /** Measure the length inside the rectangle by taking many samples. */
    private static double sampleLengthInside(StrokeLayer layer, Rectangle2D.Double r) {
        final int samples = 200;
        double sum = 0;
        for(var line : layer) {
            for(int i=1;i<line.size();++i) {
                var a = line.get(i-1);
                var b = line.get(i);
                int inside = 0;
                for(int j=0;j<samples;++j) {
                    double t = (j+0.5)/samples;
                    if(r.contains(a.x+(b.x-a.x)*t, a.y+(b.y-a.y)*t)) inside++;
                }
                sum += a.distance(b) * inside / samples;
            }
        }
        return sum;
    }

    @Test
    public void testDenseSpiralLargerThanRectangle() {
        Rectangle2D.Double rectangle = new Rectangle2D.Double(-50, -50, 100, 100);
        Color[] colors = { Color.RED, Color.BLUE };
        double[] diameters = { 0.5, 1.0 };

        Turtle turtle = new Turtle();
        for(int i=0;i<colors.length;++i) {
            turtle.penUp();
            turtle.setStroke(colors[i], diameters[i]);
            drawDenseSpiral(turtle, 90);
            // lines after the spiral must survive, too.
            turtle.jumpTo(10,10);
            turtle.moveTo(20,10);
        }
        double expected = sampleLengthInside(drawnLayers(turtle).getFirst(), rectangle);

        CropTurtle.run(turtle, rectangle);

        assertInside(turtle, rectangle);
        var layers = drawnLayers(turtle);
        Assertions.assertEquals(colors.length, layers.size());
        for(int i=0;i<colors.length;++i) {
            Assertions.assertEquals(colors[i], layers.get(i).getColor());
            Assertions.assertEquals(diameters[i], layers.get(i).getDiameter());
            Assertions.assertEquals(new Point2d(20,10), layers.get(i).getLast().getLast());
        }
        Assertions.assertEquals(expected * colors.length, turtle.getDrawDistance(), expected * 0.001);
    }
}
