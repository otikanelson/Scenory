package com.example.scenory.view.dialogs;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import com.example.scenory.export.AnimationExporter;
import com.example.scenory.export.ExportFormat;
import com.example.scenory.export.ExportSettings;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

import javafx.concurrent.Task;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** Asks how to export an animation, then does it while showing how far it is. */
public final class ExportDialog {

    private record Choices(ExportFormat format, boolean halfSize, boolean highQuality) { }

    private ExportDialog() { }

    /** Returns what was exported, or nothing if the user changed their mind or it failed. */
    public static Optional<Path> show(Window owner, Project project, List<Frame> frames) {
        Optional<Choices> choices = askChoices(owner, project, frames.size());
        if (choices.isEmpty()) {
            return Optional.empty();
        }
        Optional<Path> target = askTarget(owner, project, choices.get().format());
        if (target.isEmpty()) {
            return Optional.empty();
        }
        ExportSettings settings = new ExportSettings(choices.get().format(), target.get(),
                choices.get().halfSize(), choices.get().highQuality());
        return run(owner, project, frames, settings) ? target : Optional.empty();
    }

    private static Optional<Choices> askChoices(Window owner, Project project, int frameCount) {
        ComboBox<ExportFormat> format = new ComboBox<>();
        format.getItems().setAll(ExportFormat.values());
        format.setValue(ExportFormat.MP4);
        Label description = new Label();
        description.getStyleClass().add("dialog-text");
        description.setWrapText(true);
        description.setMaxWidth(340);
        description.setMinHeight(36);

        String full = "Full  (" + project.getWidth() + " x " + project.getHeight() + ")";
        String half = "Half  (" + project.getWidth() / 2 + " x " + project.getHeight() / 2 + ")";
        ComboBox<String> size = new ComboBox<>();
        size.getItems().setAll(full, half);
        size.setValue(full);

        String high = "High";
        ComboBox<String> quality = new ComboBox<>();
        quality.getItems().setAll(high, "Smaller file");
        quality.setValue(high);

        Label length = new Label(String.format("%d frames at %d a second: %.1f seconds",
                frameCount, project.getFps(), (double) frameCount / project.getFps()));
        length.getStyleClass().add("dialog-text");

        Runnable update = () -> {
            description.setText(format.getValue().getDescription());
            quality.setDisable(format.getValue() != ExportFormat.MP4);
        };
        format.valueProperty().addListener((observable, before, after) -> update.run());
        update.run();

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(12);
        grid.addRow(0, new Label("Format"), format);
        grid.add(description, 1, 1);
        grid.addRow(2, new Label("Size"), size);
        grid.addRow(3, new Label("Quality"), quality);
        grid.addRow(4, new Label("Length"), length);

        Dialog<Choices> dialog = new Dialog<>();
        ButtonType export = new ButtonType("Export", ButtonData.OK_DONE);
        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(export, ButtonType.CANCEL);
        dialog.setHeaderText("Export animation");
        Dialogs.prepare(dialog, owner, "Export animation");
        dialog.setResultConverter(button -> button != export ? null
                : new Choices(format.getValue(), size.getValue().equals(half), quality.getValue().equals(high)));
        return dialog.showAndWait();
    }

    private static Optional<Path> askTarget(Window owner, Project project, ExportFormat format) {
        String name = FileNames.fromProjectName(project.getName());
        if (format.isFolder()) {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle("Choose where to put the folder of pictures");
            chooser.setInitialDirectory(FileNames.startFolder(project));
            File parent = chooser.showDialog(owner);
            if (parent == null) {
                return Optional.empty();
            }
            Path folder = parent.toPath().resolve(name + " frames");
            for (int number = 2; Files.exists(folder); number++) {
                folder = parent.toPath().resolve(name + " frames " + number);
            }
            return Optional.of(folder);
        }

        String extension = format.getExtension();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export animation");
        chooser.setInitialDirectory(FileNames.startFolder(project));
        chooser.setInitialFileName(name + extension);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(format.toString(), "*" + extension));
        return FileNames.withExtension(owner, chooser.showSaveDialog(owner), extension);
    }

    private static boolean run(Window owner, Project project, List<Frame> frames, ExportSettings settings) {
        Task<Boolean> task = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                return AnimationExporter.export(project, List.copyOf(frames), settings,
                        (done, total) -> {
                            updateProgress(done, total);
                            updateMessage("Frame " + done + " of " + total);
                        }, this::isCancelled);
            }
        };

        ProgressBar bar = new ProgressBar();
        bar.setPrefWidth(340);
        bar.progressProperty().bind(task.progressProperty());
        Label message = new Label();
        message.getStyleClass().add("dialog-text");
        message.textProperty().bind(task.messageProperty());

        Dialog<Void> dialog = new Dialog<>();
        dialog.setHeaderText("Exporting...");
        dialog.getDialogPane().setContent(new VBox(10, bar, message));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        Dialogs.prepare(dialog, owner, "Export animation");
        dialog.setOnCloseRequest(event -> task.cancel()); // does nothing once the task has finished

        task.setOnSucceeded(event -> dialog.close());
        task.setOnFailed(event -> dialog.close());
        Thread thread = new Thread(task, "export");
        thread.setDaemon(true);
        thread.start();
        dialog.showAndWait();

        if (task.getState() == javafx.concurrent.Worker.State.FAILED) {
            Dialogs.showError(owner, "The export didn't work", FileNames.explain(task.getException()));
            return false;
        }
        return task.getState() == javafx.concurrent.Worker.State.SUCCEEDED && task.getValue();
    }
}
