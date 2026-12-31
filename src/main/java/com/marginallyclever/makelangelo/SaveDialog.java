package com.marginallyclever.makelangelo;

import com.marginallyclever.makelangelo.makeart.io.TurtleFactory;
import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.makelangelo.turtle.TurtleSaver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;

/**
 * Asks the user where to save a {@link Turtle}, and in what format.
 */
public class SaveDialog {
	private static final Logger logger = LoggerFactory.getLogger(SaveDialog.class);

	/**
	 * @param t the turtle to save
	 * @param parent the parent window for the file dialog.
	 * @param extraSavers file formats to offer in addition to those in {@link TurtleFactory}.
	 * @throws Exception if saving the file fails.
	 */
	public void run(Turtle t, Window parent, TurtleSaver... extraSavers) throws Exception {
		// the shared file chooser remembers the last path used.
		JFileChooser shared = TurtleFactory.getSaveFileChooser();
		JFileChooser fc = TurtleFactory.createSaveFileChooser(extraSavers);
		fc.setCurrentDirectory(shared.getCurrentDirectory());

		if (fc.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
			String selectedFile = fc.getSelectedFile().getAbsolutePath();
			logger.debug("File selected by user: {}", selectedFile);
			shared.setCurrentDirectory(fc.getCurrentDirectory());
			TurtleFactory.save(t, selectedFile, extraSavers);
		}
	}
}
