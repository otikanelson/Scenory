package com.example.scenory.view.dialogs;

import java.io.File;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import com.example.scenory.model.Project;

import javafx.stage.Window;

/** Everyday questions about files: what to call them, where to start looking, and what went wrong. */
public final class FileNames {

    private FileNames() { }

    /** The project's name without the characters Windows doesn't allow in file names. */
    public static String fromProjectName(String name) {
        String safe = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").strip().replaceAll("[. ]+$", "");
        return safe.isEmpty() ? "Animation" : safe;
    }

    /** Next to the project if it has been saved, otherwise the Documents folder. */
    public static File startFolder(Project project) {
        if (project != null && project.getFile() != null && Files.isDirectory(project.getFile().getParent())) {
            return project.getFile().getParent().toFile();
        }
        File home = new File(System.getProperty("user.home"));
        File documents = new File(home, "Documents");
        return documents.isDirectory() ? documents : home;
    }

    /**
     * Adds the extension if the user left it out. The save window has only asked about
     * replacing the name as it was typed, so this asks again if the new name is taken.
     */
    public static Optional<Path> withExtension(Window owner, File chosen, String extension) {
        if (chosen == null) {
            return Optional.empty();
        }
        Path file = chosen.toPath();
        String name = file.getFileName().toString();
        if (name.toLowerCase().endsWith(extension)) {
            return Optional.of(file);
        }
        Path complete = file.resolveSibling(name + extension);
        if (Files.exists(complete) && !Dialogs.confirm(owner, "Replace the file?",
                "\"" + complete.getFileName() + "\" already exists.", "Replace")) {
            return Optional.empty();
        }
        return Optional.of(complete);
    }

    /** What went wrong, in words that help. */
    public static String explain(Throwable problem) {
        if (problem instanceof AccessDeniedException) {
            return "Scenory isn't allowed to use that folder, or the file is open in another program.";
        }
        if (problem instanceof FileSystemException fileProblem && fileProblem.getReason() != null) {
            return fileProblem.getReason();
        }
        if (problem instanceof OutOfMemoryError) {
            return "The computer ran out of memory. Close some other programs and try again.";
        }
        String message = problem.getMessage();
        return message == null || message.isBlank() ? "Something unexpected happened (" + problem + ")." : message;
    }
}
