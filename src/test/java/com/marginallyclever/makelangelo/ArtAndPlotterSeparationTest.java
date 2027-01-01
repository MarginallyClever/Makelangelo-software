package com.marginallyclever.makelangelo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Making art and plotting art are separate jobs that meet at {@link com.marginallyclever.makelangelo.turtle.Turtle},
 * {@link com.marginallyclever.makelangelo.turtle.Pen}, and {@link com.marginallyclever.makelangelo.paper.Paper}.
 * Neither may depend on the other.  Code that needs both belongs in the application.
 */
public class ArtAndPlotterSeparationTest {
    private static final Path ROOT = Path.of("src/main/java/com/marginallyclever/makelangelo");
    private static final String PACKAGE = "com.marginallyclever.makelangelo.";

    @Test
    public void artDoesNotDependOnPlotter() throws IOException {
        assertNoMentions(List.of("makeart", "donatelloimpl"), List.of("plotter."));
    }

    @Test
    public void plotterDoesNotDependOnArt() throws IOException {
        assertNoMentions(List.of("plotter"), List.of("makeart.", "donatelloimpl."));
    }

    @Test
    public void sharedDependsOnNeither() throws IOException {
        // turtle/turtlerenderer is part of the preview, which shows both.
        assertNoMentions(List.of("turtle/Turtle.java", "turtle/Pen.java", "turtle/StrokeLayer.java",
                "turtle/TurtleLoader.java", "turtle/TurtleSaver.java", "paper"),
                List.of("plotter.", "makeart.", "donatelloimpl."));
    }

    private void assertNoMentions(List<String> sources, List<String> forbidden) throws IOException {
        List<String> found = new ArrayList<>();
        for (String source : sources) {
            try (var paths = Files.walk(ROOT.resolve(source))) {
                List<Path> files = paths.filter(p -> p.toString().endsWith(".java")).toList();
                assertFalse(files.isEmpty(), "nothing to check in " + source);
                for (Path file : files) {
                    String text = Files.readString(file);
                    for (String f : forbidden) {
                        if (text.contains(PACKAGE + f)) found.add(file + " mentions " + f);
                    }
                }
            }
        }
        assertEquals(List.of(), found);
    }
}
