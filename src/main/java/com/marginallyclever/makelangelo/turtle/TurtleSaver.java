package com.marginallyclever.makelangelo.turtle;


import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.OutputStream;

/**
 * Save a {@link Turtle} to a file.
 */
public interface TurtleSaver {
	FileNameExtensionFilter getFileNameFilter();

	/**
	 * Save a turtle to a stream
	 * @param outputStream destination of path
	 * @param turtle source of path
	 * @return true if save successful.
	 * @throws Exception if save failed.
	 */
	boolean save(OutputStream outputStream,Turtle turtle) throws Exception;
}
