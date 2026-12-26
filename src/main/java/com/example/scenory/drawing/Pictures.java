package com.example.scenory.drawing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

/** Turns frames into pictures and back. */
public final class Pictures {

    static {
        // Scenory's pictures are small enough to encode in memory; a cache file on disk only slows it down.
        ImageIO.setUseCache(false);
    }

    private Pictures() { }

    public static byte[] toPng(BufferedImage picture) {
        BufferedImage source = picture;
        if (picture.getType() == BufferedImage.TYPE_INT_ARGB_PRE) {
            source = new BufferedImage(picture.getWidth(), picture.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = source.createGraphics();
            g.drawImage(picture, 0, 0, null);
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(source, "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e); // writing to memory does not fail
        }
    }

    /** Reads a PNG, refusing anything too large to be a Scenory frame before its pixels are loaded. */
    public static BufferedImage fromPng(byte[] png) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                if (reader.getWidth(0) > Project.MAX_SIZE || reader.getHeight(0) > Project.MAX_SIZE) {
                    throw new IOException("The picture is too large.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    /** A frame as it looks in the finished animation: the drawing on its paper, at any size. */
    public static BufferedImage render(Project project, Frame frame, int width, int height) throws IOException {
        return render(project, frame, new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB));
    }

    /** The same, drawn into a picture that already exists. */
    public static BufferedImage render(Project project, Frame frame, BufferedImage picture) throws IOException {
        return render(project, frame, picture, true);
    }

    /**
     * The same, with or without the paper. A picture of another shape than the project gets
     * more paper around the drawing, so nothing is cut off or stretched.
     */
    public static BufferedImage render(Project project, Frame frame, BufferedImage picture, boolean paper)
            throws IOException {
        int width = picture.getWidth();
        int height = picture.getHeight();
        Graphics2D g = picture.createGraphics();
        if (paper) {
            g.setColor(new Color(project.getBackgroundArgb()));
            g.fillRect(0, 0, width, height);
        }
        if (!frame.isBlank()) {
            BufferedImage drawing = fromPng(frame.getImage());
            double scale = Math.min((double) width / project.getWidth(), (double) height / project.getHeight());
            // Within a pixel or two of the edge it is the same shape, only rounded.
            int across = snap((int) Math.round(project.getWidth() * scale), width);
            int down = snap((int) Math.round(project.getHeight() * scale), height);
            g.translate((width - across) / 2, (height - down) / 2);
            drawScaled(g, drawing, across, down);
        }
        g.dispose();
        return picture;
    }

    private static int snap(int size, int full) {
        return full - size <= 2 ? full : size;
    }

    /** A small picture of a page that fits inside the given box. */
    public static BufferedImage thumbnail(BufferedImage page, int paperArgb, int maxWidth, int maxHeight) {
        double scale = Math.min((double) maxWidth / page.getWidth(), (double) maxHeight / page.getHeight());
        int width = Math.max(1, (int) Math.round(page.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(page.getHeight() * scale));
        BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        g.setColor(new Color(paperArgb));
        g.fillRect(0, 0, width, height);
        drawScaled(g, page, width, height);
        g.dispose();
        return picture;
    }

    /** Halves the picture until it is close to its final size, so thin lines survive being shrunk a lot. */
    private static void drawScaled(Graphics2D g, BufferedImage picture, int width, int height) {
        BufferedImage current = picture;
        while (current.getWidth() >= width * 2 && current.getHeight() >= height * 2) {
            BufferedImage half = new BufferedImage(
                    current.getWidth() / 2, current.getHeight() / 2, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D hg = half.createGraphics();
            hg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            hg.drawImage(current, 0, 0, half.getWidth(), half.getHeight(), null);
            hg.dispose();
            current = half;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, width > current.getWidth()
                ? RenderingHints.VALUE_INTERPOLATION_BICUBIC : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(current, 0, 0, width, height, null);
    }
}
