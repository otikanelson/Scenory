package com.example.scenory.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

public class CommandManagerTest {

    private final List<Integer> list = new ArrayList<>();

    private DrawingCommand add(int value, long bytes) {
        return new DrawingCommand() {
            @Override
            public void execute() {
                list.add(value);
            }

            @Override
            public void undo() {
                list.remove(list.size() - 1);
            }

            @Override
            public String getDescription() {
                return "add " + value;
            }

            @Override
            public long getSizeInBytes() {
                return bytes;
            }
        };
    }

    @Test
    public void undoAndRedoWalkThroughHistory() {
        CommandManager manager = new CommandManager();
        manager.execute(add(1, 0));
        manager.execute(add(2, 0));
        assertEquals("Undo add 2", manager.undoDescriptionProperty().get());

        assertTrue(manager.undo());
        assertTrue(manager.undo());
        assertFalse(manager.undo());
        assertEquals(List.of(), list);
        assertFalse(manager.canUndoProperty().get());

        assertTrue(manager.redo());
        assertTrue(manager.redo());
        assertFalse(manager.redo());
        assertEquals(List.of(1, 2), list);
    }

    @Test
    public void doingSomethingNewForgetsWhatWasUndone() {
        CommandManager manager = new CommandManager();
        manager.execute(add(1, 0));
        manager.undo();
        manager.execute(add(2, 0));
        assertFalse(manager.redo());
        assertEquals(List.of(2), list);
    }

    @Test
    public void rememberDoesNotRunTheCommandAgain() {
        CommandManager manager = new CommandManager();
        manager.remember(add(1, 0));
        assertEquals(List.of(), list);
        assertTrue(manager.canUndoProperty().get());
    }

    @Test
    public void oldStepsAreForgottenWhenThereAreTooMany() {
        CommandManager manager = new CommandManager(3, 1000);
        for (int i = 0; i < 10; i++) {
            manager.execute(add(i, 0));
        }
        assertEquals(3, manager.getUndoSteps());
    }

    @Test
    public void oldStepsAreForgottenWhenTheyTakeTooMuchMemory() {
        CommandManager manager = new CommandManager(100, 1000);
        manager.execute(add(1, 600));
        manager.execute(add(2, 600));
        assertEquals(1, manager.getUndoSteps());
        manager.execute(add(3, 5000));
        assertEquals(1, manager.getUndoSteps()); // the last step can always be undone
        manager.undo();
        manager.execute(add(4, 600));
        manager.execute(add(5, 300));
        assertEquals(2, manager.getUndoSteps());
    }
}
