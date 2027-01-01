package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.makelangelo.turtle.TurtleJSON;
import com.marginallyclever.makelangelo.turtle.TurtleLoader;
import org.json.JSONObject;
import org.json.JSONTokener;

import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Load a {@link Turtle} saved by {@link SaveTurtleJSON}.
 */
public class LoadTurtleJSON implements TurtleLoader {
    static final FileNameExtensionFilter FILTER = new FileNameExtensionFilter("Makelangelo drawing (turtle)", "turtle");

    @Override
    public FileNameExtensionFilter getFileNameFilter() {
        return FILTER;
    }

    @Override
    public boolean canLoad(String filename) {
        return filename.toLowerCase().endsWith(".turtle");
    }

    @Override
    public Turtle load(InputStream inputStream) throws Exception {
        var reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        return TurtleJSON.fromJSON(new JSONObject(new JSONTokener(reader)));
    }
}
