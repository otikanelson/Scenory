package com.example.scenory.commands;

/** Something the user did that can be undone and redone. */
public interface DrawingCommand {

    /** Do it, or do it again after an undo. */
    void execute();

    /** Put everything back as it was. */
    void undo();

    /** A short name for the Edit menu, such as "Pencil". */
    String getDescription();

    /** Roughly how much memory remembering this takes, so the history can be kept small. */
    default long getSizeInBytes() {
        return 0;
    }
}
