package com.example.scenory.controller;

import java.io.IOException;
import java.io.UncheckedIOException;

import com.example.scenory.ScenoryApplication;
import com.example.scenory.model.Project;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Moves between the start screen and the editor.
 *
 * The window keeps one JavaFX scene and only its contents are swapped, so a
 * maximized window stays exactly as it is.
 */
public final class Navigator {

    private Navigator() { }

    public static void showWelcome(Stage stage) {
        stage.setOnCloseRequest(null);
        load(stage, "welcome-view.fxml");
        stage.setTitle("Scenory");
    }

    public static void showEditor(Stage stage, Project project) {
        MainController controller = load(stage, "main-view.fxml").getController();
        controller.open(stage, project);
    }

    private static FXMLLoader load(Stage stage, String view) {
        FXMLLoader loader = new FXMLLoader(ScenoryApplication.class.getResource(view));
        try {
            Parent root = loader.load();
            stage.getScene().setRoot(new StackPane(root)); // room for pop-ups on top, see Overlay
            return loader;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load " + view, e); // part of the app itself is missing
        }
    }
}
