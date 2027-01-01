package com.marginallyclever.convenience.linecollection;

import com.marginallyclever.convenience.LineSegment2D;

import javax.vecmath.Point2d;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * <p>An array of 2D line segments and their strokes (color and diameter).</p>
 * <p>Utilities for splitting and simplifying the collection.</p>
 */
public class LineCollection extends ArrayList<LineSegment2D> {
	public LineCollection() {
		super();
	}
	
	public LineCollection(LineCollection list) {
		super();
		addAll(list);
	}
	
	/**
	 * <p>Splits this collection by stroke (color and diameter).  Does not affect the original list.  Does not deep
	 * copy.</p>
	 * @return the list of collections separated by stroke, in the order each stroke first appears.
	 */
	public List<LineCollection> splitByStroke() {
		if(this.isEmpty()) return new ArrayList<>();

		record Stroke(Color color, double diameter) {}
		var map = new LinkedHashMap<Stroke,LineCollection>();
		LineSegment2D head = getFirst();
		LineCollection c = new LineCollection();
		map.put(new Stroke(head.color,head.diameter),c);
		c.add(head);

		for(int i=1;i<size();++i) {
			LineSegment2D next = get(i);
			if(!next.hasSameStroke(head)) {
				head = next;
				c = map.computeIfAbsent(new Stroke(next.color,next.diameter), k -> new LineCollection());
			}
			c.add(next);
		}

        return new ArrayList<>(map.values());
	}

	/**
	 * <p>Splits this collection by travel moves.  Assumes the list is already well sorted.
	 * A travel move is any moment in the collection where element (N).end != (N+1).start.</p>
	 * <p>Does not affect the original list.  Does not deep copy.</p>
	 * @return the list of collections separated by color
	 */
	public List<LineCollection> splitByTravel() {
		List<LineCollection> result = new ArrayList<>();
		if(this.isEmpty()) return result;

		LineSegment2D head = getFirst();
		LineCollection c = new LineCollection();
		result.add(c);
		c.add(head);

		for(int i=1;i<size();++i) {
			LineSegment2D next = get(i);
			if(next.start == head.end || next.start.distanceSquared(head.end)<1e-6) {
				c.add(next);
				head = next;
			} else {
				head = next;
				c = new LineCollection();
				result.add(c);
				c.add(head);
			}
		}
		return result;
	}

	public Point2d getStart() {
		return get(0).start;
	}

	public Point2d getEnd() {
		return get(size()-1).end;
	}

	public void flip() {
		Collections.reverse(this);
		for( LineSegment2D line : this ) {
			line.flip();
		}
	}
}