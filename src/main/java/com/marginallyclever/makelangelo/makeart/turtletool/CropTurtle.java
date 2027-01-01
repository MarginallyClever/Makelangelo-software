package com.marginallyclever.makelangelo.makeart.turtletool;

import com.marginallyclever.makelangelo.turtle.Line2d;
import com.marginallyclever.makelangelo.turtle.StrokeLayer;
import com.marginallyclever.makelangelo.turtle.Turtle;

import javax.vecmath.Point2d;
import java.awt.geom.Rectangle2D;

/**
 * Crops a {@link Turtle} to an axis-aligned rectangle.  Every segment is clipped on its own, so lines that cross or
 * nearly overlap themselves are safe.
 */
public class CropTurtle {
	/**
	 * Length of the stroke that represents a single point.  Exporters and plotters ignore lines with only one point.
	 */
	private static final double EPSILON = 1e-8;

	/**
	 * Remove everything outside the rectangle.  Lines that leave and re-enter the rectangle are split.
	 * @param turtle the turtle to crop, in place.
	 * @param rectangle the area to keep, including the boundary.  Width and height may be negative.
	 */
	public static void run(Turtle turtle,Rectangle2D.Double rectangle) {
		Turtle result = new Turtle();
		for( var layer : turtle.getLayers() ) {
			StrokeLayer croppedLayer = cropLayer(rectangle,layer);
			if(!croppedLayer.isEmpty()) {
				result.getLayers().add(croppedLayer);
			}
		}

		turtle.set(result);
	}

	/**
	 * Crop one layer of the turtle.
	 * @param rectangle the rectangle to crop to
	 * @param layer the layer to crop
	 * @return a new layer with the same color and diameter, containing only the cropped lines.
	 */
	private static StrokeLayer cropLayer(Rectangle2D.Double rectangle, StrokeLayer layer) {
		StrokeLayer newLayer = new StrokeLayer(layer.getColor(),layer.getDiameter());

		// some callers have negative width or height, so find the true corners.
		double x0 = rectangle.x;
		double y0 = rectangle.y;
		double x1 = rectangle.x + rectangle.width;
		double y1 = rectangle.y + rectangle.height;
		Point2d min = new Point2d(Math.min(x0,x1), Math.min(y0,y1));
		Point2d max = new Point2d(Math.max(x0,x1), Math.max(y0,y1));

		for( var line : layer.getAllLines()) {
			if(line.size()==1) {
				cropPoint(line.getFirst(), min, max, newLayer);
			} else {
				cropLine(line, min, max, newLayer);
			}
		}
		return newLayer;
	}

	private static void cropPoint(Point2d p, Point2d min, Point2d max, StrokeLayer newLayer) {
		boolean inside = p.x >= min.x && p.x <= max.x && p.y >= min.y && p.y <= max.y;
		if(!inside) return;

		// a very small line that stays inside the rectangle.
		Line2d dot = new Line2d();
		dot.add(new Point2d(p));
		dot.add(new Point2d(
				p.x + (p.x + EPSILON <= max.x ? EPSILON : -EPSILON),
				p.y + (p.y + EPSILON <= max.y ? EPSILON : -EPSILON)));
		newLayer.add(dot);
	}

	/**
	 * Clip each segment of the line and join consecutive pieces that are still connected.
	 * A line with many points all in the same place has no length, so nothing remains of it.
	 */
	private static void cropLine(Line2d line, Point2d min, Point2d max, StrokeLayer newLayer) {
		Line2d piece = null;  // the piece being built, or null if the previous segment did not end inside.
		double[] range = new double[2];

		for(int i=1;i<line.size();++i) {
			Point2d a = line.get(i-1);
			Point2d b = line.get(i);
			if(a.x == b.x && a.y == b.y) continue;  // repeated point, adds nothing.

			if(!clipSegment(a, b, min, max, range)) {
				piece = null;
				continue;
			}

			if(piece == null || range[0] > 0) {
				piece = new Line2d();
				piece.add(interpolate(a, b, range[0], min, max));
				newLayer.add(piece);
			}
			piece.add(interpolate(a, b, range[1], min, max));
			if(range[1] < 1) piece = null;
		}
	}

	/**
	 * Liang-Barsky line clipping.
	 * @param range receives the start and end of the part of a-b inside the rectangle, each 0...1.
	 * @return false if nothing remains.  Touching the rectangle at a single point does not count.
	 */
	private static boolean clipSegment(Point2d a, Point2d b, Point2d min, Point2d max, double[] range) {
		double dx = b.x - a.x;
		double dy = b.y - a.y;
		if(!Double.isFinite(dx) || !Double.isFinite(dy)) return false;  // one bad point must not spoil the rest.

		range[0] = 0;
		range[1] = 1;
		return clipEdge(-dx, a.x - min.x, range)
			&& clipEdge( dx, max.x - a.x, range)
			&& clipEdge(-dy, a.y - min.y, range)
			&& clipEdge( dy, max.y - a.y, range)
			&& range[0] < range[1];
	}

	/**
	 * Clip range against one edge of the rectangle.
	 * @param speed how fast the segment moves out through this edge.  Negative if it is moving in.
	 * @param distance how far inside this edge the segment starts.  Negative if it starts outside.
	 * @return false if nothing remains.
	 */
	private static boolean clipEdge(double speed, double distance, double[] range) {
		if(speed == 0) return distance >= 0;  // parallel to this edge
		double t = distance / speed;
		if(speed < 0) range[0] = Math.max(range[0], t);
		else          range[1] = Math.min(range[1], t);
		return range[0] <= range[1];
	}

	/**
	 * @return a new point at t along a-b.  Clamped, so that rounding cannot put it outside the rectangle.
	 */
	private static Point2d interpolate(Point2d a, Point2d b, double t, Point2d min, Point2d max) {
		// use b as is when t=1, because a+(b-a) might not equal b.
		double x = t == 1 ? b.x : a.x + (b.x - a.x) * t;
		double y = t == 1 ? b.y : a.y + (b.y - a.y) * t;
		return new Point2d(Math.clamp(x, min.x, max.x), Math.clamp(y, min.y, max.y));
	}
}
