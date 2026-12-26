package com.example.scenory.controller;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.example.scenory.model.Project;
import com.example.scenory.persistence.HomePicture;
import com.example.scenory.persistence.ProjectFile;
import com.example.scenory.persistence.RecentProjects;
import com.example.scenory.view.components.BouncePreview;
import com.example.scenory.view.components.HomeBackdrop;
import com.example.scenory.view.dialogs.Dialogs;
import com.example.scenory.view.dialogs.FileNames;
import com.example.scenory.view.dialogs.HomePictureDialog;
import com.example.scenory.view.dialogs.NewProjectDialog;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/** The start screen: new animations, templates and recent projects. */
public class WelcomeController {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    @FXML private StackPane root;
    @FXML private HBox templates;
    @FXML private HBox recentProjectsContainer;

    private final HomePicture picture = new HomePicture();
    private final HomeBackdrop backdrop = new HomeBackdrop();

    @FXML
    private void initialize() {
        backdrop.show(picture);
        backdrop.playEntrance();
        root.getChildren().add(0, backdrop);
        Platform.runLater(root::requestFocus); // or the first button in the sidebar looks chosen

        templates.getChildren().setAll(
                createTemplate("TikTok or Reels", "Vertical 9:16, 12 fps", 48, 85,
                        () -> start(Project.createNew("My TikTok", 720, 1280, Project.DEFAULT_FPS))),
                createTemplate("YouTube video", "Widescreen 16:9, 12 fps", 134, 75,
                        () -> start(Project.createNew("My YouTube animation", 1280, 720, Project.DEFAULT_FPS))),
                createTemplate("Custom", "Choose the shape and speed", 80, 80, this::createCustomProject));

        List<RecentProjects.Entry> recent = new RecentProjects().list();
        if (recent.isEmpty()) {
            recentProjectsContainer.getChildren().add(createEmptyState());
        }
        for (RecentProjects.Entry entry : recent) {
            recentProjectsContainer.getChildren().add(createRecent(entry));
        }
    }

    // ---------------------------------------------------------------- cards

    private Button createTemplate(String name, String description, double paperWidth, double paperHeight,
                                  Runnable action) {
        StackPane picture = new StackPane();
        Button card = createCard(picture, name, description, action);
        picture.getChildren().add(new BouncePreview(paperWidth, paperHeight, card));
        return card;
    }

    private Button createRecent(RecentProjects.Entry entry) {
        StackPane picture = new StackPane();
        byte[] preview = ProjectFile.loadPreview(entry.file());
        if (preview != null) {
            ImageView view = new ImageView(new Image(new ByteArrayInputStream(preview)));
            view.setPreserveRatio(true);
            view.setFitWidth(180);
            view.setFitHeight(88);
            picture.getChildren().add(view);
        }
        return createCard(picture, entry.name(), describe(entry.lastUsed().toLocalDate()), () -> open(entry.file()));
    }

    /** The whole card is one button, so it also works from the keyboard. */
    private static Button createCard(StackPane picture, String name, String description, Runnable action) {
        picture.getStyleClass().add("home-card-picture");
        Label title = new Label(name);
        title.getStyleClass().add("home-card-title");
        Label text = new Label(description);
        text.getStyleClass().add("home-card-text");
        VBox info = new VBox(2, title, text);
        info.getStyleClass().add("home-card-info");
        Button card = new Button(null, new VBox(picture, info));
        card.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        card.setAccessibleText(name + ", " + description);
        card.getStyleClass().add("home-card");
        card.setOnAction(event -> action.run());
        return card;
    }

    private HBox createEmptyState() {
        Label title = new Label("Nothing saved yet");
        title.getStyleClass().add("home-card-title");
        Label text = new Label("The guide shows how to make an animation, in half a minute.");
        text.getStyleClass().add("home-card-text");
        Button guide = new Button("Watch the guide");
        guide.getStyleClass().add("hero-cta-secondary");
        guide.setMinWidth(Region.USE_PREF_SIZE);
        guide.setOnAction(event -> showGuide());
        HBox empty = new HBox(28, new VBox(3, title, text), guide);
        empty.getStyleClass().add("empty-state");
        empty.setAlignment(Pos.CENTER_LEFT);
        return empty;
    }

    private static String describe(LocalDate day) {
        LocalDate today = LocalDate.now();
        if (day.equals(today)) {
            return "Today";
        }
        return day.equals(today.minusDays(1)) ? "Yesterday" : day.format(DATE);
    }

    // ---------------------------------------------------------------- starting something

    private void start(Project project) {
        Navigator.showEditor(getStage(), project);
    }

    @FXML
    private void createCustomProject() {
        NewProjectDialog.show(getStage(), this::start);
    }

    @FXML
    private void openExistingProject() {
        File file = askForProject(getStage(), null);
        if (file != null) {
            open(file.toPath());
        }
    }

    private void open(Path file) {
        try {
            start(ProjectFile.load(file));
        } catch (IOException e) {
            Dialogs.showError(getStage(), "Couldn't open the project", FileNames.explain(e));
        }
    }

    static File askForProject(Stage owner, Project current) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open project");
        chooser.setInitialDirectory(FileNames.startFolder(current));
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Scenory projects", "*" + ProjectFile.EXTENSION));
        return chooser.showOpenDialog(owner);
    }

    // ---------------------------------------------------------------- the sidebar

    @FXML
    private void showGuide() {
        Dialogs.showGuide(getStage());
    }

    @FXML
    private void showShortcuts() {
        Dialogs.showShortcuts(getStage());
    }

    @FXML
    private void changePicture() {
        HomePictureDialog.show(getStage(), picture, () -> backdrop.show(picture));
    }

    @FXML
    private void showAbout() {
        Dialogs.showAbout(getStage());
    }

    private Stage getStage() {
        return (Stage) recentProjectsContainer.getScene().getWindow();
    }
}
