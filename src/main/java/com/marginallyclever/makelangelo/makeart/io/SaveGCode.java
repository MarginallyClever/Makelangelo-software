package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.convenience.helpers.StringHelper;
import com.marginallyclever.makelangelo.MakelangeloVersion;
import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.makelangelo.makeart.turtletool.TrimTurtle;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.Plotter;
import com.marginallyclever.makelangelo.plotter.plottercontrols.MarlinPlotterPanel;
import com.marginallyclever.makelangelo.plotter.plottercontrols.ProgramPanel;
import com.marginallyclever.makelangelo.plotter.plottersettings.MachineCoordinateTransform;
import com.marginallyclever.makelangelo.plotter.plottersettings.PositionDependentMotion;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterProfile;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.makelangelo.turtle.Line2d;
import com.marginallyclever.makelangelo.turtle.StrokeLayer;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.vecmath.Point2d;
import java.awt.geom.Rectangle2D;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Save the {@link ProgramPanel} instruction buffer to a gcode file of the user's choosing.
 * Relies on {@link MarlinPlotterPanel} to translate the instructions into gcode.
 * @author Dan Royer
 * @since 7.28.0
 */
public class SaveGCode implements TurtleSaver {
	private static final Logger logger = LoggerFactory.getLogger(SaveGCode.class);

	private final JFileChooser fc = new JFileChooser();

	public SaveGCode() {
		FileNameExtensionFilter filter = new FileNameExtensionFilter("GCode", "gcode");
		fc.addChoosableFileFilter(filter);
		// do not allow wild card (*.*) file extensions
		fc.setAcceptAllFileFilterUsed(false);
	}

	public SaveGCode(String lastDir) {
		// remember the last path used, if any
		fc.setCurrentDirectory((lastDir==null?null : new File(lastDir)));
	}

    /**
     * <p>Run the save dialog and save the file if the user approves.</p>
     * <p>TODO why is this dialog all the way down in the SaveGCode class?  it should be in SaveFileAction, maybe.</p>
     * @param turtle the turtle to save
     * @param plotter the plotter that will translate the turtle to gcode.
     * @param parent the parent frame for the file dialog.
     * @param trimHead number of points to trim from the start of the turtle.
     * @param trimTail number of points to trim from the end of the turtle.
     * @throws Exception if saving the file fails.
     */
	public void run(Turtle turtle, Plotter plotter, JFrame parent, int trimHead, int trimTail) throws Exception {
		// make this file chooser remember the path used by the last file chooser.
		var fc2 = TurtleFactory.getSaveFileChooser();
		fc.setCurrentDirectory(fc2.getCurrentDirectory());

		if (fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
			String selectedFile = fc.getSelectedFile().getAbsolutePath();
			String fileWithExtension = addExtension(selectedFile,((FileNameExtensionFilter)fc.getFileFilter()).getExtensions());
			logger.debug("File selected by user: {}", fileWithExtension);

			Turtle skinnyTurtle = TrimTurtle.run(turtle, trimHead, trimTail);

			int count = countTurtleToolChanges(skinnyTurtle);
			if(count>1) {
				maybeSaveSeparateFiles(count,fileWithExtension, skinnyTurtle, plotter,parent);
			} else {
				saveOneFile(fileWithExtension, skinnyTurtle, plotter);
			}
		}

		fc2.setCurrentDirectory(fc.getCurrentDirectory());
	}

	/**
	 * Offer to split the gcode file into one file per tool change, which is probably one per color.
	 * @param count number of tool changes detected
	 * @param fileWithExtension the user's desired filename.
	 * @param turtle the source turtle containing many tool changes.
	 * @param plotter the plotter that will translate the turtle to gcode.
	 * @param parent the parent frame for the confirmation dialog.
	 * @throws Exception if saving the file fails.
	 */
	private void maybeSaveSeparateFiles(int count,String fileWithExtension, Turtle turtle, Plotter plotter, JFrame parent) throws Exception {
		String title = Translator.get("SaveGCode.splitGCodeTitle");
		String query = Translator.get("SaveGCode.splitGCodeQuestion",new String[]{Integer.toString(count)});
		int n = JOptionPane.showConfirmDialog(parent, query, title, JOptionPane.YES_NO_OPTION);
		if(n==JOptionPane.NO_OPTION) {
			saveOneFile(fileWithExtension, turtle, plotter);
		} else if(n==JOptionPane.YES_OPTION) {
			saveSeparateFiles(fileWithExtension, turtle, plotter);
		}
	}

	/**
	 * Splits a {@link Turtle} by tool changes and saves to one file per change.  Given a FILE.EXT it will generate
	 * FILE-1.EXT, FILE-2.EXT, ..., FILE-N.EXT as required.
	 * @param fileWithExtension the absolute path of the file to save
	 * @param turtle the turtle to split and save
	 * @param plotter the plotter reference for generating the gcode.
	 * @return a list of the names of each file created.
	 * @throws Exception
	 */
	protected List<String> saveSeparateFiles(String fileWithExtension, Turtle turtle, Plotter plotter) throws Exception {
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
			saveOneFile(newFileName,split,plotter);
			filesCreated.add(newFileName);
		}
		return filesCreated;
	}

	private int countTurtleToolChanges(Turtle turtle) {
		return turtle.getLayers().size();
	}

	private String addExtension(String name, String [] extensions) {
		for( String e : extensions ) {
			if(FilenameUtils.getExtension(name).equalsIgnoreCase(e)) return name;
		}
		
		return name + "." + extensions[0];
	}
		
	protected void saveOneFile(String filename, Turtle turtle, Plotter robot) throws Exception {
		logger.debug("saving...");
		try (FileOutputStream stream = new FileOutputStream(filename)) {
			save(stream, turtle, robot.getSettings(), robot.getPaper());
		}
		logger.debug("done.");
	}

	@Override
	public FileNameExtensionFilter getFileNameFilter() {
		return new FileNameExtensionFilter("GCode", "gcode");
	}

	/**
	 * Save a turtle to a stream
	 * @param outputStream destination of path
	 * @param turtle source of path
	 * @param settings plotter settings
	 * @return true if save successful.
	 * @throws Exception if save failed.
	 */
	@Override
	public boolean save(OutputStream outputStream, Turtle turtle, PlotterSettings settings) throws Exception {
		return save(outputStream, turtle, settings, null);
	}

	public boolean save(OutputStream outputStream, Turtle turtle, PlotterSettings settings, Paper paper) throws Exception {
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
