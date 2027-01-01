package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.makelangelo.turtle.TurtleJSON;
import com.marginallyclever.makelangelo.turtle.TurtleSaver;

import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.BufferedWriter;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

/**
 * Save a {@link Turtle} exactly as it is.
 * @see TurtleJSON
 */
public class SaveTurtleJSON implements TurtleSaver {
    @Override
    public FileNameExtensionFilter getFileNameFilter() {
        return LoadTurtleJSON.FILTER;
    }

    @Override
    public boolean save(OutputStream outputStream, Turtle turtle) throws Exception {
        var writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));
        TurtleJSON.toJSON(turtle).write(writer);
        writer.flush();
        return true;
    }
}
