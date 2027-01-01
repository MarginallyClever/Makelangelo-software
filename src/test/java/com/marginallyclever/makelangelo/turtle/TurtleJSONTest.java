package com.marginallyclever.makelangelo.turtle;

import com.marginallyclever.makelangelo.makeart.io.TurtleFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

public class TurtleJSONTest {
    @TempDir
    Path folder;

    private static Turtle makeTurtle() {
        Random random = new Random(1);
        Turtle turtle = new Turtle(new Color(10,20,30,40),0.3);
        for(int i=0;i<20;++i) {
            turtle.setStroke(new Color(random.nextInt(),true), 0.1+random.nextDouble());
            turtle.jumpTo(random.nextGaussian()*500,random.nextGaussian()*1e-9);
            for(int j=0;j<50;++j) turtle.moveTo(random.nextGaussian()*500,random.nextGaussian()/3);
        }
        turtle.setAngle(33.3);
        return turtle;
    }

    /**
     * {@link Turtle#equals} does not compare the color and diameter of each layer, so do that here.
     */
    private static void assertIdentical(Turtle a, Turtle b) {
        Assertions.assertEquals(a,b);
        Assertions.assertEquals(a.getLayers().size(),b.getLayers().size());
        for(int i=0;i<a.getLayers().size();++i) {
            var la = a.getLayers().get(i);
            var lb = b.getLayers().get(i);
            Assertions.assertEquals(la.getColor(),lb.getColor());
            Assertions.assertEquals(la.getDiameter(),lb.getDiameter());
        }
    }

    private static Turtle roundTrip(Turtle turtle) {
        // through text, as it would be in a file.
        return TurtleJSON.fromJSON(new JSONObject(TurtleJSON.toJSON(turtle).toString()));
    }

    @Test
    public void nothingIsLost() {
        Turtle before = makeTurtle();
        Turtle after = roundTrip(before);
        Assertions.assertNotSame(before,after);
        assertIdentical(before,after);
    }

    @Test
    public void blankTurtle() {
        assertIdentical(new Turtle(),roundTrip(new Turtle()));
    }

    @Test
    public void drawingContinuesWhereItLeftOff() {
        Turtle before = makeTurtle();
        Assertions.assertFalse(before.isUp());
        Turtle after = roundTrip(before);
        before.forward(10);
        after.forward(10);
        assertIdentical(before,after);
    }

    @Test
    public void numbersJSONCannotWriteDoNotPreventSaving() {
        Turtle turtle = new Turtle();
        turtle.jumpTo(1,2);
        turtle.moveTo(Double.NaN,3);
        Turtle after = roundTrip(turtle);
        var line = after.getLayers().getFirst().getFirst();
        Assertions.assertEquals(2,line.size());
        Assertions.assertTrue(Double.isNaN(line.get(1).x));
        Assertions.assertEquals(3,line.get(1).y);
    }

    @Test
    public void newerVersionsAndOtherFilesAreRefused() {
        JSONObject json = TurtleJSON.toJSON(makeTurtle());
        json.put("version",TurtleJSON.VERSION+1);
        Assertions.assertThrows(JSONException.class,()->TurtleJSON.fromJSON(json));
        Assertions.assertThrows(JSONException.class,()->TurtleJSON.fromJSON(new JSONObject()));
    }

    @Test
    public void saveAndLoadFile() throws Exception {
        String filename = folder.resolve("test.turtle").toString();
        Turtle before = makeTurtle();
        TurtleFactory.save(before,filename);
        Assertions.assertTrue(Files.size(Path.of(filename))>0);
        assertIdentical(before,TurtleFactory.load(filename));
    }
}
