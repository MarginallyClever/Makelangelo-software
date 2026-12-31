package com.marginallyclever.makelangelo.donatelloimpl;

import com.marginallyclever.makelangelo.Translator;
import org.apache.commons.io.FilenameUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;

/**
 * Graphs make art; they do not know about plotters, so nodes cannot read or write gcode.  Older graphs may still try.
 * This tells the user what to do instead.
 */
public class GCodeNotice {
    private static final Logger logger = LoggerFactory.getLogger(GCodeNotice.class);

    private String lastFilename;

    public static boolean isGCode(String filename) {
        String extension = FilenameUtils.getExtension(filename);
        return extension.equalsIgnoreCase("gcode") || extension.equalsIgnoreCase("ngc");
    }

    /**
     * Tell the user, at most once in a row per filename because nodes update often.
     * @param filename the gcode file the node was asked to use.
     * @param translationKey the message to display.
     */
    public void show(String filename, String translationKey) {
        if(filename.equals(lastFilename)) return;
        lastFilename = filename;

        String message = Translator.get(translationKey);
        logger.warn("{} ({})", message, filename);
        if(GraphicsEnvironment.isHeadless()) return;
        // nodes do not update on the Swing thread.
        SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(null, message, Translator.get("ErrorTitle"), JOptionPane.WARNING_MESSAGE));
    }
}
