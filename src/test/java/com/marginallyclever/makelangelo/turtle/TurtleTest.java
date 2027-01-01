package com.marginallyclever.makelangelo.turtle;


import com.marginallyclever.convenience.LineSegment2D;
import com.marginallyclever.convenience.linecollection.LineCollection;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import javax.vecmath.Point2d;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TurtleTest {

    @Test
    public void empty() {
        // given
        Turtle turtle = new Turtle();
        // then
        assertEquals("[]", turtle.generateHistory());
    }

    @Test
    public void travel() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penUp();
        turtle.moveTo(10, 12);
        turtle.moveTo(2, 3);

        // then
        assertEquals("[]", turtle.generateHistory());
        assertFalse(turtle.getHasAnyDrawingMoves());
    }

    @Test
    public void penDownLinePenUp() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 12);
        turtle.penUp();
        turtle.moveTo(-15, -7);
        turtle.penUp();

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y12.000]", turtle.generateHistory());
    }

    @Test
    public void moveAndDraw() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y15.000]", turtle.generateHistory());
        assertTrue(turtle.getHasAnyDrawingMoves());
    }

    @Test
    public void angle() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.setAngle(0);
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.turn(-45);
        turtle.forward(2);
        turtle.jumpTo(-15, -7);

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y15.000, DRAW_LINE X11.414 Y13.586, TRAVEL X-15.000 Y-7.000]", turtle.generateHistory());
        assert(turtle.getHasAnyDrawingMoves());
    }

    @Test
    public void colorChange() {
        // given
        Turtle turtle = new Turtle(new Color(1,2,3));

        // when a bunch of non-drawing moves happen
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        // and then a color change
        turtle.setStroke(new Color(4, 5, 6));
        // and then a jump (which puts the pen down, causing a drawing move)
        turtle.jumpTo(-15, -7);

        // then the gcode should omit all of the non-drawing moves and non-drawing color changes
        assertEquals("[TOOL R4 G5 B6 A255 D1.000, TRAVEL X-15.000 Y-7.000]", turtle.generateHistory());
        // then the first color is the one that was at the first drawing move
        assertEquals(new Color(4,5,6), turtle.getFirstColor());
    }

    @Test
    public void firstColor() {
        // given
        Turtle turtle = new Turtle(new Color(1,2,3));
        Assertions.assertEquals(new Color(1,2,3),turtle.getColor());
        Assertions.assertEquals(1.0,turtle.getDiameter());
        // then
        assertEquals("[]", turtle.generateHistory());
    }

    @Test
    public void toolChange() {
        // given
        Turtle turtle = new Turtle(new Color(1,2,3));
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.setStroke(turtle.getColor(),10);
        turtle.moveTo(20, 30);

        // then
        assertEquals("[TOOL R1 G2 B3 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y15.000, TOOL R1 G2 B3 A255 D10.000, TRAVEL X20.000 Y30.000]", turtle.generateHistory());
    }

    @Test
    public void bounds() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);
        turtle.jumpTo(12, 18);

        // then
        Rectangle2D.Double r = turtle.getBounds();

        assertEquals(35, r.width);
        assertEquals(37, r.height);
        assertEquals(-15, r.x);
        assertEquals(-7, r.y);
    }

    @Test
    public void scale() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);
        turtle.jumpTo(12, 18);

        turtle.scale(2, 3);

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X40.000 Y90.000, DRAW_LINE X20.000 Y45.000, TRAVEL X-30.000 Y-21.000, DRAW_LINE X6.000 Y12.000, TRAVEL X24.000 Y54.000]", turtle.generateHistory());
    }

    @Test
    public void translate() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);
        turtle.jumpTo(12, 18);

        var before = turtle.getBounds();
        assertEquals(new Rectangle.Double(-15,-7,35,37),before);
        turtle.translate(-10, 3);
        var after = turtle.getBounds();
        assertEquals(new Rectangle.Double(-25,-4,35,37),after);
        assertEquals(2, turtle.getX());
        assertEquals(21, turtle.getY());

        assertEquals(before.getCenterX()-10,after.getCenterX(),1e-3);
        assertEquals(before.getCenterY()+3,after.getCenterY(),1e-3);

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X-10.000 Y3.000, DRAW_LINE X10.000 Y33.000, DRAW_LINE X0.000 Y18.000, TRAVEL X-25.000 Y-4.000, DRAW_LINE X-7.000 Y7.000, TRAVEL X2.000 Y21.000]", turtle.generateHistory());
    }

    @Test
    public void splitByToolChange() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);
        turtle.jumpTo(12, 18);
        turtle.setStroke(turtle.getColor(),2);
        turtle.jumpTo(-8, 4);
        turtle.moveTo(1, 6);

        // then
        List<Turtle> turtles = turtle.splitByToolChange();
        assertNotNull(turtles);
        assertEquals(2, turtles.size());
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y15.000, TRAVEL X-15.000 Y-7.000, DRAW_LINE X3.000 Y4.000, TRAVEL X12.000 Y18.000]", turtles.get(0).generateHistory());
        assertEquals("[TOOL R0 G0 B0 A255 D2.000, TRAVEL X-8.000 Y4.000, DRAW_LINE X1.000 Y6.000]", turtles.get(1).generateHistory());
    }

    @Test
    public void addTurtle() {
        // given
        Turtle turtle = new Turtle();

        // when
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);

        Turtle turtle2 = new Turtle(new Color(6,7,8));
        turtle2.jumpTo(-8, 4);
        turtle2.moveTo(1, 6);

        turtle.add(turtle2);

        // then
        assertEquals("[TOOL R0 G0 B0 A255 D1.000, TRAVEL X0.000 Y0.000, DRAW_LINE X20.000 Y30.000, DRAW_LINE X10.000 Y15.000, TRAVEL X-15.000 Y-7.000, DRAW_LINE X3.000 Y4.000, TOOL R6 G7 B8 A255 D1.000, TRAVEL X-8.000 Y4.000, DRAW_LINE X1.000 Y6.000]", turtle.generateHistory());
    }

    @Test
    public void equalsTwoTurtles() {
        // given
        Turtle turtle = new Turtle();

        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);

        Turtle turtle2 = new Turtle();
        turtle2.penDown();
        turtle2.moveTo(20, 30);
        turtle2.moveTo(10, 15);
        turtle2.jumpTo(-15, -7);
        turtle2.moveTo(3, 4);

        // then
        assertEquals(turtle, turtle2);
    }

    @Test
    public void notEqualsTwoTurtles() {
        // given
        Turtle turtle = new Turtle();
        turtle.penDown();
        turtle.moveTo(20, 30);
        turtle.moveTo(10, 15);
        turtle.jumpTo(-15, -7);
        turtle.moveTo(3, 4);

        Turtle turtle2 = new Turtle();
        turtle2.penDown();
        turtle2.moveTo(3, 4);

        // then
        assertNotEquals(turtle, turtle2);
    }


    /**
     * Build a turtle with two layers and the same final pen state, no matter what is in the first layer.
     */
    private static Turtle createTwoLayers(Color firstColor, double firstDiameter) {
        Turtle turtle = new Turtle();
        turtle.setStroke(firstColor, firstDiameter);
        turtle.jumpTo(0, 0);
        turtle.moveTo(10, 0);
        turtle.setStroke(Color.GREEN, 5);
        turtle.jumpTo(0, 10);
        turtle.moveTo(10, 10);
        return turtle;
    }

    @Test
    public void equalsSameLayerStroke() {
        Turtle a = createTwoLayers(new Color(1, 2, 3), 2);
        Turtle b = createTwoLayers(new Color(1, 2, 3), 2);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertEquals(a, new Turtle(a));
    }

    @Test
    public void notEqualsWhenOnlyLayerColorDiffers() {
        Turtle a = createTwoLayers(Color.RED, 2);
        Turtle b = createTwoLayers(Color.BLUE, 2);
        assertNotEquals(a, b);
        assertNotEquals(a.hashCode(), b.hashCode());
    }

    @Test
    public void notEqualsWhenOnlyLayerDiameterDiffers() {
        Turtle a = createTwoLayers(Color.RED, 2);
        Turtle b = createTwoLayers(Color.RED, 3);
        assertNotEquals(a, b);
        assertNotEquals(a.hashCode(), b.hashCode());
    }

    @Test
    public void lineSegmentsKeepStrokeWhenPathIsContiguous() {
        // given: the second layer starts exactly where the first one ends.
        Turtle before = new Turtle(Color.RED, 2);
        before.jumpTo(0, 0);
        before.moveTo(10, 0);
        before.setStroke(Color.BLUE, 3);
        before.jumpTo(10, 0);
        before.moveTo(10, 10);

        // when
        Turtle after = new Turtle();
        after.addLineSegments(before.getAsLineCollection());

        // then
        assertEquals(before.generateHistory(), after.generateHistory());
    }

    @Test
    public void lineSegmentsCompareColorsByValue() {
        // given: equal colors that are not the same instance.
        LineCollection lines = new LineCollection();
        lines.add(new LineSegment2D(new Point2d(0, 0), new Point2d(10, 0), new Color(1, 2, 3), 2));
        lines.add(new LineSegment2D(new Point2d(10, 0), new Point2d(10, 10), new Color(1, 2, 3), 2));

        // when
        Turtle turtle = new Turtle();
        turtle.addLineSegments(lines);

        // then
        assertEquals("[TOOL R1 G2 B3 A255 D2.000, TRAVEL X0.000 Y0.000, DRAW_LINE X10.000 Y0.000, DRAW_LINE X10.000 Y10.000]", turtle.generateHistory());
    }

    @Test
    public void testInterpolate() {
        final double EPSILON = 1e-6;

        Turtle turtle = new Turtle();
        turtle.penDown();
        turtle.forward(1000);
        double d = turtle.getDrawDistance();
        assertEquals(1000,d);
        for(int i=0;i<=10;++i) {
            assertTrue(new Point2d(i * 100, 0).distance(interpolate(turtle,d*(double)i/10.0)) < EPSILON);
        }
    }

    /**
     * Returns a point along the drawn lines of this {@link Turtle}
     * @param t a value from 0...{@link Turtle#getDrawDistance()}, inclusive.
     * @return a point along the drawn lines of this {@link Turtle}
     */
    public static Point2d interpolate(Turtle turtle, double t) {
        if(!turtle.hasDrawing()) return new Point2d();

        double segmentDistanceSum=0;
        var iter = turtle.getIterator();
        var prev = iter.next();
        while(iter.hasNext()) {
            var m = iter.next();
            if(!iter.isTravel()) {
                double dx = m.x-prev.x;
                double dy = m.y-prev.y;
                double segmentDistance = Math.sqrt(dx*dx+dy*dy);
                if(segmentDistanceSum+segmentDistance>=t) {  // currentDistance < t < currentDistance+segmentDistance
                    double ratio = Math.max(Math.min((t-segmentDistanceSum) / segmentDistance,1),0);
                    return new Point2d(
                            prev.x + dx * ratio,
                            prev.y + dy * ratio);
                }
                segmentDistanceSum += segmentDistance;
            }
            prev = m;
        }
        return new Point2d(prev.x,prev.y);
    }
}