package com.marginallyclever.makelangelo.turtle.turtlerenderer;

import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.marlinsimulation.MarlinSimulation;
import com.marginallyclever.makelangelo.plotter.marlinsimulation.MarlinSimulationBlock;
import com.marginallyclever.makelangelo.plotter.plottersettings.PositionDependentMotion;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.makelangelo.turtle.Turtle;

import javax.vecmath.Point2d;
import javax.vecmath.Vector3d;
import java.awt.*;
import java.awt.geom.Line2D;
import java.util.ArrayList;

/**
 * {@link MarlinSimulationVisualizer} uses OpenGL to render the behavior of a Marlin-based 3D printer as it processes gcode instructions.
 * It can render in three modes:
 * 0, Acceleration and Deceleration
 * 1, minimum segment length highlighting
 * 2, alternating block colors (aka 'candy cane')
 * @author Dan Royer
 * @since 7.24.0
 *
 */
public class MarlinSimulationVisualizer implements TurtleRenderer {
	static private class ColorPoint {
		public Vector3d c;
		public Vector3d p;

		public ColorPoint(Vector3d cc, Vector3d pp) {
			c=cc;
			p=pp;
		}
	};

	//private Turtle previousTurtle=null;
	private Graphics2D gl2;
	private Turtle myTurtle = new Turtle();
	private Turtle previousTurtle = null;
	private PlotterSettings mySettings;
	private Paper myPaper = new Paper();
	private int renderMode = 0;
	private boolean useDistance = true;
	private boolean showNominal = false;
	private boolean showEntry = false;
	private boolean showExit = true;
	private final ArrayList<ColorPoint> buffer = new ArrayList<>();
	private final Line2D line = new Line2D.Double();
	
	public MarlinSimulationVisualizer() {}

	private void drawBufferedTurtle() {
		for (int i = 0; i < buffer.size() - 1; i++) {
			ColorPoint a = buffer.get(i);
			ColorPoint b = buffer.get(i + 1);
			float x1 = (float)a.p.x;
			float y1 = (float)a.p.y;
			float x2 = (float)b.p.x;
			float y2 = (float)b.p.y;
			if (x1 == x2 && y1 == y2) continue;

			GradientPaint gradient = new GradientPaint(
					x1, y1, colorFrom(a.c),
					x2, y2, colorFrom(b.c)
			);

			gl2.setPaint(gradient);
			line.setLine(a.p.x, a.p.y, b.p.x, b.p.y);
			gl2.draw(line);
		}

	}

	private Color colorFrom(Vector3d color) {
		return new Color((float)Math.clamp(color.x, 0.0, 1.0),
				(float)Math.clamp(color.y, 0.0, 1.0),
				(float)Math.clamp(color.z, 0.0, 1.0));
	}

	private void recalculateBuffer(Turtle turtleToRender, final PlotterSettings settings) {
		buffer.clear();

		showNominal=false;
		showEntry=false;
		showExit=false;
		
		double maximumSpeed = maximumSpeed(settings);
		MarlinSimulation m = new MarlinSimulation(settings, myPaper);
		m.historyAction(turtleToRender, (block)->{
			switch(renderMode) {
			case 0: renderAccelDecel(block,settings,maximumSpeed); break;
			case 1: renderMinLength(block); break;
			case 2: renderAlternatingBlocks(block);  break;
			}
		});
	}

	private double maximumSpeed(PlotterSettings settings) {
		double maximumFeedRate = Math.max(settings.getDouble(PlotterSettings.FEED_RATE_TRAVEL),
				settings.getDouble(PlotterSettings.FEED_RATE_DRAW));
		double maximumSpeedPercent = Math.max(100.0, new PositionDependentMotion(settings).getMaximumSpeedPercent());
		double maximum = maximumFeedRate * maximumSpeedPercent / 6000.0;
		return Double.isFinite(maximum) && maximum > 0 ? maximum : 1.0;
	}

	private void renderAlternatingBlocks(MarlinSimulationBlock block) {
		Vector3d c = switch (block.id % 3) {
            case 0 -> new Vector3d(1, 0, 0);
            case 1 -> new Vector3d(0, 1, 0);
            default -> new Vector3d(0, 0, 1);
        };
        buffer.add(new ColorPoint(c,block.start));
		buffer.add(new ColorPoint(c,block.end));
	}

	private void renderMinLength(MarlinSimulationBlock block) {
		double d = block.distance / (mySettings.getDouble(PlotterSettings.MIN_SEGMENT_LENGTH)*2.0);
		d = Math.clamp(d, 0, 1);
		double g = d;
		double r = 1-d;
		buffer.add(new ColorPoint(new Vector3d(r,g,0),block.start));
		buffer.add(new ColorPoint(new Vector3d(r,g,0),block.end));
	}
	
	private void renderAccelDecel(MarlinSimulationBlock block,PlotterSettings settings, double maximumSpeed) {
		double t,a,d;
		if(useDistance) {
			t = block.distance;
			a = block.accelerateUntilD;
			d = block.decelerateAfterD;
		} else {
			// use time
			t = block.end_s;
			a = block.accelerateUntilT;
			d = block.decelerateAfterT;
		}
		if (block.distance <= 0 || !Double.isFinite(t) || t <= 0 || block.nominalSpeed <= 0) return;

		Vector3d ortho = new Vector3d();
		if(showNominal || showEntry || showExit) {
			ortho = new Vector3d(-block.normal.y,block.normal.x,0);
			ortho.scale(150);
		}
		
		if(showNominal) {
			Vector3d o = new Vector3d(ortho);
			double f = block.nominalSpeed / settings.getDouble(PlotterSettings.FEED_RATE_DRAW);
			o.scale(f);
			o.add(block.start);
			Vector3d black = new Vector3d(1-f,f,0);
			buffer.add(new ColorPoint(black,block.start));
			buffer.add(new ColorPoint(black,o));
			buffer.add(new ColorPoint(black,block.start));
		}
		if(showEntry) {
			Vector3d o = new Vector3d(ortho);
			double f = block.entrySpeed / settings.getDouble(PlotterSettings.FEED_RATE_DRAW);
			o.scale(f);
			o.add(block.start);
			Vector3d red = new Vector3d(1-f,0,f);
			buffer.add(new ColorPoint(red,block.start));
			buffer.add(new ColorPoint(red,o));
			buffer.add(new ColorPoint(red,block.start));
		}
		if(showExit) {
			Vector3d o = new Vector3d(ortho);
			double f = block.exitSpeed / settings.getDouble(PlotterSettings.FEED_RATE_DRAW);
			o.scale(f);
			o.add(block.start);
			Vector3d black = new Vector3d(0,1-f,f);
			buffer.add(new ColorPoint(black,block.start));
			buffer.add(new ColorPoint(black,o));
			buffer.add(new ColorPoint(black,block.start));
		}

		buffer.add(new ColorPoint(speedColor(block.entrySpeed, block.nominalSpeed, maximumSpeed), block.start));
		double peakSpeed = Math.min(block.nominalSpeed,
				Math.sqrt(Math.max(0, block.entrySpeed * block.entrySpeed + 2.0 * block.acceleration * block.accelerateUntilD)));
		double accelerationEnd = Math.clamp(a / t, 0.0, 1.0);
		double decelerationStart = Math.clamp(d / t, accelerationEnd, 1.0);
		buffer.add(new ColorPoint(speedColor(peakSpeed, block.nominalSpeed, maximumSpeed),
				positionAt(block, accelerationEnd)));
		if (decelerationStart > accelerationEnd) {
			buffer.add(new ColorPoint(speedColor(peakSpeed, block.nominalSpeed, maximumSpeed),
					positionAt(block, decelerationStart)));
		}
		buffer.add(new ColorPoint(speedColor(block.exitSpeed, block.nominalSpeed, maximumSpeed), block.end));
	}

	private Vector3d speedColor(double speed, double nominalSpeed, double maximumSpeed) {
		Vector3d color = rainbow(speed / nominalSpeed);
		color.scale(Math.clamp(speed / maximumSpeed, 0.0, 1.0));
		return color;
	}

	private Vector3d positionAt(MarlinSimulationBlock block, double fraction) {
		Vector3d position = new Vector3d(block.delta);
		position.scale(fraction);
		position.add(block.start);
		return position;
	}

	// return a color from red to blue to green
	private Vector3d rainbow(double v) {
		v= Math.clamp(v, 0, 1);
		double r=0,g=0,b;
		if(v<0.5) {
			r = 1.0 - v*2;
			b = v*2;
		} else {
			g = (v-0.5)*2;
			b = 1.0 - (v-0.5)*2;
		}
		return new Vector3d(r,g,b);
	}

	@Override
	public void start(Graphics2D gl2) {
		this.gl2 = gl2;
		myTurtle = new Turtle();
	}

	@Override
	public void draw(Point2d p0, Point2d p1) {
		myTurtle.moveTo(p1.x,p1.y);
	}

	@Override
	public void travel(Point2d p0, Point2d p1) {
		myTurtle.jumpTo(p1.x,p1.y);
	}

	@Override
	public void end() {
		if(previousTurtle!=myTurtle) {
			recalculateBuffer(myTurtle,mySettings);
			previousTurtle = myTurtle;
		}
		
		drawBufferedTurtle();
	}

	@Override
	public void setPenDownColor(Color color) {}

	@Override
	public void setPenUpColor(Color color) {}

	@Override
	public void setPenDiameter(double d) {}

	@Override
	public String getTranslatedName() {
		return Translator.get("MarlinSimulationVisualizer.name");
	}

	public void setSettings(PlotterSettings e) {
		mySettings = e;
	}

	public void setPaper(Paper paper) {
		myPaper = paper;
	}

	/**
	 * Reset any internal state to defaults.  This makes sure rendering optimizations cleaned
	 * up when the turtle is changed.
	 */
	@Override
	public void reset() {
		previousTurtle=null;
	}

	@Override
	public void setShowTravel(boolean showTravel) {}
}
