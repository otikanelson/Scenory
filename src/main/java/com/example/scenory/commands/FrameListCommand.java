package com.example.scenory.commands;

/** A change to the list of frames: adding, duplicating, deleting or moving one. */
public class FrameListCommand implements DrawingCommand {

    private final String description;
    private final Runnable action;
    private final Runnable reverse;

    public FrameListCommand(String description, Runnable action, Runnable reverse) {
        this.description = description;
        this.action = action;
        this.reverse = reverse;
    }

    @Override
    public void execute() {
        action.run();
    }

    @Override
    public void undo() {
        reverse.run();
    }

    @Override
    public String getDescription() {
        return description;
    }
}
