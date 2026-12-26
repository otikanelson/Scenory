package com.example.scenory.export;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

/** Turns a project into a video, a GIF or a folder of pictures. */
public final class AnimationExporter {

    public interface Progress {
        void update(int done, int total);
    }

    private AnimationExporter() { }

    /**
     * Exports the frames.
     *
     * @param cancelled asked before every frame; answer true to stop
     * @return false when it was cancelled, in which case no file is left behind
     */
    public static boolean export(Project project, List<Frame> frames, ExportSettings settings,
                                 Progress progress, BooleanSupplier cancelled) throws IOException {
        Path target = settings.target().toAbsolutePath();
        if (settings.format().isFolder()) {
            return exportFolder(project, frames, settings, target, progress, cancelled);
        }

        // Written under another name first, so a failed export never replaces a good one.
        Path temporary = Files.createTempFile(target.getParent(), ".scenory-", ".tmp");
        try {
            try (FrameSink sink = settings.format() == ExportFormat.GIF
                    ? new GifWriter(temporary, project.getFps(), settings.loop())
                    : new Mp4Writer(temporary, settings.size().width(), settings.size().height(),
                            project.getFps(), settings.quality().getQuantizer())) {
                if (!writeFrames(project, frames, settings, sink, progress, cancelled)) {
                    return false;
                }
            }
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static boolean exportFolder(Project project, List<Frame> frames, ExportSettings settings, Path folder,
                                        Progress progress, BooleanSupplier cancelled) throws IOException {
        if (Files.exists(folder)) {
            throw new IOException("There is already a folder called \"" + folder.getFileName() + "\".");
        }
        boolean finished = false;
        try (FrameSink sink = new PngSequenceWriter(folder)) {
            finished = writeFrames(project, frames, settings, sink, progress, cancelled);
        } finally {
            if (!finished) {
                deleteOwnFolder(folder);
            }
        }
        return finished;
    }

    /** Removes a folder this export created. It only ever holds the pictures written a moment ago. */
    private static void deleteOwnFolder(Path folder) throws IOException {
        if (Files.isDirectory(folder)) {
            try (var files = Files.list(folder)) {
                for (Path file : files.toList()) {
                    Files.delete(file);
                }
            }
            Files.delete(folder);
        }
    }

    private static boolean writeFrames(Project project, List<Frame> frames, ExportSettings settings, FrameSink sink,
                                       Progress progress, BooleanSupplier cancelled) throws IOException {
        boolean transparent = settings.transparent() && settings.format() == ExportFormat.PNG_SEQUENCE;
        int type = transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        int total = frames.size() * settings.repeats();
        for (int i = 0; i < total; i++) {
            if (cancelled.getAsBoolean()) {
                return false;
            }
            BufferedImage picture = new BufferedImage(settings.size().width(), settings.size().height(), type);
            sink.add(Pictures.render(project, frames.get(i % frames.size()), picture, !transparent));
            progress.update(i + 1, total);
        }
        return true;
    }
}
