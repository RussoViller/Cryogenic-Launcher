package com.russoviller.cryogenic.client.api;

/**
 * API 4: a layer drawn by the Launcher over the game. Build a frame with the draw methods and
 * call {@link #commit()}: the layer shows that frame until the next commit (or {@link #clear()}).
 *
 * <p>Positions are normalized: x 0..1 from the left, y 0..1 from the top of the game window (use
 * {@link CryoCamera#project} to place things on world positions). Sizes (line width, text size,
 * radius of circles in dp) are in dp of the phone screen. Colors are ARGB (0xAARRGGBB).
 * Any thread.</p>
 */
public interface CryoCanvas {
    CryoCanvas line(float x1, float y1, float x2, float y2, int color, float widthDp);

    /** Rectangle outline (widthDp &gt; 0) or filled (widthDp = 0), with round corners (radiusDp). */
    CryoCanvas rect(float x, float y, float w, float h, int color, float widthDp, float radiusDp);

    /** Circle with a radius in dp, outline (widthDp &gt; 0) or filled (widthDp = 0). */
    CryoCanvas circle(float x, float y, float radiusDp, int color, float widthDp);

    /**
     * Text with its top-left (align 0), top-center (1) or top-right (2) at x,y. Bold with a soft
     * shadow. "\n" starts a new line (use it for HUD blocks: the line height follows the size).
     */
    CryoCanvas text(float x, float y, String text, float sizeDp, int color, int align);

    /** Polyline through the points {x0, y0, x1, y1, ...} (trails, shapes). */
    CryoCanvas path(float[] points, int color, float widthDp, boolean closed);

    /** Sends the frame built since the last commit. */
    void commit();

    /** Empties the layer on screen. */
    void clear();

    /** Hides/shows the whole layer without losing it. */
    void setVisible(boolean visible);
}
