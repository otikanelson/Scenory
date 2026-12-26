package com.example.scenory.commands;

import com.example.scenory.drawing.Artboard;
import com.example.scenory.model.Frame;

/**
 * A change to the drawing on one frame.
 *
 * Only the rectangle that changed is remembered, not the whole picture, so
 * hundreds of strokes can be undone without using much memory.
 */
public class FrameEditCommand implements DrawingCommand {

    /** Shows a frame and puts pixels back on it. */
    public interface Target {
        void applyPixels(Frame frame, int x, int y, int width, int height, int[] pixels);
    }

    private final String description;
    private final Frame frame;
    private final Artboard.Edit edit;
    private final Target target;

    public FrameEditCommand(String description, Frame frame, Artboard.Edit edit, Target target) {
        this.description = description;
        this.frame = frame;
        this.edit = edit;
        this.target = target;
    }

    @Override
    public void execute() {
        target.applyPixels(frame, edit.x(), edit.y(), edit.width(), edit.height(), edit.after());
    }

    @Override
    public void undo() {
        target.applyPixels(frame, edit.x(), edit.y(), edit.width(), edit.height(), edit.before());
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public long getSizeInBytes() {
        return 4L * (edit.before().length + edit.after().length);
    }
}
