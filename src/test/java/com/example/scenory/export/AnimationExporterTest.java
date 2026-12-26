package com.example.scenory.export;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

public class AnimationExporterTest {

    @TempDir
    Path folder;

    private Project project;
    private List<Frame> frames;

    @BeforeEach
    public void createProject() {
        project = Project.createNew("Test", 120, 90, 12);
        frames = project.getActiveScene().getFrames();
        for (int i = 0; i < 6; i++) {
            BufferedImage image = new BufferedImage(120, 90, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setColor(Color.RED);
            g.fillRect(i * 15, 30, 20, 20);
            g.dispose();
            frames.add(new Frame("f" + i, Pictures.toPng(image)));
        }
    }

    private ExportSettings settings(ExportFormat format, Path target, int shorterSide) {
        return new ExportSettings(format, target, ExportShape.ORIGINAL.size(project, shorterSide),
                ExportQuality.BEST, 1, true, false);
    }

    private boolean export(ExportSettings settings) throws IOException {
        return AnimationExporter.export(project, frames, settings, (done, total) -> { }, () -> false);
    }

    private boolean export(ExportFormat format, Path target, int shorterSide) throws IOException {
        return export(settings(format, target, shorterSide));
    }

    @Test
    public void pngSequenceHasOnePictureForEachFrame() throws IOException {
        Path target = folder.resolve("pictures");
        assertTrue(export(ExportFormat.PNG_SEQUENCE, target, 45));
        for (int i = 1; i <= 7; i++) {
            BufferedImage image = ImageIO.read(target.resolve(String.format("frame_%04d.png", i)).toFile());
            assertEquals(60, image.getWidth());
            assertEquals(0xFFFFFFFF, image.getRGB(59, 0)); // drawn on white paper, not see-through
        }
        assertThrows(IOException.class, () -> export(ExportFormat.PNG_SEQUENCE, target, 45));
        assertTrue(Files.exists(target.resolve("frame_0001.png"))); // an older export is left alone
    }

    @Test
    public void gifKeepsTheSpeed() throws IOException {
        Path target = folder.resolve("test.gif");
        assertTrue(export(ExportFormat.GIF, target, 90));
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(target.toFile())) {
            reader.setInput(in);
            assertEquals(7, reader.getNumImages(true));
            int total = 0;
            for (int i = 0; i < 7; i++) {
                Node root = reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                Element control = (Element) ((Element) root).getElementsByTagName("GraphicControlExtension").item(0);
                total += Integer.parseInt(control.getAttribute("delayTime"));
            }
            assertEquals(Math.round(700 / 12f), total); // hundredths of a second
        } finally {
            reader.dispose();
        }
    }

    @Test
    public void gifLoopsOnlyWhenAsked() throws IOException {
        for (boolean loop : new boolean[] {true, false}) {
            Path target = folder.resolve(loop + ".gif");
            assertTrue(export(new ExportSettings(ExportFormat.GIF, target, new ExportShape.Size(120, 90),
                    ExportQuality.BEST, 1, loop, false)));
            String text = new String(Files.readAllBytes(target), StandardCharsets.ISO_8859_1);
            assertEquals(loop, text.contains("NETSCAPE2.0"));
        }
    }

    @Test
    public void repeatsPutTheAnimationInTheFileAgain() throws IOException {
        Path target = folder.resolve("pictures");
        assertTrue(export(new ExportSettings(ExportFormat.PNG_SEQUENCE, target, new ExportShape.Size(120, 90),
                ExportQuality.BEST, 3, false, false)));
        try (var files = Files.list(target)) {
            assertEquals(21, files.count());
        }
        assertArrayEquals(Files.readAllBytes(target.resolve("frame_0003.png")),
                Files.readAllBytes(target.resolve("frame_0017.png")));
    }

    @Test
    public void transparentPicturesLeaveOutThePaper() throws IOException {
        Path target = folder.resolve("pictures");
        assertTrue(export(new ExportSettings(ExportFormat.PNG_SEQUENCE, target, new ExportShape.Size(120, 90),
                ExportQuality.BEST, 1, false, true)));
        BufferedImage image = ImageIO.read(target.resolve("frame_0002.png").toFile());
        assertEquals(0, image.getRGB(100, 80) >>> 24);
        assertEquals(0xFFFF0000, image.getRGB(10, 40));
    }

    @Test
    public void anotherShapeAddsPaperAndKeepsTheWholeDrawing() throws IOException {
        Path target = folder.resolve("pictures");
        ExportShape.Size size = ExportShape.VERTICAL.size(project, 90);
        assertEquals(new ExportShape.Size(90, 160), size);
        assertTrue(export(new ExportSettings(ExportFormat.PNG_SEQUENCE, target, size,
                ExportQuality.BEST, 1, false, false)));
        BufferedImage image = ImageIO.read(target.resolve("frame_0002.png").toFile());
        // 120 x 90 shrinks to 90 x 67.5, centred: the 20 x 20 square is now 15 x 15 and 69 down.
        assertEquals(0xFFFFFFFF, image.getRGB(7, 20));
        assertEquals(0xFFFFFFFF, image.getRGB(7, 140));
        assertEquals(0xFFFF0000, image.getRGB(7, 76));
        assertEquals(0xFFFFFFFF, image.getRGB(18, 76));
    }

    @Test
    public void mp4IsWellFormed() throws IOException {
        Path target = folder.resolve("test.mp4");
        assertTrue(export(ExportFormat.MP4, target, 90));
        ByteBuffer file = ByteBuffer.wrap(Files.readAllBytes(target));
        List<String> boxes = new ArrayList<>();
        while (file.hasRemaining()) {
            int start = file.position();
            int size = file.getInt();
            byte[] type = new byte[4];
            file.get(type);
            boxes.add(new String(type, StandardCharsets.US_ASCII));
            file.position(start + size);
        }
        assertEquals(List.of("ftyp", "mdat", "moov"), boxes);
    }

    @Test
    public void unchangedPicturesTakeAlmostNoSpace() {
        H264Encoder encoder = new H264Encoder(1280, 720, 24, 18);
        int[] white = new int[1280 * 720];
        java.util.Arrays.fill(white, 0xFFFFFF);
        assertTrue(encoder.encode(white).keyFrame());
        for (int i = 0; i < 40; i++) {
            H264Encoder.Picture picture = encoder.encode(white);
            assertFalse(picture.keyFrame());
            assertTrue(picture.data().length < 20);
        }
    }

    @Test
    public void whatThePlayerShowsIsCloseToTheDrawing() {
        int size = 64;
        H264Encoder encoder = new H264Encoder(size, size, 24, 18);
        int[] picture = new int[size * size];
        for (int i = 0; i < picture.length; i++) {
            int x = i % size;
            picture[i] = x > 20 && x < 27 ? 0x000000 : 0xFFFFFF;
        }
        encoder.encode(picture);
        byte[] brightness = encoder.getShownPlanes()[0];
        for (int i = 0; i < picture.length; i++) {
            int expected = picture[i] == 0 ? 16 : 235;
            assertEquals(expected, brightness[i] & 0xFF, 12, "at " + i % size + ", " + i / size);
        }
    }

    @Test
    public void cancellingLeavesNothingBehindAndKeepsTheOldFile() throws IOException {
        Path target = Files.write(folder.resolve("test.mp4"), new byte[] {1, 2, 3});
        int[] calls = {0};
        for (ExportFormat format : ExportFormat.values()) {
            Path to = format.isFolder() ? folder.resolve("pictures") : target;
            calls[0] = 0;
            assertFalse(AnimationExporter.export(project, frames, settings(format, to, 90),
                    (done, total) -> { }, () -> ++calls[0] > 3));
        }
        assertArrayEquals(new byte[] {1, 2, 3}, Files.readAllBytes(target));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count());
        }
    }
}
