package com.marginallyclever.makelangelo.makeart.imageconverter;

import com.marginallyclever.makelangelo.Translator;
import com.marginallyclever.makelangelo.makeart.TransformedImage;
import com.marginallyclever.makelangelo.paper.Paper;
import com.marginallyclever.makelangelo.turtle.Pen;
import com.marginallyclever.makelangelo.turtle.Turtle;
import com.marginallyclever.util.PreferencesHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

/**
 * The spiral pulse converters make dense lines that nearly overlap themselves.  Cropping must not lose them.
 */
public class SpiralPulseCropTest {
    @BeforeAll
    public static void beforeAll() {
        PreferencesHelper.start();
        Translator.start();
    }

    private static Turtle convert(ImageConverter converter, double diameter) throws IOException {
        Turtle[] result = new Turtle[1];
        converter.setPen(new Pen(diameter));
        converter.addImageConverterListener(new ImageConverterListener() {
            @Override
            public void onRestart(ImageConverter panel) {}

            @Override
            public void onConvertFinished(Turtle turtle) {
                result[0] = turtle;
            }
        });
        converter.start(new Paper(), new TransformedImage(ImageIO.read(new File("src/test/resources/test.png"))));
        return result[0];
    }

    private static void assertDenseAndInsideMargin(Turtle turtle) {
        Assertions.assertTrue(turtle.countPoints() > 100000, "only " + turtle.countPoints() + " points");
        var margin = new Paper().getMarginRectangle();
        var bounds = turtle.getBounds();
        Assertions.assertTrue(bounds.getMinX() >= margin.getMinX() && bounds.getMaxX() <= margin.getMaxX() + 1e-9);
        Assertions.assertTrue(bounds.getMinY() >= margin.getMinY() && bounds.getMaxY() <= margin.getMaxY() + 1e-9);
        // the spiral reaches most of the way across the paper.
        Assertions.assertTrue(bounds.getWidth() > margin.getWidth() * 0.9);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.8, 1.0, 1.3})
    public void spiralPulse(double diameter) throws IOException {
        assertDenseAndInsideMargin(convert(new Converter_SpiralPulse(), diameter));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.8, 1.0, 1.3})
    public void spiralPulseCMYK(double diameter) throws IOException {
        assertDenseAndInsideMargin(convert(new Converter_SpiralPulseCMYK(), diameter));
    }
}
