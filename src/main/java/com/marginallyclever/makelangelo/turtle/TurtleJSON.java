package com.marginallyclever.makelangelo.turtle;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import javax.annotation.Nonnull;
import javax.vecmath.Point2d;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * <p>Converts a {@link Turtle} to and from JSON without losing anything: every layer, line, and point, and the state of
 * the pen.  Nothing here depends on a plotter.</p>
 * <pre>{
 *   "version": 1,
 *   "pen": { "x":0, "y":0, "angle":0, "up":true, "color":"#000000ff", "diameter":1 },
 *   "layers": [
 *     { "color":"#ff0000ff", "diameter":0.8, "lines":[ [x0,y0,x1,y1,...], ... ] }
 *   ]
 * }</pre>
 * <p>Distances are in mm.  Colors are #RRGGBBAA.  The points in a line are a single list of numbers because drawings
 * can have millions of points.  JSON has no way to write NaN or infinity, so they are written as null and read as
 * NaN.</p>
 */
public final class TurtleJSON {
    /**
     * Increase this when an older version of the app would misunderstand the new format.
     */
    public static final int VERSION = 1;

    private TurtleJSON() {}

    public static @Nonnull JSONObject toJSON(@Nonnull Turtle turtle) throws JSONException {
        turtle.lock();
        try {
            JSONObject pen = new JSONObject();
            pen.put("x", number(turtle.getX()));
            pen.put("y", number(turtle.getY()));
            pen.put("angle", number(turtle.getAngle()));
            pen.put("up", turtle.isUp());
            putStroke(pen, turtle.getColor(), turtle.getDiameter());

            JSONArray layers = new JSONArray();
            for(StrokeLayer layer : turtle.getLayers()) {
                layers.put(layerToJSON(layer));
            }

            JSONObject json = new JSONObject();
            json.put("version", VERSION);
            json.put("pen", pen);
            json.put("layers", layers);
            return json;
        } finally {
            turtle.unlock();
        }
    }

    /**
     * @param json the result of {@link #toJSON(Turtle)}
     * @return a new {@link Turtle}
     * @throws JSONException if the JSON is not a turtle, or was made by a newer version of this format.
     */
    public static @Nonnull Turtle fromJSON(@Nonnull JSONObject json) throws JSONException {
        int version = json.getInt("version");
        if(version > VERSION) {
            throw new JSONException("This turtle uses format version " + version
                    + " but this app only understands up to version " + VERSION + ".  Please update the app.");
        }

        List<StrokeLayer> layers = new ArrayList<>();
        JSONArray array = json.getJSONArray("layers");
        for(int i=0; i<array.length(); ++i) {
            layers.add(layerFromJSON(array.getJSONObject(i)));
        }

        JSONObject pen = json.getJSONObject("pen");
        Turtle turtle = new Turtle(getColor(pen), pen.getDouble("diameter"));
        turtle.setAngle(getNumber(pen.get("angle")));
        turtle.moveTo(getNumber(pen.get("x")), getNumber(pen.get("y")));
        if(!pen.getBoolean("up")) turtle.penDown();

        // replace the starting layer, and any line begun by lowering the pen.
        turtle.getLayers().clear();
        turtle.getLayers().addAll(layers);
        return turtle;
    }

    private static JSONObject layerToJSON(StrokeLayer layer) {
        JSONArray lines = new JSONArray();
        for(Line2d line : layer.getAllLines()) {
            JSONArray points = new JSONArray(line.size()*2);
            for(Point2d p : line) {
                points.put(number(p.x));
                points.put(number(p.y));
            }
            lines.put(points);
        }

        JSONObject json = new JSONObject();
        putStroke(json, layer.getColor(), layer.getDiameter());
        json.put("lines", lines);
        return json;
    }

    private static StrokeLayer layerFromJSON(JSONObject json) {
        StrokeLayer layer = new StrokeLayer(getColor(json), json.getDouble("diameter"));
        JSONArray lines = json.getJSONArray("lines");
        for(int i=0; i<lines.length(); ++i) {
            JSONArray points = lines.getJSONArray(i);
            if(points.length() % 2 != 0) {
                throw new JSONException("Line " + i + " has an x without a y.");
            }
            Line2d line = new Line2d();
            line.ensureCapacity(points.length()/2);
            for(int j=0; j<points.length(); j+=2) {
                line.add(new Point2d(getNumber(points.get(j)), getNumber(points.get(j+1))));
            }
            layer.add(line);
        }
        return layer;
    }

    private static void putStroke(JSONObject json, Color color, double diameter) {
        json.put("color", String.format("#%02x%02x%02x%02x",
                color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha()));
        json.put("diameter", diameter);
    }

    private static Color getColor(JSONObject json) {
        String text = json.getString("color");
        if(!text.matches("#[0-9a-fA-F]{8}")) {
            throw new JSONException("Expected a color like #RRGGBBAA but found '" + text + "'.");
        }
        long rgba = Long.parseLong(text.substring(1), 16);
        return new Color((int)(rgba >> 24) & 0xff, (int)(rgba >> 16) & 0xff, (int)(rgba >> 8) & 0xff, (int)rgba & 0xff);
    }

    private static Object number(double value) {
        return Double.isFinite(value) ? (Object)value : JSONObject.NULL;
    }

    private static double getNumber(Object value) {
        if(value == JSONObject.NULL) return Double.NaN;
        if(value instanceof Number n) return n.doubleValue();
        throw new JSONException("Expected a number but found '" + value + "'.");
    }
}
