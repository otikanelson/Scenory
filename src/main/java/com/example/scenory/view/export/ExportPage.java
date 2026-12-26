package com.example.scenory.view.export;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Consumer;

import com.example.scenory.ScenoryApplication;
import com.example.scenory.export.AnimationExporter;
import com.example.scenory.export.ExportDestination;
import com.example.scenory.export.ExportFormat;
import com.example.scenory.export.ExportQuality;
import com.example.scenory.export.ExportSettings;
import com.example.scenory.export.ExportShape;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;
import com.example.scenory.view.components.ChoiceBar;
import com.example.scenory.view.components.Overlay;
import com.example.scenory.view.dialogs.Dialogs;
import com.example.scenory.view.dialogs.FileNames;

import javafx.beans.value.ObservableValue;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;

/**
 * The page where an animation becomes a video, a GIF or a folder of pictures.
 *
 * The left side plays exactly what will be exported. The right side starts with where it is
 * going, which fills in everything else; each detail can then be changed.
 */
public final class ExportPage extends BorderPane {

    private static final int[] SIZES = {480, 720, 1080};
    private static final int MAX_REPEATS = 20;

    private final Stage stage;
    private final Project project;
    private final List<Frame> allFrames;
    private final Consumer<Path> onExported;
    private Overlay overlay;
    private Task<Boolean> task;
    private Path folder;
    /** The page is filling in several settings at once, which counts as one change. */
    private boolean updating;

    private final ExportPreview preview;
    private final Slider position = new Slider();
    private final Label positionLabel = new Label();
    private final Button playButton = new Button();

    private final ToggleGroup destinations = new ToggleGroup();
    private final Map<ExportDestination, ToggleButton> destinationCards = new EnumMap<>(ExportDestination.class);
    private final ChoiceBar<ExportFormat> format = new ChoiceBar<>(ExportFormat::toString, ExportFormat.values());
    private final ChoiceBar<ExportShape> shape = new ChoiceBar<>(ExportShape::toString, ExportShape.values());
    private final ComboBox<Integer> size = new ComboBox<>();
    private final Label sizeNote = createNote();
    private final ChoiceBar<ExportQuality> quality = new ChoiceBar<>(ExportQuality::toString, ExportQuality.values());
    private final Spinner<Integer> repeats = new Spinner<>(1, MAX_REPEATS, 1);
    private final ChoiceBar<Boolean> loop = new ChoiceBar<>(on -> on ? "For ever" : "Once", true, false);
    private final ChoiceBar<Boolean> transparent = new ChoiceBar<>(on -> on ? "See-through" : "Paper", true, false);
    private final ChoiceBar<Boolean> wholeAnimation = new ChoiceBar<>(all -> all ? "All" : "Part of it", true, false);
    private final Spinner<Integer> firstFrame;
    private final Spinner<Integer> lastFrame;
    private final TextField fileName = new TextField();
    private final Label extension = createNote();
    private final Label folderLabel = createNote();

    private final Label timesNote = createNote();
    private final HBox qualityRow = createRow("Quality", quality);
    private final HBox repeatRow;
    private final HBox loopRow = createRow("Repeats", loop);
    private final HBox transparentRow = createRow("Behind it", transparent);
    private final HBox rangeBox;
    private final VBox settings;
    private final Label summary = new Label();
    private final Button exportButton = new Button("Export");
    private final Button backButton = new Button("Back to drawing");
    private final StackPane footer = new StackPane();
    private final VBox readyFooter;

    private ExportPage(Stage stage, Project project, List<Frame> frames, Consumer<Path> onExported) {
        this.stage = stage;
        this.project = project;
        this.allFrames = List.copyOf(frames);
        this.onExported = onExported;
        this.folder = FileNames.startFolder(project).toPath();
        this.preview = new ExportPreview(project);
        this.firstFrame = createFrameSpinner(1);
        this.lastFrame = createFrameSpinner(allFrames.size());

        repeats.setEditable(true);
        repeats.setPrefWidth(76);
        commitWhenLeft(repeats);
        repeatRow = createRow("Play it", repeats, timesNote);
        Label to = createNote();
        to.setText("to");
        rangeBox = new HBox(8, firstFrame, to, lastFrame);
        rangeBox.setAlignment(Pos.CENTER_LEFT);

        settings = createSettings();
        readyFooter = createReadyFooter();
        footer.getChildren().add(readyFooter);
        footer.getStyleClass().add("export-footer");

        ScrollPane scroll = new ScrollPane(settings);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox side = new VBox(scroll, footer);
        side.getStyleClass().add("export-side");

        getStyleClass().add("export-page");
        setTop(createHeader());
        setCenter(createPreviewSide());
        setRight(side);

        addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                close();
            } else if (event.getCode() == KeyCode.SPACE && !isExporting()) {
                togglePreview();
            }
        });

        fillSizes();
        connect();
        fileName.setText(FileNames.fromProjectName(project.getName()));
        choose(switch (ExportShape.of(project)) {
            case VERTICAL -> ExportDestination.TIKTOK;
            case WIDESCREEN -> ExportDestination.YOUTUBE;
            default -> ExportDestination.WHATSAPP;
        });
        preview.play();
    }

    /**
     * Opens the page over the editor.
     *
     * @param onExported told where the export is, each time one succeeds
     */
    public static ExportPage open(Stage stage, Project project, List<Frame> frames, Consumer<Path> onExported) {
        ExportPage page = new ExportPage(stage, project, frames, onExported);
        page.overlay = Overlay.showPage(stage.getScene(), page).requireAnswer(); // Escape is handled below
        return page;
    }

    /** True while a file is being written, when the window should stay open. */
    public boolean isExporting() {
        return task != null && task.isRunning();
    }

    private void close() {
        if (!isExporting()) {
            overlay.close();
        }
    }

    // ---------------------------------------------------------------- building the page

    private Node createHeader() {
        SVGPath arrow = new SVGPath();
        arrow.setContent("M8,1 L2,7 L8,13");
        arrow.getStyleClass().add("back-icon");
        backButton.setGraphic(arrow);
        backButton.setOnAction(event -> close());
        Label title = new Label("Export");
        title.getStyleClass().add("export-title");
        Label name = new Label(project.getName());
        name.getStyleClass().add("dialog-text");
        HBox header = new HBox(16, backButton, title, name);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("export-header");
        return header;
    }

    private Node createPreviewSide() {
        VBox.setVgrow(preview, Priority.ALWAYS);
        playButton.setMinWidth(76);
        playButton.getStyleClass().add("playback-button");
        playButton.setOnAction(event -> togglePreview());
        position.setMin(0);
        position.setFocusTraversable(false);
        HBox.setHgrow(position, Priority.ALWAYS);
        position.valueProperty().addListener((observable, before, after) -> {
            int index = (int) Math.round(after.doubleValue());
            if (index != preview.positionProperty().get()) {
                preview.showFrame(index); // moved by hand, not by the animation
            }
        });
        positionLabel.getStyleClass().add("property-value");
        positionLabel.setMinWidth(112);
        positionLabel.setAlignment(Pos.CENTER_RIGHT);
        HBox controls = new HBox(12, playButton, position, positionLabel);
        controls.setAlignment(Pos.CENTER_LEFT);

        preview.playingProperty().addListener((observable, before, playing) -> updatePlayButton());
        updatePlayButton();
        VBox side = new VBox(16, preview, controls);
        side.getStyleClass().add("export-preview");
        return side;
    }

    private void updatePlayButton() {
        boolean playing = preview.playingProperty().get();
        SVGPath icon = new SVGPath();
        icon.setContent(playing ? "M1,1 H11 V11 H1 Z" : "M1,0 L11,6 L1,12 Z");
        icon.getStyleClass().add("playback-icon");
        playButton.setGraphic(icon);
        playButton.setText(playing ? "Stop" : "Play");
    }

    private void togglePreview() {
        if (preview.playingProperty().get()) {
            preview.pause();
        } else {
            preview.play();
        }
    }

    private VBox createSettings() {
        TilePane cards = new TilePane(8, 8);
        cards.setPrefColumns(3);
        for (ExportDestination destination : ExportDestination.values()) {
            Label name = new Label(destination.toString());
            name.getStyleClass().add("choice-card-title");
            Label description = new Label(destination.getDescription());
            description.getStyleClass().add("choice-card-text");
            VBox words = new VBox(2, name, description);
            words.setAlignment(Pos.CENTER_LEFT);
            ToggleButton card = new ToggleButton();
            card.setGraphic(words);
            card.setAccessibleText(destination + ", " + destination.getDescription());
            card.setToggleGroup(destinations);
            card.setPrefWidth(126);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("choice-card");
            card.setOnAction(event -> choose(destination));
            destinationCards.put(destination, card);
            cards.getChildren().add(card);
        }

        size.setPrefWidth(196);
        size.setButtonCell(createSizeCell());
        size.setCellFactory(list -> createSizeCell());
        HBox.setHgrow(fileName, Priority.ALWAYS);
        Button change = new Button("Change folder");
        change.setMinWidth(Region.USE_PREF_SIZE);
        change.setOnAction(event -> chooseFolder());
        folderLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(folderLabel, Priority.ALWAYS);
        // The end of a path says more than its beginning.
        folderLabel.setTextOverrun(javafx.scene.control.OverrunStyle.LEADING_ELLIPSIS);
        folderLabel.setMinWidth(40);

        VBox all = new VBox(10,
                createHeading("Where is it going?"), cards,
                createHeading("Details"),
                createRow("Format", format), createRow("Shape", shape),
                createRow("Size", size, sizeNote),
                qualityRow, repeatRow, loopRow, transparentRow,
                createRow("Frames", wholeAnimation, rangeBox),
                createHeading("Save as"),
                createRow("Name", fileName, extension), createRow("Folder", folderLabel, change));
        all.getStyleClass().add("export-settings");
        return all;
    }

    private VBox createReadyFooter() {
        summary.getStyleClass().add("dialog-text");
        summary.setWrapText(true);
        exportButton.getStyleClass().add("export-now");
        exportButton.setMaxWidth(Double.MAX_VALUE);
        exportButton.setOnAction(event -> export());
        return new VBox(10, summary, exportButton);
    }

    private static Label createHeading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("export-heading");
        return label;
    }

    private static Label createNote() {
        Label label = new Label();
        label.getStyleClass().add("field-note");
        return label;
    }

    private static HBox createRow(String name, Node... controls) {
        Label label = new Label(name);
        label.getStyleClass().add("property-label");
        label.setMinWidth(62);
        HBox row = new HBox(8, label);
        row.getChildren().addAll(controls);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinHeight(32);
        return row;
    }

    private Spinner<Integer> createFrameSpinner(int value) {
        Spinner<Integer> spinner = new Spinner<>(1, allFrames.size(), value);
        spinner.setEditable(true);
        spinner.setPrefWidth(76);
        commitWhenLeft(spinner);
        return spinner;
    }

    /** A number that was typed counts as soon as something else is clicked, not only after Enter. */
    private static void commitWhenLeft(Spinner<Integer> spinner) {
        spinner.getEditor().setTextFormatter(new javafx.scene.control.TextFormatter<>(
                change -> change.getControlNewText().matches("\\d{0,5}") ? change : null));
        spinner.focusedProperty().addListener((observable, before, focused) -> {
            if (!focused) {
                if (spinner.getEditor().getText().isEmpty()) {
                    spinner.getEditor().setText(String.valueOf(spinner.getValue()));
                }
                spinner.increment(0);
            }
        });
    }

    private void fillSizes() {
        TreeSet<Integer> sizes = new TreeSet<>();
        for (int option : SIZES) {
            sizes.add(option);
        }
        sizes.add(ExportShape.naturalSize(project));
        size.getItems().setAll(sizes);
        size.setValue(ExportShape.naturalSize(project));
    }

    private ListCell<Integer> createSizeCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Integer shorter, boolean empty) {
                super.updateItem(shorter, empty);
                if (empty || shorter == null) {
                    setText(null);
                    return;
                }
                ExportShape.Size pixels = shape.getValue().size(project, shorter);
                boolean asDrawn = pixels.width() == project.getWidth() && pixels.height() == project.getHeight();
                setText(pixels + (asDrawn ? ", as drawn" : ""));
            }
        };
    }

    // ---------------------------------------------------------------- reacting to choices

    private void connect() {
        for (ObservableValue<?> value : new ObservableValue<?>[] {format.valueProperty(), shape.valueProperty(),
                size.valueProperty(), quality.valueProperty()}) {
            value.addListener((observable, before, after) -> {
                if (!updating) {
                    destinations.selectToggle(null); // no longer what that place suggests
                    update();
                }
            });
        }
        for (ObservableValue<?> value : new ObservableValue<?>[] {repeats.valueProperty(), loop.valueProperty(),
                transparent.valueProperty(), wholeAnimation.valueProperty(), fileName.textProperty()}) {
            value.addListener((observable, before, after) -> update());
        }
        // The two ends of the range push each other along.
        firstFrame.valueProperty().addListener((observable, before, first) -> {
            if (first > lastFrame.getValue()) {
                lastFrame.getValueFactory().setValue(first);
            }
            update();
        });
        lastFrame.valueProperty().addListener((observable, before, last) -> {
            if (last < firstFrame.getValue()) {
                firstFrame.getValueFactory().setValue(last);
            }
            update();
        });
        preview.positionProperty().addListener((observable, before, after) -> updatePosition());
    }

    private void choose(ExportDestination destination) {
        updating = true;
        destinationCards.get(destination).setSelected(true);
        format.setValue(destination.getFormat());
        shape.setValue(destination.getShape());
        quality.setValue(destination.getQuality());
        size.setValue(destination.suggestSize(project, size.getItems()));
        updating = false;
        update();
    }

    private void update() {
        if (updating || size.getValue() == null) {
            return;
        }
        ExportFormat chosen = format.getValue();
        setShown(qualityRow, chosen == ExportFormat.MP4);
        setShown(repeatRow, chosen == ExportFormat.MP4);
        setShown(loopRow, chosen == ExportFormat.GIF);
        setShown(transparentRow, chosen == ExportFormat.PNG_SEQUENCE);
        setShown(rangeBox, !wholeAnimation.getValue());

        // The sizes are written differently for each shape.
        size.setButtonCell(createSizeCell());
        size.setCellFactory(list -> createSizeCell());
        sizeNote.setText(shape.getValue().scale(project, size.getValue()) > 1.01 ? "Enlarged, a bit softer" : "");
        timesNote.setText(repeats.getValue() == 1 ? "time" : "times in a row");
        extension.setText(chosen.isFolder() ? "(a folder)" : chosen.getExtension());
        folderLabel.setText(folder.toString());

        List<Frame> frames = getFrames();
        preview.setSize(getSize());
        preview.setTransparent(chosen == ExportFormat.PNG_SEQUENCE && transparent.getValue());
        preview.setFrames(frames);
        position.setMax(Math.max(1, frames.size() - 1));
        position.setDisable(frames.size() == 1);
        updatePosition();

        double seconds = (double) frames.size() * getRepeats() / project.getFps();
        String length = chosen.isFolder()
                ? frames.size() + (frames.size() == 1 ? " picture" : " pictures")
                : String.format("%.1f seconds at %d fps", seconds, project.getFps());
        summary.setText(length + ", " + getSize());
        exportButton.setText(switch (chosen) {
            case MP4 -> "Export video";
            case GIF -> "Export GIF";
            case PNG_SEQUENCE -> "Export pictures";
        });
        exportButton.setDisable(fileName.getText().isBlank());
        showFooter(readyFooter);
    }

    private static void setShown(Node node, boolean shown) {
        node.setVisible(shown);
        node.setManaged(shown);
    }

    private void updatePosition() {
        int index = Math.max(0, preview.positionProperty().get());
        position.setValue(index);
        int number = index + (wholeAnimation.getValue() ? 1 : firstFrame.getValue());
        positionLabel.setText("Frame " + number + " of " + allFrames.size());
    }

    private List<Frame> getFrames() {
        return wholeAnimation.getValue() ? allFrames
                : allFrames.subList(firstFrame.getValue() - 1, lastFrame.getValue());
    }

    private int getRepeats() {
        return format.getValue() == ExportFormat.MP4 ? repeats.getValue() : 1;
    }

    private ExportShape.Size getSize() {
        return shape.getValue().size(project, size.getValue());
    }

    private void chooseFolder() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose where to save it");
        chooser.setInitialDirectory(folder.toFile());
        File chosen = chooser.showDialog(stage);
        if (chosen != null) {
            folder = chosen.toPath();
            update();
        }
    }

    // ---------------------------------------------------------------- exporting

    private Optional<Path> findTarget() {
        String name = FileNames.fromProjectName(fileName.getText());
        String ending = format.getValue().getExtension();
        if (!ending.isEmpty() && name.toLowerCase().endsWith(ending)) {
            name = name.substring(0, name.length() - ending.length());
        }
        Path target = folder.resolve(name + ending);
        if (!Files.exists(target)) {
            return Optional.of(target);
        }
        if (format.getValue().isFolder()) {
            // An older folder of pictures is never touched.
            for (int number = 2; Files.exists(target); number++) {
                target = folder.resolve(name + " " + number);
            }
            return Optional.of(target);
        }
        return Dialogs.confirm(stage, "Replace the file?",
                "\u201C" + target.getFileName() + "\u201D is already in that folder.", "Replace")
                ? Optional.of(target) : Optional.empty();
    }

    private void export() {
        Optional<Path> target = findTarget();
        if (target.isEmpty()) {
            return;
        }
        ExportSettings chosen = new ExportSettings(format.getValue(), target.get(), getSize(), quality.getValue(),
                getRepeats(), loop.getValue(), transparent.getValue());
        List<Frame> frames = List.copyOf(getFrames());
        preview.pause(); // leaves the computer free for the export

        long started = System.nanoTime();
        task = new Task<>() {
            @Override
            protected Boolean call() throws Exception {
                return AnimationExporter.export(project, frames, chosen, (done, total) -> {
                    updateProgress(done, total);
                    updateMessage(describeProgress(done, total, System.nanoTime() - started));
                }, this::isCancelled);
            }
        };
        task.setOnSucceeded(event -> {
            finish();
            onExported.accept(target.get());
            showFooter(createDoneFooter(target.get()));
        });
        task.setOnCancelled(event -> {
            finish();
            showFooter(readyFooter);
        });
        task.setOnFailed(event -> {
            finish();
            showFooter(readyFooter);
            Dialogs.showError(stage, "The export didn't work", FileNames.explain(task.getException()));
        });

        settings.setDisable(true);
        backButton.setDisable(true);
        showFooter(createProgressFooter());
        Thread thread = new Thread(task, "export");
        thread.setDaemon(true);
        thread.start();
    }

    private void finish() {
        settings.setDisable(false);
        backButton.setDisable(false);
    }

    private static String describeProgress(int done, int total, long nanos) {
        String text = "Frame " + done + " of " + total;
        double left = nanos / 1e9 / done * (total - done);
        // Early guesses are wild, and the last second isn't worth mentioning.
        return nanos > 1_000_000_000L && left >= 1.5
                ? text + ", about " + Math.round(left) + " seconds left" : text;
    }

    private void showFooter(Node shown) {
        footer.getChildren().setAll(shown);
    }

    private Node createProgressFooter() {
        ProgressBar bar = new ProgressBar();
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.progressProperty().bind(task.progressProperty());
        Label message = new Label();
        message.getStyleClass().add("dialog-text");
        message.textProperty().bind(task.messageProperty());
        HBox.setHgrow(message, Priority.ALWAYS);
        message.setMaxWidth(Double.MAX_VALUE);
        Button cancel = new Button("Cancel");
        cancel.setOnAction(event -> task.cancel());
        HBox row = new HBox(12, message, cancel);
        row.setAlignment(Pos.CENTER_LEFT);
        return new VBox(12, bar, row);
    }

    private Node createDoneFooter(Path exported) {
        SVGPath tick = new SVGPath();
        tick.setContent("M2,8 L6.5,12.5 L15,3");
        tick.getStyleClass().add("done-tick");
        StackPane badge = new StackPane(tick);
        badge.getStyleClass().add("done-badge");
        badge.setMinSize(34, 34);
        badge.setMaxSize(34, 34);
        Label title = new Label("Ready to share");
        title.getStyleClass().add("choice-card-title");
        Label name = new Label(exported.getFileName() + describeSize(exported));
        name.getStyleClass().add("dialog-text");
        HBox result = new HBox(12, badge, new VBox(1, title, name));
        result.setAlignment(Pos.CENTER_LEFT);

        List<Node> buttons = new ArrayList<>();
        Button open = new Button(Files.isDirectory(exported) ? "Open folder" : "Open it");
        open.getStyleClass().add("dialog-button-primary");
        open.setOnAction(event -> ScenoryApplication.openFile(exported));
        buttons.add(open);
        if (!Files.isDirectory(exported)) {
            Button show = new Button("Show in folder");
            show.setOnAction(event -> ScenoryApplication.openFile(exported.getParent()));
            buttons.add(show);
        }
        Button again = new Button("Export another");
        again.setOnAction(event -> showFooter(readyFooter));
        buttons.add(again);
        HBox row = new HBox(8);
        row.getChildren().addAll(buttons);
        VBox done = new VBox(12, result, row);
        done.setPadding(new Insets(0));
        return done;
    }

    private static String describeSize(Path file) {
        if (Files.isDirectory(file)) {
            return "";
        }
        try {
            long bytes = Files.size(file);
            return bytes < 1_000_000 ? ", " + Math.max(1, bytes / 1000) + " KB"
                    : String.format(", %.1f MB", bytes / 1e6);
        } catch (IOException e) {
            return ""; // only a detail
        }
    }
}
