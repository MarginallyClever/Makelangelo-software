package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.makelangelo.makeart.TransformedImage;
import com.marginallyclever.makelangelo.makeart.imageconverter.SelectImageConverterPanel;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.preview.RenderListener;
import com.marginallyclever.makelangelo.turtle.Pen;
import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.makelangelo.turtle.TurtleLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.event.EventListenerList;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.io.FileInputStream;

/**
 * LoadFilePanel is a JPanel that provides a user interface for selecting and loading files.
 * It allows users to load specific files, supports handling image and turtle files,
 * and integrates with a rendering system through the RenderListener interface.
 */
public class LoadFilePanel extends JPanel implements RenderListener {
	private static final Logger logger = LoggerFactory.getLogger(LoadFilePanel.class);
	public static final String COMMAND_TURTLE = "turtle";
	private final Paper myPaper;
	private final Pen myPen;
	private final TurtleLoader [] extraLoaders;
	private final JButton bChoose = new JButton(Translator.get("Open"));
	private final OpenFileChooser openFileChooser;
	private final JLabel selectedFilename = new JLabel();
	private SelectImageConverterPanel myConvertImage;
	private RenderListener mySubRenderListener;
	private JDialog parent;

	/**
	 * Create a panel that allows the user to select a file to load.
	 * @param paper the paper to use for the turtle.
	 * @param pen the pen to use when converting images.
	 * @param filename the filename to pre-select in the file chooser.
	 * @param extraLoaders file formats to support in addition to those in {@link TurtleFactory}.
	 */
	public LoadFilePanel(Paper paper,Pen pen,String filename,TurtleLoader... extraLoaders) {
		super(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(5,5,5,5));

		myPaper = paper;
		myPen = pen;
		this.extraLoaders = extraLoaders;
		openFileChooser = new OpenFileChooser(this,extraLoaders);
		add(getFileSelectionPanel(filename),BorderLayout.NORTH);
		selectedFilename.setBorder(BorderFactory.createEmptyBorder(0,5,0,0));

		openFileChooser.setOpenListener(this::onNewFilenameChosen);
	}
	
	private JPanel getFileSelectionPanel(String previousFile) {
		JPanel panel = new JPanel(new BorderLayout());
		panel.add(bChoose,BorderLayout.WEST);
		panel.add(selectedFilename,BorderLayout.CENTER);
		
		selectedFilename.setText(previousFile);
		
		bChoose.addActionListener((e)-> openFileChooser.chooseFile());
		
		return panel;
	}

	private void stopExistingImageConverter() {
		if(myConvertImage!=null) {
			myConvertImage.loadingFinished();
			remove(myConvertImage);
		}
	}

	public boolean onNewFilenameChosen(String filename) {
		stopExistingImageConverter();
		if(filename.startsWith("\"") && filename.endsWith("\"")) {
			// probably copy/pasted from a windows explorer window, which adds quotes around the filename.
			filename = filename.substring(1,filename.length()-1);
		}
		selectedFilename.setText(filename);

		try {
			if (SelectImageConverterPanel.isFilenameForAnImage(filename)) {
				TransformedImage image = new TransformedImage( ImageIO.read(new FileInputStream(filename)) );
				myConvertImage = new SelectImageConverterPanel(myPaper, myPen, image);
				myConvertImage.addActionListener(this::notifyListeners);

				add(myConvertImage,BorderLayout.CENTER);

				myConvertImage.run();
				mySubRenderListener = myConvertImage;
				return true;
			} else {
				Turtle t = TurtleFactory.load(filename, extraLoaders);
				notifyListeners(new ActionEvent(t,0, COMMAND_TURTLE));
				if (parent != null) {
					parent.dispatchEvent(new WindowEvent(parent, WindowEvent.WINDOW_CLOSING));
				}
			}
		} catch(Exception e) {
			logger.error("Failed to load {}", filename, e);
			JOptionPane.showMessageDialog(this, e.getLocalizedMessage(), Translator.get("ErrorTitle"), JOptionPane.ERROR_MESSAGE);
		}
		return false;
	}

	@Override
	public void render(Graphics graphics) {
		if(mySubRenderListener !=null) mySubRenderListener.render(graphics);
	}

	public void setParent(JDialog parent) {
		this.parent = parent;
	}

	public void loadingFinished() {
		logger.debug("loadingFinished()");
		if(myConvertImage!=null) {
			myConvertImage.loadingFinished();
		}
	}

	// OBSERVER PATTERN

	private final EventListenerList listeners = new EventListenerList();

	public void addActionListener(ActionListener a) {
		listeners.add(ActionListener.class,a);
	}
	
	public void removeActionListener(ActionListener a) {
		listeners.remove(ActionListener.class,a);
	}
	
	private void notifyListeners(ActionEvent e) {
		for( ActionListener a : listeners.getListeners(ActionListener.class) ) {
			a.actionPerformed(e);
		}
	}
}
