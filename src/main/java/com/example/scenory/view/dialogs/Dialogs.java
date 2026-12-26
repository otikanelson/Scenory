package com.example.scenory.view.dialogs;

import com.example.scenory.ScenoryApplication;
import com.example.scenory.view.components.GuideDemo;
import com.example.scenory.view.components.Overlay;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.Window;

/** The pop-ups Scenory asks and tells things with. They open inside the window, see {@link Overlay}. */
public final class Dialogs {

    public enum SaveChoice { SAVE, DISCARD, CANCEL }

    private static final String WEBSITE = "https://github.com/otikanelson/Scenory";

    private record Shortcut(String action, String... keys) { }

    private static final Shortcut[] DRAWING = {
        new Shortcut("Pencil", "P"),
        new Shortcut("Eraser", "E"),
        new Shortcut("Line", "L"),
        new Shortcut("Rectangle", "R"),
        new Shortcut("Circle", "C"),
        new Shortcut("Even shape, straight line", "Shift"),
        new Shortcut("Smaller, larger brush", "[", "]"),
    };
    private static final Shortcut[] FRAMES = {
        new Shortcut("New frame", "N"),
        new Shortcut("Duplicate frame", "Ctrl", "D"),
        new Shortcut("Delete frame", "Delete"),
        new Shortcut("Previous, next frame", "\u2190", "\u2192"),
        new Shortcut("Show previous frame", "O"),
        new Shortcut("Play or stop", "Space"),
    };
    private static final Shortcut[] PROJECT = {
        new Shortcut("Save", "Ctrl", "S"),
        new Shortcut("Open", "Ctrl", "O"),
        new Shortcut("Export", "Ctrl", "E"),
        new Shortcut("Undo", "Ctrl", "Z"),
        new Shortcut("Redo", "Ctrl", "Y"),
    };
    private static final Shortcut[] VIEW = {
        new Shortcut("Zoom", "Ctrl", "Wheel"),
        new Shortcut("Fit to window", "Ctrl", "0"),
        new Shortcut("Actual size", "Ctrl", "1"),
        new Shortcut("This guide", "F1"),
    };

    private Dialogs() { }

    // ---------------------------------------------------------------- the guide

    public static void showGuide(Window owner) {
        GuideDemo demo = new GuideDemo(560);

        VBox steps = new VBox(4);
        Region[] rows = new Region[GuideDemo.STEPS.size()];
        Region[] bars = new Region[rows.length];
        for (int i = 0; i < rows.length; i++) {
            int step = i;
            GuideDemo.Step content = GuideDemo.STEPS.get(i);
            Label number = new Label(String.valueOf(i + 1));
            number.getStyleClass().add("guide-number");
            number.setMinSize(24, 24);
            Label title = new Label(content.title());
            title.getStyleClass().add("guide-step-title");
            Label text = new Label(content.text());
            text.getStyleClass().add("dialog-text");
            text.setWrapText(true);
            text.setMinHeight(Region.USE_PREF_SIZE);
            bars[i] = new Region();
            bars[i].getStyleClass().add("guide-progress");
            StackPane track = new StackPane(bars[i]);
            track.setAlignment(Pos.CENTER_LEFT);
            track.getStyleClass().add("guide-progress-track");
            VBox words = new VBox(3, title, text, track);
            HBox.setHgrow(words, Priority.ALWAYS);
            HBox row = new HBox(10, number, words);
            row.getStyleClass().add("guide-step");
            row.setOnMouseClicked(event -> {
                demo.showStep(step);
                demo.play();
            });
            rows[i] = row;
            steps.getChildren().add(row);
        }
        steps.setPrefWidth(258);
        steps.setMinWidth(258);

        Runnable update = () -> {
            double time = demo.timeProperty().get();
            int current = GuideDemo.stepAt(time);
            for (int i = 0; i < rows.length; i++) {
                boolean active = i == current;
                if (active != rows[i].getStyleClass().contains("guide-step-active")) {
                    if (active) {
                        rows[i].getStyleClass().add("guide-step-active");
                    } else {
                        rows[i].getStyleClass().remove("guide-step-active");
                    }
                }
                double width = active ? 200 * GuideDemo.progressAt(time) : 0;
                bars[i].setMaxWidth(width);
                bars[i].setPrefWidth(width);
            }
        };
        demo.timeProperty().addListener((observable, before, after) -> update.run());
        update.run();

        Button pause = new Button("Pause");
        pause.setMinWidth(76);
        pause.setOnAction(event -> {
            if (demo.playingProperty().get()) {
                demo.pause();
            } else {
                demo.play();
            }
        });
        demo.playingProperty().addListener((observable, before, playing) -> pause.setText(playing ? "Pause" : "Play"));

        Button close = primaryButton("Got it");
        HBox content = new HBox(20, steps, demo);
        content.setAlignment(Pos.CENTER_LEFT);
        Overlay overlay = open(owner, "How Scenory works", "Five steps from a blank page to a video", content, pause, close);
        overlay.setDefaultButton(close);
        close.setOnAction(event -> overlay.close());
        demo.play();
    }

    // ---------------------------------------------------------------- shortcuts

    public static void showShortcuts(Window owner) {
        VBox left = new VBox(20, createShortcutGroup("Drawing", DRAWING), createShortcutGroup("View", VIEW));
        VBox right = new VBox(20, createShortcutGroup("Frames", FRAMES), createShortcutGroup("Project", PROJECT));
        HBox columns = new HBox(36, left, right);

        Button close = primaryButton("Close");
        Overlay overlay = open(owner, "Keyboard shortcuts", null, columns, close);
        overlay.setDefaultButton(close);
        close.setOnAction(event -> overlay.close());
    }

    private static VBox createShortcutGroup(String name, Shortcut[] shortcuts) {
        Label heading = new Label(name);
        heading.getStyleClass().add("shortcut-group");
        VBox group = new VBox(6, heading);
        for (Shortcut shortcut : shortcuts) {
            Label action = new Label(shortcut.action());
            action.getStyleClass().add("dialog-text");
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            HBox row = new HBox(5, action, space);
            row.setAlignment(Pos.CENTER_LEFT);
            for (String key : shortcut.keys()) {
                Label cap = new Label(key);
                cap.getStyleClass().add("key-cap");
                row.getChildren().add(cap);
            }
            group.getChildren().add(row);
        }
        group.setPrefWidth(270);
        return group;
    }

    // ---------------------------------------------------------------- about

    public static void showAbout(Window owner) {
        ImageView icon = new ImageView(new Image(
                ScenoryApplication.class.getResource("icon.png").toExternalForm(), 144, 144, true, true));
        icon.setFitWidth(72);
        icon.setFitHeight(72);
        Label name = new Label("Scenory");
        name.getStyleClass().add("about-name");
        Label version = new Label("Version 1.0");
        version.getStyleClass().add("about-version");
        Label text = new Label("Simple animation for short-form creators. Draw frame by frame, "
                + "watch it move, and export a video you can share.");
        text.getStyleClass().add("dialog-text");
        text.setWrapText(true);
        text.setMaxWidth(300);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.setStyle("-fx-text-alignment: center;");
        Label maker = new Label("Made by Nelson Otika with JavaFX");
        maker.getStyleClass().add("about-maker");
        VBox content = new VBox(10, icon, name, version, text, maker);
        content.setAlignment(Pos.CENTER);
        content.setPrefWidth(340);
        VBox.setMargin(maker, new Insets(6, 0, 0, 0));

        Button website = new Button("View on GitHub");
        website.setOnAction(event -> ScenoryApplication.openLink(WEBSITE));
        Button close = primaryButton("Close");
        Overlay overlay = open(owner, null, null, content, website, close);
        overlay.setDefaultButton(close);
        close.setOnAction(event -> overlay.close());
    }

    // ---------------------------------------------------------------- messages and questions

    public static void showError(Window owner, String title, String message) {
        Button ok = primaryButton("OK");
        Overlay overlay = open(owner, title, null, createMessage(message), ok);
        overlay.setDefaultButton(ok);
        ok.setOnAction(event -> overlay.close());
    }

    /** Asks a question and waits for the answer. */
    public static boolean confirm(Window owner, String title, String message, String yes) {
        boolean[] answer = {false};
        Button yesButton = primaryButton(yes);
        Button cancel = new Button("Cancel");
        Overlay overlay = open(owner, title, null, createMessage(message), cancel, yesButton);
        overlay.setDefaultButton(yesButton);
        cancel.setOnAction(event -> overlay.close());
        yesButton.setOnAction(event -> {
            answer[0] = true;
            overlay.close();
        });
        overlay.waitUntilClosed();
        return answer[0];
    }

    /** Asks what to do with changes that haven't been saved, and waits for the answer. */
    public static SaveChoice askToSave(Window owner, String projectName) {
        SaveChoice[] answer = {SaveChoice.CANCEL};
        Button save = primaryButton("Save");
        Button discard = new Button("Don't save");
        Button cancel = new Button("Cancel");
        Overlay overlay = open(owner, "Save changes to \u201C" + projectName + "\u201D?", null,
                createMessage("Your latest changes will be lost if you don't save them."), cancel, discard, save);
        overlay.setDefaultButton(save);
        cancel.setOnAction(event -> overlay.close());
        discard.setOnAction(event -> {
            answer[0] = SaveChoice.DISCARD;
            overlay.close();
        });
        save.setOnAction(event -> {
            answer[0] = SaveChoice.SAVE;
            overlay.close();
        });
        overlay.waitUntilClosed();
        return answer[0];
    }

    private static Label createMessage(String message) {
        Label label = new Label(message);
        label.getStyleClass().add("dialog-text");
        label.setWrapText(true);
        label.setPrefWidth(380);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    // ---------------------------------------------------------------- the card they all share

    static Button primaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("dialog-button-primary");
        return button;
    }

    /**
     * Opens a card with a heading, some content, and a row of buttons.
     *
     * @param title    may be null for a card that brings its own
     * @param subtitle may be null
     * @param buttons  from left to right
     */
    static Overlay open(Window owner, String title, String subtitle, Node content, Button... buttons) {
        VBox card = new VBox();
        Button x = new Button();
        SVGPath cross = new SVGPath();
        cross.setContent("M1,1 L9,9 M9,1 L1,9");
        cross.getStyleClass().add("modal-close-icon");
        x.setGraphic(cross);
        x.setAccessibleText("Close");
        x.getStyleClass().add("modal-close");

        VBox headings = new VBox(3);
        if (title != null) {
            Label titleLabel = new Label(title);
            titleLabel.getStyleClass().add("dialog-title");
            headings.getChildren().add(titleLabel);
        }
        if (subtitle != null) {
            Label subtitleLabel = new Label(subtitle);
            subtitleLabel.getStyleClass().add("dialog-text");
            headings.getChildren().add(subtitleLabel);
        }
        HBox.setHgrow(headings, Priority.ALWAYS);
        HBox header = new HBox(20, headings, x);
        header.setAlignment(Pos.TOP_LEFT);
        header.getStyleClass().add("modal-header");

        StackPane body = new StackPane(content);
        body.getStyleClass().add("modal-body");
        HBox footer = new HBox(8, buttons);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("modal-footer");
        card.getChildren().addAll(header, body, footer);

        Overlay overlay = Overlay.showCard(owner.getScene(), card);
        x.setOnAction(event -> overlay.close());
        return overlay;
    }
}
