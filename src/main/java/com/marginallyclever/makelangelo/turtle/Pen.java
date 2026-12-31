package com.marginallyclever.makelangelo.turtle;

/**
 * The drawing tool, as far as art is concerned.  This is how a hardware choice (line thickness) reaches an artistic
 * choice without the art needing to know which machine, if any, will plot it.
 * @param diameter the width of the line drawn by this pen, in mm.
 */
public record Pen(double diameter) {
    public static final Pen DEFAULT = new Pen(Turtle.DEFAULT_DIAMETER);
}
