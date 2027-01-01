package com.marginallyclever.makelangelo;

import com.marginallyclever.makelangelo.makeart.io.TurtleFactory;
import com.marginallyclever.makelangelo.makeart.turtletool.TrimTurtle;
import com.marginallyclever.makelangelo.plotter.Plotter;
import com.marginallyclever.makelangelo.plotter.gcode.SaveGCode;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Asks the user where to save gcode, and whether to split it into one file per tool change.
 */
public class SaveGCodeDialog {
	private static final Logger logger = LoggerFactory.getLogger(SaveGCodeDialog.class);

	private final JFileChooser fc = new JFileChooser();

	public SaveGCodeDialog() {
		fc.addChoosableFileFilter(SaveGCode.FILTER);
		// do not allow wild card (*.*) file extensions
		fc.setAcceptAllFileFilterUsed(false);
	}

	/**
	 * Run the save dialog and save the file if the user approves.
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
			SaveGCode saver = new SaveGCode(plotter.getSettings(), plotter.getPaper());

			int count = skinnyTurtle.getLayers().size();
			if(count>1 && userWantsSeparateFiles(count,parent)) {
				saver.saveSeparateFiles(fileWithExtension, skinnyTurtle);
			} else {
				saver.saveOneFile(fileWithExtension, skinnyTurtle);
			}
		}

		fc2.setCurrentDirectory(fc.getCurrentDirectory());
	}

	/**
	 * Offer to split the gcode file into one file per tool change, which is probably one per color.
	 * @param count number of tool changes detected
	 * @param parent the parent frame for the confirmation dialog.
	 * @return true to split, false to keep one file.
	 */
	private boolean userWantsSeparateFiles(int count, JFrame parent) {
		String title = Translator.get("SaveGCode.splitGCodeTitle");
		String query = Translator.get("SaveGCode.splitGCodeQuestion",new String[]{Integer.toString(count)});
		return JOptionPane.showConfirmDialog(parent, query, title, JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
	}

	private String addExtension(String name, String [] extensions) {
		for( String e : extensions ) {
			if(FilenameUtils.getExtension(name).equalsIgnoreCase(e)) return name;
		}
		return name + "." + extensions[0];
	}
}
