package com.marginallyclever.makelangelo.plotter.gcode;

import com.marginallyclever.makelangelo.turtle.TurtleSaver;
import com.marginallyclever.convenience.helpers.StringHelper;
import com.marginallyclever.makelangelo.MakelangeloVersion;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.plottersettings.MachineCoordinateTransform;
import com.marginallyclever.makelangelo.plotter.plottersettings.PositionDependentMotion;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterProfile;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.makelangelo.turtle.Line2d;
import com.marginallyclever.makelangelo.turtle.StrokeLayer;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.filechooser.FileNameExtensionFilter;
import javax.vecmath.Point2d;
import java.awt.geom.Rectangle2D;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * Translate a {@link Turtle} into gcode for one specific plotter.
 * @author Dan Royer
 * @since 7.28.0
 */
public class SaveGCode implements TurtleSaver {
	private static final Logger logger = LoggerFactory.getLogger(SaveGCode.class);

	public static final FileNameExtensionFilter FILTER = new FileNameExtensionFilter("GCode", "gcode");

	private final PlotterSettings settings;
	private final Paper paper;

	/**
	 * @param settings the plotter that will run the gcode.
	 */
	public SaveGCode(PlotterSettings settings) {
		this(settings,null);
	}

	/**
	 * @param settings the plotter that will run the gcode.
	 * @param paper where the paper is on the plotter.  May be null.
	 */
	public SaveGCode(PlotterSettings settings, Paper paper) {
		this.settings = Objects.requireNonNull(settings, "settings");
		this.paper = paper;
	}

	/**
	 * Splits a {@link Turtle} by tool changes and saves to one file per change.  Given a FILE.EXT it will generate
	 * FILE-1.EXT, FILE-2.EXT, ..., FILE-N.EXT as required.
	 * @param fileWithExtension the absolute path of the file to save
	 * @param turtle the turtle to split and save
	 * @return a list of the names of each file created.
	 * @throws Exception
	 */
	public List<String> saveSeparateFiles(String fileWithExtension, Turtle turtle) throws Exception {
		// split filename.ext.  New format will be filename-n.ext
		int last = fileWithExtension.lastIndexOf(".");
		String ext = fileWithExtension.substring(last);
		String fileWithoutExtension = fileWithExtension.substring(0,last);
		// now save each file
		List<Turtle> list = turtle.splitByToolChange();
		List<String> filesCreated = new ArrayList<>();
		int i=0;
		for( Turtle split : list ) {
			++i;
			String newFileName = fileWithoutExtension+"-"+Integer.toString(i)+ext;
			saveOneFile(newFileName,split);
			filesCreated.add(newFileName);
		}
		return filesCreated;
	}

	public void saveOneFile(String filename, Turtle turtle) throws Exception {
		logger.debug("saving...");
		try (FileOutputStream stream = new FileOutputStream(filename)) {
			save(stream, turtle);
		}
		logger.debug("done.");
	}

	@Override
	public FileNameExtensionFilter getFileNameFilter() {
		return FILTER;
	}

	/**
	 * Save a turtle to a stream
	 * @param outputStream destination of path
	 * @param turtle source of path
	 * @return true if save successful.
	 * @throws Exception if save failed.
	 */
	@Override
	public boolean save(OutputStream outputStream, Turtle turtle) throws Exception {
		PlotterProfile profile = settings.getPlotterProfile();
		PositionDependentMotion positionMotion = new PositionDependentMotion(settings);
		MachineCoordinateTransform transform = paper == null
				? MachineCoordinateTransform.fromSettings(settings)
				: MachineCoordinateTransform.fromSettings(settings, paper);
		try (Writer out = new OutputStreamWriter(outputStream)) {
			writeHeader(out, settings, profile, turtle.getBounds(), transform);
			out.write(profile.getPenUpString() + "\n");

			StrokeLayer previousLayer = null;
			Point2d currentPosition = transform.getOrigin();
			for (var layer : turtle.getLayers()) {
				if (layer.isEmpty()) continue;
				if(previousLayer == null
						|| !previousLayer.getColor().equals(layer.getColor())
						|| previousLayer.getDiameter() != layer.getDiameter()) {
					// this layer is a different color or diameter than the previous layer.
					out.write(profile.getToolChangeString(layer.getColor().hashCode()) + "\n");
					previousLayer = layer;
				}

				StringBuilder sb = new StringBuilder();
				int count = saveLayer(sb, layer, profile, transform, settings, positionMotion, currentPosition);
				if (count > 0) out.write(sb.toString());
			}
			writeFooter(out,settings);
			return true;
		}
	}

	/**
	 * Save a {@link Turtle} layer to a string builder
	 * @param sb the string builder to append to
	 * @param layer the layer to save
	 * @param profile the plotter profile
	 * @return the number of points in the layer
	 */
	private int saveLayer(StringBuilder sb, StrokeLayer layer, PlotterProfile profile, MachineCoordinateTransform transform,
					  PlotterSettings settings, PositionDependentMotion positionMotion, Point2d currentPosition) {
		int count = 0;
		for( var line : layer.getAllLines() ) {
			StringBuilder sb2 = new StringBuilder();
			int c2 = saveLine(sb2, line, profile, transform, settings, positionMotion, currentPosition);
			if(c2>0) {
				sb.append(sb2);
				count += c2;
			}
		}
		return count;
	}

	/**
	 * Save a line to a string builder
	 * @param sb the string builder to append to
	 * @param line the line to save
	 * @param profile the plotter profile
	 * @return the number of points in the line
	 */
	private int saveLine(StringBuilder sb, Line2d line, PlotterProfile profile, MachineCoordinateTransform transform,
					 PlotterSettings settings, PositionDependentMotion positionMotion, Point2d currentPosition) {
		if(line.isEmpty()) return 0;

		int count=0;
		Point2d linePosition = new Point2d(currentPosition);
		var iter = line.iterator();
		Point2d p0 = iter.next();
		if (positionMotion.isEnabled()) {
			appendPositionDependentMoves(sb, linePosition, p0, profile, transform, positionMotion,
					settings.getDouble(PlotterSettings.FEED_RATE_TRAVEL), false);
		} else {
			Point2d machinePosition = transform.applicationToMachine(p0);
			sb.append("G90\n")
			  .append(profile.getTravelToString(machinePosition.x, machinePosition.y)).append("\n");
		}
		linePosition.set(p0);
		sb.append(profile.getPenDownString()).append("\n");
		while(iter.hasNext()) {
			Point2d applicationPosition = iter.next();
			Point2d p = transform.applicationToMachine(applicationPosition);
			if (positionMotion.isEnabled()) {
				appendPositionDependentMoves(sb, linePosition, applicationPosition, profile, transform, positionMotion,
						settings.getDouble(PlotterSettings.FEED_RATE_DRAW), true);
			} else {
				sb.append("G90\n")
				  .append(profile.getDrawToString(p.x, p.y)).append("\n");
			}
			linePosition.set(applicationPosition);
			count++;
		}
		sb.append(profile.getPenUpString()).append("\n");
		if (count == 0) linePosition.set(p0);
		if (count > 0) currentPosition.set(linePosition);
		return count;
	}

	private void appendPositionDependentMoves(StringBuilder sb, Point2d start, Point2d end, PlotterProfile profile,
											  MachineCoordinateTransform transform, PositionDependentMotion positionMotion,
										  double baseFeedRate, boolean drawing) {
		for (var segment : positionMotion.segmentMove(start, end, baseFeedRate)) {
			Point2d machinePosition = transform.applicationToMachine(segment.end());
			sb.append("G90\nM204 S").append(StringHelper.formatDouble(segment.accelerationMmPerSecondSquared())).append("\n")
				.append(drawing
						? profile.getDrawToString(machinePosition.x, machinePosition.y)
						: profile.getTravelToString(machinePosition.x, machinePosition.y))
				.append(" F").append(StringHelper.formatDouble(segment.feedRateMmPerMinute())).append("\n");
		}
	}

	private void writeFooter(Writer out, PlotterSettings settings) throws IOException{
		out.write(";Start of user gcode\n");
		out.write(settings.getString(PlotterSettings.END_GCODE));
		out.write("\n;End of user gcode\n");
		out.write(";End of Gcode\n");
		out.flush();
	}

	private void writeHeader(Writer out, PlotterSettings settings, PlotterProfile profile, Rectangle2D.Double bounds, MachineCoordinateTransform transform) throws IOException{
		out.write(";Generated with " + MakelangeloVersion.getFullOrLiteVersionStringRelativeToSysEnvDevValue() + "\n");
		SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd 'at' HH:mm:ss z");
		Date date = new Date(System.currentTimeMillis());
		out.write("; " + formatter.format(date) + "\n");

		out.write(";FLAVOR:Marlin-polargraph\n");
		Point2d min = transform.applicationToMachine(new Point2d(bounds.x, bounds.y));
		Point2d max = transform.applicationToMachine(new Point2d(bounds.x + bounds.width, bounds.y + bounds.height));
		out.write(";MINX:" + StringHelper.formatDouble(min.x) + "\n");
		out.write(";MINY:" + StringHelper.formatDouble(min.y) + "\n");
		//out.write(";MINZ:0.000\n");
		out.write(";MAXX:" + StringHelper.formatDouble(max.x) + "\n");
		out.write(";MAXY:" + StringHelper.formatDouble(max.y) + "\n");
		//out.write(";MAXZ:0.000\n");
		out.write(";Start of user gcode\n");
		out.write(settings.getString(PlotterSettings.START_GCODE));
		out.write("\n;End of user gcode\n");
		out.write(profile.getFindHomeString() + "\n");  // go home

        // Add acceleration and feedrate.
        // These values will not be saved to firmware because M500 is not used.
        // They will be reset on power cycle and only apply to this print.
        double accel = settings.getDouble(PlotterSettings.MAX_ACCELERATION);
        out.write("M201 X" + accel + " Y" + accel + "\n"); // set max acceleration
		double feedrate = settings.getMaxFeedrate() * new PositionDependentMotion(settings).getMaximumSpeedPercent() / 100.0;
        out.write("M203 X" + feedrate + " Y" + feedrate + "\n"); // set max feedrate
        out.write("M204 S" + accel + "\n"); // set start acceleration
        int jerk = settings.getInteger(PlotterSettings.JERK);
        out.write("M205 X" + jerk + " Y" + jerk + "\n"); // set jerk
	}
}
