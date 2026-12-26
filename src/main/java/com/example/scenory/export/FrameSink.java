package com.example.scenory.export;

import java.awt.image.BufferedImage;
import java.io.Closeable;
import java.io.IOException;

/** Receives the finished pictures one by one. {@link #close()} completes the file. */
interface FrameSink extends Closeable {
    void add(BufferedImage picture) throws IOException;
}
