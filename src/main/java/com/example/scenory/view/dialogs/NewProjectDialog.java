package com.example.scenory.view.dialogs;

import java.util.function.Consumer;

import com.example.scenory.model.Project;
import com.example.scenory.view.components.ChoiceBar;
import com.example.scenory.view.components.Overlay;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;

/** Asks for the name, shape and speed of a new animation. */
public final class NewProjectDialog {

    /** The speeds offered in the editor. */
    public static final Integer[] SPEEDS = {6, 8, 10, 12, 15, 24, 30};

    private enum Shape {
        VERTICAL("Vertical", "TikTok, Reels", 9, 16),
        WIDESCREEN("Widescreen", "YouTube", 16, 9),
        SQUARE("Square", "Instagram", 1, 1);

        private final String title;
        private final String use;
        private final int across;
        private final int down;

        Shape(String title, String use, int across, int down) {
            this.title = title;
            this.use = use;
            this.across = across;
            this.down = down;
        }

        /** The width when the shorter side has this many pixels. */
        private int width(int shorter) {
            return shorter * across / Math.min(across, down);
        }

        private int height(int shorter) {
            return shorter * down / Math.min(across, down);
        }
    }

    private NewProjectDialog() { }

    public static void show(Window owner, Consumer<Project> onCreate) {
        TextField name = new TextField("My animation");

        ToggleGroup shapes = new ToggleGroup();
        HBox shapeCards = new HBox(10);
        for (Shape shape : Shape.values()) {
            ToggleButton card = createShapeCard(shape);
            card.setToggleGroup(shapes);
            shapeCards.getChildren().add(card);
        }
        shapes.selectToggle(shapes.getToggles().get(0));
        shapes.selectedToggleProperty().addListener((observable, before, after) -> {
            if (after == null) {
                before.setSelected(true); // one of them is always chosen
            }
        });

        ChoiceBar<Integer> detail = new ChoiceBar<>(pixels -> pixels == 720 ? "HD" : "Full HD", 720, 1080);
        Label detailNote = note();
        ChoiceBar<Integer> speed = new ChoiceBar<>(fps -> fps + " fps", 8, 12, 24);
        speed.setValue(Project.DEFAULT_FPS);
        Label speedNote = note();

        Runnable update = () -> {
            Shape shape = (Shape) shapes.getSelectedToggle().getUserData();
            int shorter = detail.getValue();
            detailNote.setText(shape.width(shorter) + " x " + shape.height(shorter)
                    + (shorter == 720 ? ", quick on any computer" : ", sharper but heavier"));
            speedNote.setText(switch (speed.getValue()) {
                case 8 -> "8 drawings for each second. Choppy, quick to make";
                case 24 -> "24 drawings for each second. Very smooth, lots of drawing";
                default -> "12 drawings for each second. The usual choice";
            });
        };
        shapes.selectedToggleProperty().addListener((observable, before, after) -> {
            if (after != null) {
                update.run();
            }
        });
        detail.valueProperty().addListener((observable, before, after) -> update.run());
        speed.valueProperty().addListener((observable, before, after) -> update.run());
        update.run();

        VBox form = new VBox(18, field("Name", name), field("Shape", shapeCards),
                field("Picture size", new VBox(6, detail, detailNote)), field("Speed", new VBox(6, speed, speedNote)));

        Button cancel = new Button("Cancel");
        Button create = Dialogs.primaryButton("Create");
        create.disableProperty().bind(name.textProperty().isEmpty());
        Overlay overlay = Dialogs.open(owner, "New animation", null, form, cancel, create);
        overlay.setDefaultButton(create);
        cancel.setOnAction(event -> overlay.close());
        create.setOnAction(event -> {
            Shape shape = (Shape) shapes.getSelectedToggle().getUserData();
            Project project = Project.createNew(name.getText().strip(),
                    shape.width(detail.getValue()), shape.height(detail.getValue()), speed.getValue());
            overlay.close();
            onCreate.accept(project);
        });
        Platform.runLater(() -> {
            name.requestFocus();
            name.selectAll();
        });
    }

    private static ToggleButton createShapeCard(Shape shape) {
        double scale = 46.0 / Math.max(shape.across, shape.down);
        Rectangle picture = new Rectangle(shape.across * scale, shape.down * scale);
        picture.getStyleClass().add("template-shape");
        StackPane box = new StackPane(picture);
        box.setMinHeight(52);
        Label title = new Label(shape.title);
        title.getStyleClass().add("choice-card-title");
        Label use = new Label(shape.use);
        use.getStyleClass().add("choice-card-text");
        VBox content = new VBox(2, box, title, use);
        content.setAlignment(Pos.CENTER);
        VBox.setMargin(title, new javafx.geometry.Insets(6, 0, 0, 0));

        ToggleButton card = new ToggleButton();
        card.setGraphic(content);
        card.setUserData(shape);
        card.setAccessibleText(shape.title);
        card.getStyleClass().add("choice-card");
        card.setPrefWidth(134);
        return card;
    }

    private static VBox field(String label, Node control) {
        Label name = new Label(label);
        name.getStyleClass().add("field-label");
        return new VBox(7, name, control);
    }

    private static Label note() {
        Label label = new Label();
        label.getStyleClass().add("field-note");
        return label;
    }
}
