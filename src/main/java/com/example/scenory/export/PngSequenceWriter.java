package com.example.scenory.export;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.example.scenory.drawing.Pictures;

/** Writes each frame as its own numbered PNG, for use in a video editor. */
final class PngSequenceWriter implements FrameSink {

    private final Path folder;
    private int count;

    PngSequenceWriter(Path folder) throws IOException {
        this.folder = Files.createDirectories(folder);
    }

    @Override
    public void add(BufferedImage picture) throws IOException {
        count++;
        Files.write(folder.resolve(String.format("frame_%04d.png", count)), Pictures.toPng(picture));
    }

    @Override
    public void close() { }
}
