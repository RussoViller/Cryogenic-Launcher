package com.russoviller.cryogenic.client.bridge;

import com.russoviller.cryogenic.client.api.CryoCanvas;

/**
 * Drawing layer: builds a compact list of operations sent to the Launcher on commit.
 * Ops separated by ';', fields by ','; text is escaped (\; \, \\).
 */
final class CanvasImpl implements CryoCanvas {
    private static final int MAX_OPS = 4000;
    private final String modId;
    private final String layer;
    private final StringBuilder ops = new StringBuilder(1024);
    private int count;

    CanvasImpl(String modId, String layer) {
        this.modId = modId;
        this.layer = layer;
    }

    private StringBuilder op(char kind) {
        if (ops.length() > 0) ops.append(';');
        count++;
        return ops.append(kind);
    }

    private static void num(StringBuilder sb, float v) {
        sb.append(',');
        if (v == (int) v) sb.append((int) v);
        else sb.append(Math.round(v * 10000f) / 10000f);
    }

    private static void hex(StringBuilder sb, int color) {
        sb.append(',').append(Integer.toHexString(color));
    }

    @Override
    public synchronized CryoCanvas line(float x1, float y1, float x2, float y2, int color, float widthDp) {
        if (count >= MAX_OPS) return this;
        StringBuilder sb = op('L');
        num(sb, x1); num(sb, y1); num(sb, x2); num(sb, y2); hex(sb, color); num(sb, widthDp);
        return this;
    }

    @Override
    public synchronized CryoCanvas rect(float x, float y, float w, float h, int color, float widthDp, float radiusDp) {
        if (count >= MAX_OPS) return this;
        StringBuilder sb = op('R');
        num(sb, x); num(sb, y); num(sb, w); num(sb, h); hex(sb, color); num(sb, widthDp); num(sb, radiusDp);
        return this;
    }

    @Override
    public synchronized CryoCanvas circle(float x, float y, float radiusDp, int color, float widthDp) {
        if (count >= MAX_OPS) return this;
        StringBuilder sb = op('C');
        num(sb, x); num(sb, y); num(sb, radiusDp); hex(sb, color); num(sb, widthDp);
        return this;
    }

    @Override
    public synchronized CryoCanvas text(float x, float y, String text, float sizeDp, int color, int align) {
        if (count >= MAX_OPS || text == null) return this;
        StringBuilder sb = op('T');
        num(sb, x); num(sb, y); num(sb, sizeDp); hex(sb, color); num(sb, align);
        sb.append(',');
        for (int i = 0; i < text.length() && i < 300; i++) {
            char c = text.charAt(i);
            if (c == ';' || c == ',' || c == '\\') sb.append('\\');
            sb.append(c);
        }
        return this;
    }

    @Override
    public synchronized CryoCanvas path(float[] points, int color, float widthDp, boolean closed) {
        if (count >= MAX_OPS || points == null || points.length < 4) return this;
        StringBuilder sb = op('P');
        hex(sb, color); num(sb, widthDp); num(sb, closed ? 1 : 0);
        int n = Math.min(points.length, 2000) & ~1;
        for (int i = 0; i < n; i++) num(sb, points[i]);
        return this;
    }

    @Override
    public synchronized void commit() {
        String frame = ops.toString();
        ops.setLength(0);
        count = 0;
        if (Bridge.link != null) Bridge.link.sendFrame(modId, layer, frame);
    }

    @Override
    public synchronized void clear() {
        ops.setLength(0);
        count = 0;
        if (Bridge.link != null) Bridge.link.sendFrame(modId, layer, "");
    }

    @Override
    public void setVisible(boolean visible) {
        if (Bridge.link != null) Bridge.link.sendLayerVisible(modId, layer, visible);
    }

    /** For tests. */
    synchronized String pending() {
        return ops.toString();
    }
}
