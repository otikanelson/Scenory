package com.example.scenory.commands;

import java.util.ArrayDeque;
import java.util.Deque;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** The undo and redo history. */
public class CommandManager {

    private static final int DEFAULT_MAX_STEPS = 200;
    private static final long DEFAULT_MAX_BYTES = 96L * 1024 * 1024;

    private final int maxSteps;
    private final long maxBytes;

    // The newest command is first in both.
    private final Deque<DrawingCommand> undoStack = new ArrayDeque<>();
    private final Deque<DrawingCommand> redoStack = new ArrayDeque<>();
    private long undoBytes;

    private final BooleanProperty canUndo = new SimpleBooleanProperty(false);
    private final BooleanProperty canRedo = new SimpleBooleanProperty(false);
    private final StringProperty undoDescription = new SimpleStringProperty("Undo");
    private final StringProperty redoDescription = new SimpleStringProperty("Redo");

    public CommandManager() {
        this(DEFAULT_MAX_STEPS, DEFAULT_MAX_BYTES);
    }

    public CommandManager(int maxSteps, long maxBytes) {
        this.maxSteps = maxSteps;
        this.maxBytes = maxBytes;
    }

    /** Runs a command and remembers it. */
    public void execute(DrawingCommand command) {
        command.execute();
        remember(command);
    }

    /** Remembers something that has already happened, such as a stroke that was drawn live. */
    public void remember(DrawingCommand command) {
        undoStack.push(command);
        undoBytes += command.getSizeInBytes();
        redoStack.clear();

        // Forget the oldest steps, but always leave at least one to undo.
        while (undoStack.size() > 1 && (undoStack.size() > maxSteps || undoBytes > maxBytes)) {
            undoBytes -= undoStack.removeLast().getSizeInBytes();
        }
        updateProperties();
    }

    public boolean undo() {
        if (undoStack.isEmpty()) {
            return false;
        }
        DrawingCommand command = undoStack.pop();
        undoBytes -= command.getSizeInBytes();
        command.undo();
        redoStack.push(command);
        updateProperties();
        return true;
    }

    public boolean redo() {
        if (redoStack.isEmpty()) {
            return false;
        }
        DrawingCommand command = redoStack.pop();
        command.execute();
        undoStack.push(command);
        undoBytes += command.getSizeInBytes();
        updateProperties();
        return true;
    }

    public void clearHistory() {
        undoStack.clear();
        redoStack.clear();
        undoBytes = 0;
        updateProperties();
    }

    public int getUndoSteps() {
        return undoStack.size();
    }

    private void updateProperties() {
        canUndo.set(!undoStack.isEmpty());
        canRedo.set(!redoStack.isEmpty());
        undoDescription.set(undoStack.isEmpty() ? "Undo" : "Undo " + undoStack.peek().getDescription());
        redoDescription.set(redoStack.isEmpty() ? "Redo" : "Redo " + redoStack.peek().getDescription());
    }

    public ReadOnlyBooleanProperty canUndoProperty() {
        return canUndo;
    }

    public ReadOnlyBooleanProperty canRedoProperty() {
        return canRedo;
    }

    public ReadOnlyStringProperty undoDescriptionProperty() {
        return undoDescription;
    }

    public ReadOnlyStringProperty redoDescriptionProperty() {
        return redoDescription;
    }
}
