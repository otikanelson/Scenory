package com.example.scenory.drawing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

import com.example.scenory.enums.DrawingTool;

/**
 * The picture being drawn on, at the project's exact size.
 *
 * Drawing happens here rather than on a JavaFX Canvas for two reasons. The result
 * is the same on every screen, whatever its display scaling, so a drawing never gets
 * blurrier from being saved and reopened. And the page stays transparent where
 * nothing is drawn, which is what lets the previous frame show through underneath.
 *
 * This class knows nothing about the screen: every method that changes the page
 * returns the rectangle that changed, and the caller redraws it.
 */
public class Artboard {

    /** One finished change: where it is, and the pixels there before and after. */
    public record Edit(int x, int y, int width, int height, int[] before, int[] after) { }

    private static final Rectangle NOTHING = new Rectangle();

    private final int width;
    private final int height;

    /** What the user sees. */
    private final BufferedImage page;
    private final int[] pagePixels;

    /** The stroke in progress, on its own so that see-through strokes don't darken where they overlap themselves. */
    private final BufferedImage layer;
    private final int[] layerPixels;

    /** The page as it was before the stroke began. */
    private final int[] beforePixels;

    private DrawingTool tool;
    private double size;
    private int opacity256;
    private Color color;
    private boolean drawing;
    private double startX, startY, lastX, lastY, middleX, middleY;
    private Rectangle shapeBounds = NOTHING;
    private Rectangle strokeBounds = NOTHING;

    public Artboard(int width, int height) {
        this.width = width;
        this.height = height;
        page = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        pagePixels = ((DataBufferInt) page.getRaster().getDataBuffer()).getData();
        layerPixels = ((DataBufferInt) layer.getRaster().getDataBuffer()).getData();
        beforePixels = new int[width * height];
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** The live page. Read it, don't draw on it. */
    public BufferedImage getPage() {
        return page;
    }

    /** The live page's pixels, row by row, as premultiplied ARGB. */
    public int[] getPixels() {
        return pagePixels;
    }

    public boolean isDrawing() {
        return drawing;
    }

    public boolean isBlank() {
        for (int pixel : pagePixels) {
            if (pixel != 0) {
                return false;
            }
        }
        return true;
    }

    /** Replaces the page with a picture, or with nothing when it is null. */
    public void load(BufferedImage picture) {
        drawing = false;
        Arrays.fill(pagePixels, 0);
        if (picture != null) {
            Graphics2D g = page.createGraphics();
            g.drawImage(picture, 0, 0, width, height, null);
            g.dispose();
        }
    }

    /** Puts pixels back, for undo and redo. */
    public void setPixels(int x, int y, int w, int h, int[] pixels) {
        for (int row = 0; row < h; row++) {
            System.arraycopy(pixels, row * w, pagePixels, (y + row) * width + x, w);
        }
    }

    // ---------------------------------------------------------------- strokes

    /** Starts a stroke. {@code opacity} runs from 0 to 1 and {@code rgb} is 0xRRGGBB. */
    public Rectangle beginStroke(DrawingTool tool, int rgb, double size, double opacity, double x, double y) {
        this.tool = tool;
        this.size = size;
        this.color = new Color(rgb & 0xFFFFFF);
        this.opacity256 = (int) Math.round(Math.max(0, Math.min(1, opacity)) * 256);
        System.arraycopy(pagePixels, 0, beforePixels, 0, pagePixels.length);
        Arrays.fill(layerPixels, 0);
        drawing = true;
        strokeBounds = NOTHING;
        shapeBounds = NOTHING;
        startX = lastX = middleX = x;
        startY = lastY = middleY = y;

        if (tool.isShape()) {
            return NOTHING;
        }
        // A click without a drag leaves a dot.
        return paint(new Ellipse2D.Double(x - size / 2, y - size / 2, size, size), true);
    }

    /** Carries the stroke on to a new point. {@code straight} keeps shapes regular (Shift is held). */
    public Rectangle continueStroke(double x, double y, boolean straight) {
        if (!drawing) {
            return NOTHING;
        }
        if (tool.isShape()) {
            return previewShape(x, y, straight);
        }
        // Curving through the midpoints turns the mouse's jumps into a smooth line.
        double nextMiddleX = (lastX + x) / 2;
        double nextMiddleY = (lastY + y) / 2;
        Rectangle changed = paint(
                new QuadCurve2D.Double(middleX, middleY, lastX, lastY, nextMiddleX, nextMiddleY), false);
        middleX = nextMiddleX;
        middleY = nextMiddleY;
        lastX = x;
        lastY = y;
        return changed;
    }

    /** Finishes the freehand line up to the last point. Call before {@link #endStroke()} and redraw the result. */
    public Rectangle finishLine() {
        if (!drawing || tool.isShape() || (middleX == lastX && middleY == lastY)) {
            return NOTHING;
        }
        return paint(new Line2D.Double(middleX, middleY, lastX, lastY), false);
    }

    /** Ends the stroke. Returns what changed, or null when nothing did. */
    public Edit endStroke() {
        if (!drawing) {
            return null;
        }
        drawing = false;
        return createEdit(strokeBounds);
    }

    /** Clears the page. Returns what changed, or null when it was already blank. */
    public Edit clear() {
        System.arraycopy(pagePixels, 0, beforePixels, 0, pagePixels.length);
        Arrays.fill(pagePixels, 0);
        return createEdit(new Rectangle(0, 0, width, height));
    }

    private Rectangle previewShape(double x, double y, boolean straight) {
        double dx = x - startX;
        double dy = y - startY;
        if (straight) {
            if (tool == DrawingTool.LINE) {
                // Snap to the nearest 45 degrees.
                double angle = Math.round(Math.atan2(dy, dx) / (Math.PI / 4)) * (Math.PI / 4);
                double length = Math.hypot(dx, dy);
                dx = Math.cos(angle) * length;
                dy = Math.sin(angle) * length;
            } else {
                double side = Math.max(Math.abs(dx), Math.abs(dy));
                dx = Math.copySign(side, dx);
                dy = Math.copySign(side, dy);
            }
        }
        double left = Math.min(startX, startX + dx);
        double top = Math.min(startY, startY + dy);
        Shape shape = switch (tool) {
            case RECTANGLE -> new Rectangle2D.Double(left, top, Math.abs(dx), Math.abs(dy));
            case CIRCLE -> new Ellipse2D.Double(left, top, Math.abs(dx), Math.abs(dy));
            default -> new Line2D.Double(startX, startY, startX + dx, startY + dy);
        };

        // Rub out the previous preview, then draw the new one.
        Rectangle old = shapeBounds;
        clearLayer(old);
        shapeBounds = NOTHING;
        composite(old);
        Rectangle changed = paint(shape, false);
        shapeBounds = changed;
        return union(old, changed);
    }

    /** Draws a shape on the stroke layer and blends the area it touched into the page. */
    private Rectangle paint(Shape shape, boolean filled) {
        Graphics2D g = layer.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(color);
        if (filled) {
            g.fill(shape);
        } else {
            int join = tool == DrawingTool.RECTANGLE ? BasicStroke.JOIN_MITER : BasicStroke.JOIN_ROUND;
            g.setStroke(new BasicStroke((float) size, BasicStroke.CAP_ROUND, join));
            g.draw(shape);
        }
        g.dispose();

        Rectangle2D b = shape.getBounds2D();
        double margin = size + 2;
        Rectangle changed = clip(b.getX() - margin, b.getY() - margin,
                b.getMaxX() + margin, b.getMaxY() + margin);
        composite(changed);
        strokeBounds = union(strokeBounds, changed);
        return changed;
    }

    private void clearLayer(Rectangle r) {
        for (int y = r.y; y < r.y + r.height; y++) {
            Arrays.fill(layerPixels, y * width + r.x, y * width + r.x + r.width, 0);
        }
    }

    /** page = the page before the stroke, with the stroke layer over it (or rubbed out by it). */
    private void composite(Rectangle r) {
        boolean erasing = tool == DrawingTool.ERASER;
        for (int y = r.y; y < r.y + r.height; y++) {
            for (int i = y * width + r.x, end = i + r.width; i < end; i++) {
                int stroke = scale(layerPixels[i], opacity256);
                int keep = 255 - (stroke >>> 24);
                int below = scale(beforePixels[i], keep + (keep >>> 7));
                pagePixels[i] = erasing ? below : stroke + below;
            }
        }
    }

    /** Multiplies all four parts of a premultiplied colour by {@code amount} / 256. */
    private static int scale(int argb, int amount) {
        int even = ((argb & 0x00FF00FF) * amount >>> 8) & 0x00FF00FF;
        int odd = ((argb >>> 8 & 0x00FF00FF) * amount) & 0xFF00FF00;
        return even | odd;
    }

    private Edit createEdit(Rectangle r) {
        if (r.isEmpty()) {
            return null;
        }
        int[] before = new int[r.width * r.height];
        int[] after = new int[r.width * r.height];
        for (int row = 0; row < r.height; row++) {
            int from = (r.y + row) * width + r.x;
            System.arraycopy(beforePixels, from, before, row * r.width, r.width);
            System.arraycopy(pagePixels, from, after, row * r.width, r.width);
        }
        return Arrays.equals(before, after) ? null : new Edit(r.x, r.y, r.width, r.height, before, after);
    }

    private Rectangle clip(double left, double top, double right, double bottom) {
        int x0 = (int) Math.max(0, Math.floor(left));
        int y0 = (int) Math.max(0, Math.floor(top));
        int x1 = (int) Math.min(width, Math.ceil(right));
        int y1 = (int) Math.min(height, Math.ceil(bottom));
        return x1 <= x0 || y1 <= y0 ? NOTHING : new Rectangle(x0, y0, x1 - x0, y1 - y0);
    }

    private static Rectangle union(Rectangle a, Rectangle b) {
        if (a.isEmpty()) {
            return b;
        }
        return b.isEmpty() ? a : a.union(b);
    }
}
