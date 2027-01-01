package com.marginallyclever.makelangelo.donatelloimpl.nodes.turtle;

import com.marginallyclever.makelangelo.turtle.Turtle;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.awt.*;
import java.awt.image.BufferedImage;

public class PathImageMaskTest {
    /**
     * Mask lines that cross from the black half of an image to the white half.  Both outputs must keep the color and
     * diameter of every layer.
     */
    @Test
    public void keepsStrokes() {
        // black on the left, white on the right.
        var image = new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(50, 0, 50, 100);
        g.dispose();

        Turtle source = new Turtle(Color.RED, 0.5);
        source.jumpTo(-20, -10);
        source.moveTo(20, -10);
        source.setStroke(Color.BLUE, 2);
        source.jumpTo(-20, 10);
        source.moveTo(20, 10);

        var node = new PathImageMask();
        node.getPort("image").setValue(image);
        node.getPort("turtle").setValue(source);
        node.update();

        assertStrokesKept((Turtle) node.getPort("above").getValue());
        assertStrokesKept((Turtle) node.getPort("below").getValue());
    }

    private void assertStrokesKept(Turtle result) {
        var layers = result.getLayers();
        Assertions.assertEquals(2, layers.size());
        Assertions.assertEquals(Color.RED, layers.get(0).getColor());
        Assertions.assertEquals(0.5, layers.get(0).getDiameter());
        Assertions.assertEquals(Color.BLUE, layers.get(1).getColor());
        Assertions.assertEquals(2, layers.get(1).getDiameter());
        // each layer still holds its own line.
        Assertions.assertTrue(layers.get(0).getAllPoints().stream().allMatch(p -> p.y == -10));
        Assertions.assertTrue(layers.get(1).getAllPoints().stream().allMatch(p -> p.y == 10));
    }
}
