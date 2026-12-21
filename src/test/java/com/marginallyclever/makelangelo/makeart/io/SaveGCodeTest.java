package com.marginallyclever.makelangelo.makeart.io;

import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.makelangelo.makeart.turtletool.TrimTurtle;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.plotter.Plotter;
import com.marginallyclever.makelangelo.plotter.plottersettings.PlotterSettings;
import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.stream.Collectors;

import static com.marginallyclever.makelangelo.makeart.io.LoadHelper.readFile;
import static com.marginallyclever.makelangelo.makeart.io.SaveHelper.multiColorsMoves;
import static com.marginallyclever.makelangelo.makeart.io.SaveHelper.simpleMoves;

class SaveGCodeTest {
    private Plotter plotter;
    private PlotterSettings settings;

    @BeforeAll
    public static void beforeAll() {
        PreferencesHelper.start();
        Translator.start();
    }

    @BeforeEach
    public void beforeEach() {
        plotter = new Plotter();
        settings = plotter.getSettings();
        settings.load("Makelangelo 5");
    }

    @Test
    public void saveTurtle() throws Exception {
        verifySavedFile(simpleMoves(), "/gcode/save_simple_move.gcode");
    }

    @Test
    public void saveMultiColorOneFile() throws Exception {
        verifySavedFile(multiColorsMoves(), "/gcode/save_multi_colors.gcode");
    }

    @Test
    public void saveWithChangedAccelerationAndFeedRate() throws Exception {
        var accel = settings.getDouble(PlotterSettings.MAX_ACCELERATION);
        var draw = settings.getDouble(PlotterSettings.FEED_RATE_DRAW);
        var travel = settings.getDouble(PlotterSettings.FEED_RATE_TRAVEL);

        settings.setDouble(PlotterSettings.MAX_ACCELERATION, 500);
        settings.setDouble(PlotterSettings.FEED_RATE_DRAW,125);
        settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL,250);

        try {
            verifySavedFile(simpleMoves(), "/gcode/changed_rates.gcode");
        } finally {
            // in case future settings save as soon as a value is changed, which would be wierd.
            settings.setDouble(PlotterSettings.MAX_ACCELERATION, accel);
            settings.setDouble(PlotterSettings.FEED_RATE_DRAW,draw);
            settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL,travel);
        }
    }

    @Test
    public void saveUsesMachineCoordinatesAndProtectsGeneratedMovesFromRelativeMode() throws Exception {
        settings.setDouble(PlotterSettings.LIMIT_LEFT, -100);
        settings.setDouble(PlotterSettings.LIMIT_RIGHT, 100);
        settings.setDouble(PlotterSettings.LIMIT_BOTTOM, -200);
        settings.setDouble(PlotterSettings.LIMIT_TOP, 200);
        settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 0);
        settings.setString(PlotterSettings.START_GCODE, "G91");
        settings.setString(PlotterSettings.END_GCODE, "G91");
        settings.setString(PlotterSettings.PEN_UP_GCODE, "G91");
        settings.setString(PlotterSettings.PEN_DOWN_GCODE, "G91");
        Paper paper = new Paper();
        paper.setPaperSize(200, 400, 0, 0);

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new SaveGCode().save(output, simpleMoves(), settings, paper);
        String gcode = output.toString(StandardCharsets.UTF_8);

        Assertions.assertTrue(gcode.contains(";MINX:85.000\n;MINY:-207.000"));
        Assertions.assertTrue(gcode.contains(";MAXX:112.000\n;MAXY:-182.000"));
        Assertions.assertTrue(gcode.contains("G90\nG0 X85.000 Y-207.000"));
        Assertions.assertTrue(gcode.contains("G90\nG1 X103.000 Y-196.000"));
        Assertions.assertTrue(gcode.contains(";Start of user gcode\nG91\n;End of user gcode"));
    }

    @Test
    public void positionMotionMapChangesAndSegmentsTravelAndDrawMoves() throws Exception {
        settings.setInteger(PlotterSettings.STARTING_POS_INDEX, 4);
        settings.setDouble(PlotterSettings.FEED_RATE_TRAVEL, 3000);
        settings.setDouble(PlotterSettings.FEED_RATE_DRAW, 5400);
        settings.setDouble(PlotterSettings.MAX_ACCELERATION, 3000);
        settings.setBoolean(PlotterSettings.POSITION_MOTION_ENABLED, true);
        double[] percentages = new double[9];
        Arrays.fill(percentages, 50);
        settings.setDoubleArray(PlotterSettings.POSITION_SPEED_PERCENTAGES, percentages);
        settings.setDoubleArray(PlotterSettings.POSITION_ACCELERATION_PERCENTAGES, percentages);

        Turtle turtle = new Turtle();
        turtle.jumpTo(-100, 0);
        turtle.moveTo(100, 0);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new SaveGCode().save(output, turtle, settings, new Paper());
        String gcode = output.toString(StandardCharsets.UTF_8);

        Assertions.assertTrue(gcode.contains("M203 X2700.0 Y2700.0"));
        Assertions.assertTrue(gcode.contains("G0 X-100.000 Y0.000 F1500.000"));
        Assertions.assertTrue(gcode.contains("G1 X-75.000 Y0.000 F2700.000"));
        Assertions.assertTrue(gcode.contains("M204 S1500.000"));
        Assertions.assertTrue(gcode.contains("G1 X100.000 Y0.000 F2700.000"));
    }

    private void verifySavedFile(Turtle turtle, String expectedFilename) throws Exception {
        // given
        SaveGCode saveGCode = new SaveGCode();

        File fileTemp = File.createTempFile("unit", null);
        // no need for a try/finally to delete a temp file.

        settings.setString(PlotterSettings.START_GCODE,"M300\nM200");
        settings.setString(PlotterSettings.END_GCODE,"M400\nM200");
        settings.setDouble(PlotterSettings.PEN_ANGLE_UP_TIME,50);
        settings.setDouble(PlotterSettings.PEN_ANGLE_DOWN_TIME,50);

        // when
        saveGCode.saveOneFile(fileTemp.getAbsolutePath(), turtle, plotter);
        // then
        compareExpectedToActual(expectedFilename, fileTemp);
    }

    private void compareExpectedToActual(String expectedFilename, File fileTemp) throws IOException {
        List<String> expected1 = splitAndFilterForTest(readFile(expectedFilename));
        List<String> actual1 = splitAndFilterForTest(
                new Scanner(new FileInputStream(fileTemp), StandardCharsets.UTF_8)
                        .useDelimiter("\\A")
                        .next());
        //actual.forEach(System.out::println);
        //assertIterableEquals(expected, actual);*/
        // merge contents of expected1 into a single string
        String actual = String.join("\n", actual1);
        String expected = String.join("\n", expected1);
        Assertions.assertEquals(expected,actual);
    }

    @Test
    public void saveMultiColorManyFile() throws Exception {
        // given
        Turtle turtle = multiColorsMoves();
        SaveGCode saveGCode = new SaveGCode();

        List<String> files = null;

        File fileTemp = File.createTempFile("unit", null);

        try {
            Plotter plotter = new Plotter();
            PlotterSettings settings = plotter.getSettings();
            settings.load("Makelangelo 5");
            settings.setString(PlotterSettings.START_GCODE,"M300\nM200");
            settings.setString(PlotterSettings.END_GCODE,"M400\nM200");
            settings.setDouble(PlotterSettings.PEN_ANGLE_UP_TIME,50);
            settings.setDouble(PlotterSettings.PEN_ANGLE_DOWN_TIME,50);

            // when
            files = saveGCode.saveSeparateFiles(fileTemp.getAbsolutePath(), turtle, plotter);
            // then
            compareExpectedToActual("/gcode/save_multi_colors-1.gcode", new File(files.get(0)));
            compareExpectedToActual("/gcode/save_multi_colors-2.gcode", new File(files.get(1)));
        } finally {
            fileTemp.delete();
            if (files != null) {
                for (String absolutePath : files) {
                    (new File(absolutePath)).delete();
                }
            }
        }
    }

    private List<String> splitAndFilterForTest(String fileContent) {
        return Arrays.stream(fileContent.split("\\r?\\n"))
                .filter(line -> !line.matches("; 2.* at ..:.*") && !line.matches(";Generated with.*"))
                .collect(Collectors.toList());
    }

    @Test
    public void testSaveSubsectionOfFile() throws Exception {
        // given
        Turtle before = multiColorsMoves();

        SaveGCode saveGCode = new SaveGCode();
        var after = TrimTurtle.run(before, 9, 20);

        File fileTemp = File.createTempFile("unit", ".gcode");
        Plotter plotter = new Plotter();
        PlotterSettings settings = plotter.getSettings();
        settings.setDouble(PlotterSettings.PEN_ANGLE_UP_TIME,50);
        settings.setDouble(PlotterSettings.PEN_ANGLE_DOWN_TIME,50);

        saveGCode.saveOneFile(fileTemp.getAbsolutePath(), after, plotter);
        compareExpectedToActual("/gcode/save_subsection.gcode", fileTemp);
    }
}