package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.makelangelo.turtle.TurtleLoader;
import com.marginallyclever.makelangelo.turtle.TurtleSaver;
import com.marginallyclever.makelangelo.turtle.Turtle;
import org.apache.commons.io.FilenameUtils;

import javax.annotation.Nonnull;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.InvalidParameterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.stream.Stream;

/**
 * Factory for creating {@link Turtle} objects from vector files and writing them to vector files.
 * <p>Everything here is plotter agnostic.  Callers that know about a plotter can supply extra loaders and savers.</p>
 * @author Dan Royer
 */
public class TurtleFactory {
	private static final TurtleLoader [] loaders = {
			new LoadAudio(),
			new LoadDXF(),
			new LoadFactorioMap(),
			new LoadOSM(),
			new LoadScratch2(),
			new LoadScratch3(),
			new LoadSVG(),
			new LoadTHR(),
			new LoadTurtleJSON()
	};
	
	private static final TurtleSaver [] savers = {
			new SaveBitmap("bmp",false),
			new SaveBitmap("gif",false),
			new SaveBitmap("jpg",false),
			new SaveBitmap("pio",false),
			new SaveBitmap("png",true),
			new SaveBitmap("tif",false),
			new SaveBitmap("webp",true),
			new SaveDXF(),
			new SaveSVG(),
			new SaveTHR(),
			new SaveTurtleJSON(),
	};

	private static JFileChooser fileChooserLoad = null;
	private static JFileChooser fileChooserSave = null;

	/**
	 * @return a shared file chooser that offers every plotter agnostic format.
	 */
	public static JFileChooser getLoadFileChooser() {
		if(fileChooserLoad ==null) {
			fileChooserLoad = createLoadFileChooser();
		}
		return fileChooserLoad;
	}

	/**
	 * @param extraLoaders file formats to offer in addition to the usual.
	 * @return a new file chooser
	 */
	public static JFileChooser createLoadFileChooser(TurtleLoader... extraLoaders) {
		JFileChooser chooser = new JFileChooser();
		// add formats
		getLoadExtensions(extraLoaders).forEach(chooser::addChoosableFileFilter);
		// no wild card filter, please.
		chooser.setAcceptAllFileFilterUsed(false);
		return chooser;
	}

	/**
	 * @return a shared file chooser that offers every plotter agnostic format.
	 */
	public static JFileChooser getSaveFileChooser() {
		if(fileChooserSave == null) {
			fileChooserSave = createSaveFileChooser();
		}
		return fileChooserSave;
	}

	/**
	 * @param extraSavers file formats to offer in addition to the usual.
	 * @return a new file chooser
	 */
	public static JFileChooser createSaveFileChooser(TurtleSaver... extraSavers) {
		JFileChooser chooser = new JFileChooser();
		// add formats
		getSaveExtensions(extraSavers).forEach(chooser::addChoosableFileFilter);
		// no wild card filter, please.
		chooser.setAcceptAllFileFilterUsed(false);

		chooser.addActionListener(e-> {
			if (!JFileChooser.APPROVE_SELECTION.equals(e.getActionCommand())) return;

			FileNameExtensionFilter filter = (FileNameExtensionFilter) chooser.getFileFilter();
			String extension = filter.getExtensions()[0];
			String filename = chooser.getSelectedFile().getName();
			if (!FilenameUtils.getExtension(filename).equalsIgnoreCase(extension)) {
				chooser.setSelectedFile(new java.io.File(chooser.getSelectedFile() + "." + extension));
			}
		});
		return chooser;
	}

	/**
	 * Load a {@link Turtle} from a file.
	 * @param filename the file to load
	 * @param extraLoaders file formats to support in addition to the usual.
	 * @return the loaded turtle
	 * @throws Exception if the format is not recognized or the file cannot be read.
	 */
	public static @Nonnull Turtle load(String filename, TurtleLoader... extraLoaders) throws Exception {
		if(filename == null || filename.trim().isEmpty()) {
			throw new InvalidParameterException("filename cannot be empty");
		}

		for( TurtleLoader loader : concat(loaders,extraLoaders) ) {
			if(isValidExtension(filename,loader.getFileNameFilter())) {
				try(FileInputStream in = new FileInputStream(filename)) {
					return loader.load(in);
				} catch(Exception e) {
					throw new Exception("could not load '" + filename + "'.", e);
				}
			}
		}
		throw new Exception("unrecognized format '" + filename + "'.");
	}

	private static <T> List<T> concat(T[] a, T[] b) {
		return Stream.concat(Arrays.stream(a),Arrays.stream(b)).toList();
	}

	private static boolean isValidExtension(String filename, FileNameExtensionFilter filter) {
		filename = filename.toLowerCase();
		String [] extensions = filter.getExtensions();
		for( String e : extensions ) {
			if(filename.endsWith(e.toLowerCase())) return true;
		}
		return false;
	}

	public static List<FileNameExtensionFilter> getLoadExtensions(TurtleLoader... extraLoaders) {
		List<FileNameExtensionFilter> filters = new ArrayList<>();
		for( TurtleLoader loader : concat(loaders,extraLoaders) ) {
			filters.add( loader.getFileNameFilter() );
		}
		return filters;
	}

	public static List<FileNameExtensionFilter> getSaveExtensions(TurtleSaver... extraSavers) {
		List<FileNameExtensionFilter> filters = new ArrayList<>();
		for( TurtleSaver saver : concat(savers,extraSavers) ) {
			filters.add( saver.getFileNameFilter() );
		}
		return filters;
	}

	/**
	 * Save a {@link Turtle} to a file.
	 * @param turtle the turtle to save
	 * @param filename the file to write.  The extension decides the format.
	 * @param extraSavers file formats to support in addition to the usual.
	 * @throws Exception if the format is not recognized or the file cannot be written.
	 */
	public static void save(Turtle turtle, String filename, TurtleSaver... extraSavers) throws Exception {
		if(filename == null || filename.trim().isEmpty()) throw new InvalidParameterException("filename cannot be empty");

		if(filename.lastIndexOf(".")==-1) throw new InvalidParameterException("filename must have an extension");
		String extension = filename.substring(filename.lastIndexOf("."));
		if(extension.isEmpty()) throw new InvalidParameterException("filename must have an extension");

		for (TurtleSaver saver : concat(savers,extraSavers)) {
			if(isValidExtension(filename,saver.getFileNameFilter())) {
				try (FileOutputStream out = new FileOutputStream(filename)) {
					saver.save(out, turtle);
					return;
				}
			}
		}

		throw new Exception("TurtleFactory could not save '"+filename+"' : invalid file format '" + extension + "'");
	}
}
