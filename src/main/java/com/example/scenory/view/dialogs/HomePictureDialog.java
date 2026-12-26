package com.example.scenory.view.dialogs;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

import com.example.scenory.ScenoryApplication;
import com.example.scenory.persistence.HomePicture;
import com.example.scenory.persistence.HomePicture.Choice;
import com.example.scenory.view.components.HomeBackdrop;
import com.example.scenory.view.components.Overlay;

import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** Changes the picture behind the start screen. A choice shows straight away, behind the pop-up. */
public final class HomePictureDialog {

    private static final String FREE_PHOTOS = "https://unsplash.com/";
    private static final double THUMB_WIDTH = 168;
    private static final double THUMB_HEIGHT = 94;

    private final Window owner;
    private final HomePicture picture;
    private final Runnable onChange;
    private final Map<Choice, ToggleButton> cards = new EnumMap<>(Choice.class);
    private final StackPane ownThumb = new StackPane();

    private HomePictureDialog(Window owner, HomePicture picture, Runnable onChange) {
        this.owner = owner;
        this.picture = picture;
        this.onChange = onChange;
    }

    public static void show(Window owner, HomePicture picture, Runnable onChange) {
        new HomePictureDialog(owner, picture, onChange).open();
    }

    private void open() {
        HBox row = new HBox(12,
                createCard(Choice.SUNSET, "Sunset", createThumb(Choice.SUNSET)),
                createCard(Choice.MOONLIGHT, "Moonlight", createThumb(Choice.MOONLIGHT)),
                createCard(Choice.OWN, "Your own picture", ownThumb),
                createCard(Choice.PLAIN, "No wallpaper", createThumb(Choice.PLAIN)));
        ownThumb.getStyleClass().add("picture-thumb");
        fillOwnThumb();
        showSelected();

        Label note = new Label("Wide JPG or PNG photos work best, 1920 pixels across or more. "
                + "Dark ones keep the text easy to read.");
        note.getStyleClass().add("dialog-text");
        VBox content = new VBox(14, row, note);

        Button find = new Button("Find a free photo");
        find.setOnAction(event -> ScenoryApplication.openLink(FREE_PHOTOS));
        Button choose = new Button("Choose a picture\u2026");
        choose.setOnAction(event -> chooseOwnPicture());
        Button done = Dialogs.primaryButton("Done");
        Overlay overlay = Dialogs.open(owner, "Home wallpaper", null, content, find, choose, done);
        overlay.setDefaultButton(done);
        done.setOnAction(event -> overlay.close());
    }

    private ToggleButton createCard(Choice choice, String name, StackPane thumb) {
        Label label = new Label(name);
        label.getStyleClass().add("choice-card-title");
        VBox content = new VBox(8, thumb, label);
        ToggleButton card = new ToggleButton(null, content);
        card.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        card.setAccessibleText(name);
        card.getStyleClass().addAll("choice-card", "picture-card");
        card.setOnAction(event -> {
            if (choice == Choice.OWN && !picture.hasOwnPicture()) {
                showSelected(); // nothing to show until one is chosen
                chooseOwnPicture();
            } else {
                picture.setChoice(choice);
                changed();
            }
        });
        cards.put(choice, card);
        return card;
    }

    private StackPane createThumb(Choice choice) {
        StackPane thumb = new StackPane();
        thumb.getStyleClass().add("picture-thumb");
        if (choice != Choice.PLAIN) {
            fill(thumb, HomeBackdrop.load(picture, choice, THUMB_WIDTH * 2));
        }
        return thumb;
    }

    private void fillOwnThumb() {
        if (picture.hasOwnPicture()) {
            Image image = HomeBackdrop.load(picture, Choice.OWN, THUMB_WIDTH * 2);
            image.progressProperty().addListener((observable, before, now) -> {
                if (now.doubleValue() >= 1 && !image.isError()) {
                    fill(ownThumb, image);
                }
            });
        } else {
            SVGPath plus = new SVGPath();
            plus.setContent("M12,2 V22 M2,12 H22");
            plus.getStyleClass().add("picture-plus");
            ownThumb.getChildren().setAll(plus);
        }
    }

    private static void fill(StackPane thumb, Image image) {
        ImageView view = new ImageView(image);
        double scale = Math.max(THUMB_WIDTH / image.getWidth(), THUMB_HEIGHT / image.getHeight());
        double w = THUMB_WIDTH / scale;
        double h = THUMB_HEIGHT / scale;
        view.setViewport(new Rectangle2D((image.getWidth() - w) / 2, (image.getHeight() - h) / 2, w, h));
        view.setFitWidth(THUMB_WIDTH);
        view.setFitHeight(THUMB_HEIGHT);
        Rectangle corners = new Rectangle(THUMB_WIDTH, THUMB_HEIGHT);
        corners.setArcWidth(12);
        corners.setArcHeight(12);
        view.setClip(corners);
        thumb.setAlignment(Pos.CENTER);
        thumb.getChildren().setAll(view);
    }

    private void chooseOwnPicture() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Choose a picture");
        Path downloads = Path.of(System.getProperty("user.home"), "Downloads");
        if (Files.isDirectory(downloads)) {
            chooser.setInitialDirectory(downloads.toFile());
        }
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Pictures", "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.JPEG", "*.PNG"));
        File file = chooser.showOpenDialog(owner);
        if (file == null) {
            return;
        }
        // Tried out first: the name of a file says nothing about what is in it.
        if (new Image(file.toURI().toString(), 64, 0, true, false).isError()) {
            Dialogs.showError(owner, "That picture can't be used", "Scenory can only show JPG and PNG pictures.");
            return;
        }
        try {
            picture.setOwnPicture(file.toPath());
            fillOwnThumb();
            changed();
        } catch (IOException e) {
            Dialogs.showError(owner, "Couldn't use the picture", FileNames.explain(e));
        }
    }

    private void changed() {
        showSelected();
        onChange.run();
    }

    private void showSelected() {
        Choice current = picture.getChoice();
        cards.forEach((choice, card) -> card.setSelected(choice == current));
    }
}
