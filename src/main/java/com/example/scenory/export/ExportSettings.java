package com.example.scenory.export;

import java.nio.file.Path;

/**
 * The choices made on the export page.
 *
 * @param target      the file to write, or the folder for PNG images
 * @param quality     for MP4 only
 * @param repeats     how many times the animation is in the file, one after the other
 * @param loop        for GIF only: start again for ever
 * @param transparent for PNG only: leave out the paper
 */
public record ExportSettings(ExportFormat format, Path target, ExportShape.Size size, ExportQuality quality,
                             int repeats, boolean loop, boolean transparent) { }
