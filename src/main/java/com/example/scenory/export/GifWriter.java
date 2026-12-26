package com.example.scenory.export;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

/** Writes an animated GIF. */
final class GifWriter implements FrameSink {

    private static final String METADATA = "javax_imageio_gif_image_1.0";

    private final ImageWriter writer;
    private final ImageOutputStream out;
    private final int fps;
    private final boolean loop;
    private int count;

    GifWriter(Path file, int fps, boolean loop) throws IOException {
        this.fps = fps;
        this.loop = loop;
        Files.deleteIfExists(file);
        writer = ImageIO.getImageWritersByFormatName("gif").next();
        out = ImageIO.createImageOutputStream(file.toFile());
        writer.setOutput(out);
        writer.prepareWriteSequence(null);
    }

    @Override
    public void add(BufferedImage picture) throws IOException {
        // GIF times are in hundredths of a second. Working from the start each time keeps rounding from adding up.
        int delay = Math.round((count + 1) * 100f / fps) - Math.round(count * 100f / fps);

        IIOMetadata metadata = writer.getDefaultImageMetadata(
                ImageTypeSpecifier.createFromRenderedImage(picture), null);
        IIOMetadataNode root = new IIOMetadataNode(METADATA);
        IIOMetadataNode control = new IIOMetadataNode("GraphicControlExtension");
        control.setAttribute("disposalMethod", "none");
        control.setAttribute("userInputFlag", "FALSE");
        control.setAttribute("transparentColorFlag", "FALSE");
        control.setAttribute("delayTime", String.valueOf(delay));
        control.setAttribute("transparentColorIndex", "0");
        root.appendChild(control);
        if (count == 0 && loop) {
            IIOMetadataNode forEver = new IIOMetadataNode("ApplicationExtension");
            forEver.setAttribute("applicationID", "NETSCAPE");
            forEver.setAttribute("authenticationCode", "2.0");
            forEver.setUserObject(new byte[] {1, 0, 0});
            IIOMetadataNode extensions = new IIOMetadataNode("ApplicationExtensions");
            extensions.appendChild(forEver);
            root.appendChild(extensions);
        }
        metadata.mergeTree(METADATA, root);

        writer.writeToSequence(new IIOImage(picture, null, metadata), null);
        count++;
    }

    @Override
    public void close() throws IOException {
        try (out) {
            if (count > 0) {
                writer.endWriteSequence();
            }
        } finally {
            writer.dispose();
        }
    }
}
