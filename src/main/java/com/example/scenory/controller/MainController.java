package com.example.scenory.controller;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.example.scenory.commands.CommandManager;
import com.example.scenory.commands.FrameEditCommand;
import com.example.scenory.commands.FrameListCommand;
import com.example.scenory.drawing.Artboard;
import com.example.scenory.drawing.Pictures;
import com.example.scenory.enums.DrawingTool;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;
import com.example.scenory.persistence.ProjectFile;
import com.example.scenory.persistence.RecentProjects;
import com.example.scenory.playback.FramePlayer;
import com.example.scenory.view.components.DrawingCanvas;
import com.example.scenory.view.components.Overlay;
import com.example.scenory.view.dialogs.Dialogs;
import com.example.scenory.view.dialogs.FileNames;
import com.example.scenory.view.dialogs.NewProjectDialog;
import com.example.scenory.view.export.ExportPage;
import com.example.scenory.view.templates.config.StatusPanelConfig;
import com.example.scenory.view.templates.config.TimelinePanelConfig;
import com.example.scenory.view.templates.config.ToolsPanelConfig;
import com.example.scenory.view.templates.panels.StatusPanelTemplate;
import com.example.scenory.view.templates.panels.TimelinePanelTemplate;
import com.example.scenory.view.templates.panels.ToolsPanelTemplate;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Slider;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/**
 * The editor: connects the tools, the canvas, the frames and the menus.
 *
 * The frame being edited lives on the canvas's {@link Artboard}. It is packed back into
 * its {@link Frame} by {@link #storeCurrentFrame()} whenever something else needs it:
 * another frame is shown, or the project is saved, played or exported.
 */
public class MainController {

    private static final int THUMBNAIL_WIDTH = 200;
    private static final int THUMBNAIL_HEIGHT = 120;
    private static final double MIN_ZOOM = 0.1;
    private static final double MAX_ZOOM = 8;
    private static final double ZOOM_STEP = 1.2;
    private static final double CANVAS_MARGIN = 20;

    @FXML private BorderPane mainBorderPane;
    @FXML private MenuItem undoMenuItem;
    @FXML private MenuItem redoMenuItem;
    @FXML private Slider brushSizeSlider;
    @FXML private Label brushSizeValue;
    @FXML private Slider opacitySlider;
    @FXML private Label opacityValue;
    @FXML private ColorPicker colorPicker;
    @FXML private ToggleButton onionSkinToggle;
    @FXML private ScrollPane canvasScrollPane;
    @FXML private StackPane canvasHolder;
    @FXML private VBox toolsPanelContainer;
    @FXML private HBox timelinePanelContainer;
    @FXML private HBox statusPanelContainer;
    @FXML private HBox messageBox;
    @FXML private Label toolName;
    @FXML private Button undoButton;
    @FXML private Button redoButton;
    @FXML private HBox colorBox;
    @FXML private Button zoomButton;
    @FXML private Label paperHint;

    private ToolsPanelTemplate toolsPanel;
    private TimelinePanelTemplate timelinePanel;
    private StatusPanelTemplate statusPanel;
    private ToggleButton loopToggle;
    private ComboBox<Integer> speedBox;

    private Stage stage;
    private Project project;
    private boolean unsaved;

    private DrawingCanvas canvas;
    private double zoom = 1;
    private boolean fitToWindow = true;

    private DrawingTool tool = DrawingTool.PENCIL;
    private final Map<DrawingTool, Double> toolSizes = new EnumMap<>(DrawingTool.class);

    private Frame currentFrame;
    /** The artboard has changes that aren't packed into the current frame yet. */
    private boolean artboardChanged;
    private final Map<Frame, Image> thumbnails = new IdentityHashMap<>();
    private final CommandManager history = new CommandManager();

    private ExportPage exportPage;
    private FramePlayer player;
    private int playingIndex;

    // ---------------------------------------------------------------- setting up

    @FXML
    private void initialize() {
        createToolsPanel();
        createTimelinePanel();
        createStatusPanel();
        connectBrushControls();

        undoMenuItem.textProperty().bind(history.undoDescriptionProperty());
        undoMenuItem.disableProperty().bind(history.canUndoProperty().not());
        redoMenuItem.textProperty().bind(history.redoDescriptionProperty());
        redoMenuItem.disableProperty().bind(history.canRedoProperty().not());
        undoButton.disableProperty().bind(history.canUndoProperty().not());
        redoButton.disableProperty().bind(history.canRedoProperty().not());

        onionSkinToggle.selectedProperty().addListener((observable, before, after) -> updateOnionSkin());
        mainBorderPane.addEventFilter(KeyEvent.KEY_PRESSED, this::handleKey);
        canvasScrollPane.addEventFilter(ScrollEvent.SCROLL, this::handleScroll);
        canvasScrollPane.viewportBoundsProperty().addListener((observable, before, after) -> {
            if (fitToWindow) {
                fitToWindow();
            }
        });
        enableMiddleButtonPanning();
    }

    private void createToolsPanel() {
        toolsPanel = new ToolsPanelTemplate(ToolsPanelConfig.builder()
                .toolSpacing(4)
                .showLabels(true)
                .iconSize(24)
                .selectionMode(ToolsPanelConfig.SelectionMode.SINGLE)
                .initialSelection(DrawingTool.PENCIL.name())
                .build());
        toolsPanel.setAlignment(Pos.TOP_CENTER);
        toolsPanel.setPadding(new Insets(10, 8, 10, 8));

        addTool(DrawingTool.PENCIL, "M2,14 L2,11 L11,2 L14,5 L5,14 Z", true, "P");
        addTool(DrawingTool.ERASER, "M6,14 L1,9 L9,1 L15,7 L8,14 Z M5,5 L11,11", false, "E");
        addTool(DrawingTool.LINE, "M2,14 L14,2", false, "L");
        addTool(DrawingTool.RECTANGLE, "M1,3 H15 V13 H1 Z", false, "R");
        addTool(DrawingTool.CIRCLE, "M8,2 A6,6 0 1,1 7.99,2 Z", false, "C");
        toolsPanelContainer.getChildren().add(toolsPanel);
    }

    private void addTool(DrawingTool added, String path, boolean solid, String key) {
        toolSizes.put(added, added.getDefaultSize());
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add(solid ? "tool-icon-glyph" : "tool-icon-glyph-outline");
        toolsPanel.addTool(added.name(), icon, added.getDisplayName(), id -> selectTool(DrawingTool.valueOf(id)));
        toolsPanel.setToolTooltip(added.name(), added.getDisplayName() + " (" + key + ")");
    }

    private ContextMenu createFrameMenu() {
        return new ContextMenu(
                createMenuItem("Add frame after", this::addFrame),
                createMenuItem("Duplicate", this::duplicateFrame),
                createMenuItem("Move earlier", this::moveFrameEarlier),
                createMenuItem("Move later", this::moveFrameLater),
                new SeparatorMenuItem(),
                createMenuItem("Delete", this::deleteFrame));
    }

    private static MenuItem createMenuItem(String text, Runnable action) {
        MenuItem item = new MenuItem(text);
        item.setOnAction(event -> action.run());
        return item;
    }

    private void createTimelinePanel() {
        timelinePanel = new TimelinePanelTemplate(TimelinePanelConfig.builder()
                .frameMarkerDimensions(112, 63)
                .showPlaybackButton(true)
                .showAddFrameButton(true)
                .onFrameSelect(number -> showFrame(number - 1))
                .onPlaybackToggle(playing -> togglePlayback())
                .build());
        timelinePanel.setOnAddFrame(this::addFrame);
        timelinePanel.addFrameAction("Duplicate", "Add a copy of this frame after it (Ctrl+D)", this::duplicateFrame);
        timelinePanel.addFrameAction("Delete", "Delete this frame (Delete)", this::deleteFrame);
        timelinePanel.setOnReorder((from, to) -> moveFrame(from - 1, to - 1));
        timelinePanel.setFrameContextMenu(this::createFrameMenu);

        loopToggle = new ToggleButton("Loop");
        loopToggle.setSelected(true);
        loopToggle.getStyleClass().add("option-toggle");
        loopToggle.setTooltip(new Tooltip("Start again when the animation ends"));
        loopToggle.selectedProperty().addListener((observable, before, loop) -> {
            if (player != null) {
                player.setLoop(loop);
            }
        });
        speedBox = new ComboBox<>();
        speedBox.getItems().setAll(NewProjectDialog.SPEEDS);
        speedBox.getStyleClass().add("speed-box");
        speedBox.setTooltip(new Tooltip("Frames a second"));
        speedBox.setOnAction(event -> changeSpeed());
        Label unit = new Label("fps");
        unit.getStyleClass().add("property-label");
        timelinePanel.addControl(loopToggle);
        timelinePanel.addControl(speedBox);
        timelinePanel.addControl(unit);
        HBox.setHgrow(timelinePanel, javafx.scene.layout.Priority.ALWAYS);
        timelinePanelContainer.getChildren().add(timelinePanel);
    }

    private void createStatusPanel() {
        statusPanel = new StatusPanelTemplate(StatusPanelConfig.builder()
                .initialFrameInfo(1, 1)
                .showZoom(false) // next to the zoom buttons instead
                .showFPS(false)  // next to the play button instead
                .showFrameInfo(true)
                .build());
        statusPanelContainer.getChildren().add(0, statusPanel);
    }

    private void connectBrushControls() {
        brushSizeSlider.valueProperty().addListener((observable, before, after) -> {
            double size = Math.round(after.doubleValue());
            toolSizes.put(tool, size);
            brushSizeValue.setText((int) size + "px");
            if (canvas != null) {
                canvas.setBrushSize(size);
            }
        });
        opacitySlider.valueProperty().addListener((observable, before, after) -> {
            opacityValue.setText(Math.round(after.doubleValue()) + "%");
            if (canvas != null) {
                canvas.setBrushOpacity(after.doubleValue() / 100);
            }
        });
        colorPicker.setValue(Color.BLACK);
        colorPicker.valueProperty().addListener((observable, before, after) -> {
            canvas.setColor(after);
            if (tool == DrawingTool.ERASER) {
                selectTool(DrawingTool.PENCIL); // choosing a colour means wanting to draw with it
            }
        });
    }

    /** Called once by {@link Navigator}, after the editor is in the window. */
    void open(Stage window, Project opened) {
        stage = window;
        stage.setOnCloseRequest(event -> {
            boolean exporting = exportPage != null && exportPage.isExporting();
            if (exporting || Overlay.isCardOpen(stage.getScene()) || !confirmLeaving()) {
                event.consume();
            }
        });
        showProject(opened);
    }

    private void showProject(Project shown) {
        stopPlayback();
        project = shown;
        history.clearHistory();
        thumbnails.clear();
        currentFrame = null;
        artboardChanged = false;
        unsaved = false;

        canvas = new DrawingCanvas(project.getWidth(), project.getHeight(), Color.web(project.getBackgroundColor()));
        canvas.setOnEdit(this::strokeDrawn);
        canvas.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> paperHint.setVisible(false));
        canvas.setColor(colorPicker.getValue());
        canvas.setBrushOpacity(opacitySlider.getValue() / 100);
        canvasHolder.getChildren().setAll(new Group(canvas));
        selectTool(tool);

        if (!speedBox.getItems().contains(project.getFps())) {
            speedBox.getItems().add(project.getFps());
            speedBox.getItems().sort(null);
        }
        speedBox.setValue(project.getFps());

        Image blank = toImage(Pictures.thumbnail(canvas.getArtboard().getPage(),
                project.getBackgroundArgb(), THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT));
        getFrames().forEach(frame -> thumbnails.put(frame, blank));
        updateTimeline();
        showFrame(0);
        loadThumbnails();
        updateTitle();
        showMessage(project.getFile() == null ? "Draw your first frame, then choose New frame to add the next one" : "");

        fitToWindow = true;
        Platform.runLater(() -> {
            fitToWindow();
            canvas.requestFocus();
        });
    }

    /** Fills in the frame pictures of an opened project without making the user wait for them. */
    private void loadThumbnails() {
        Project loading = project;
        List<Frame> drawn = getFrames().stream().filter(frame -> !frame.isBlank()).toList();
        Thread thread = new Thread(() -> {
            for (Frame frame : drawn) {
                byte[] png = frame.getImage();
                if (project != loading || png == null) {
                    continue;
                }
                try {
                    BufferedImage small = Pictures.thumbnail(Pictures.fromPng(png), loading.getBackgroundArgb(),
                            THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT);
                    Platform.runLater(() -> {
                        // Skip it if the frame was drawn on in the meantime.
                        if (project == loading && frame.getImage() == png && !(frame == currentFrame && artboardChanged)) {
                            setThumbnail(frame, toImage(small));
                        }
                    });
                } catch (IOException e) {
                    System.err.println("Could not read a frame: " + e.getMessage());
                }
            }
        }, "thumbnails");
        thread.setDaemon(true);
        thread.start();
    }

    // ---------------------------------------------------------------- frames

    private List<Frame> getFrames() {
        return project.getActiveScene().getFrames();
    }

    private int getCurrentIndex() {
        return getFrames().indexOf(currentFrame);
    }

    /** True while the mouse is halfway through a stroke, when nothing else may change the page. */
    private boolean isBusy() {
        return canvas.getArtboard().isDrawing();
    }

    private void showFrame(int index) {
        if (isBusy()) {
            return;
        }
        stopPlayback();
        int shown = Math.max(0, Math.min(index, getFrames().size() - 1));
        Frame frame = getFrames().get(shown);
        if (frame != currentFrame) {
            storeCurrentFrame();
            currentFrame = frame;
            canvas.getArtboard().load(readFrame(frame));
            canvas.repaintAll();
        }
        updateOnionSkin();
        updateSelection(shown);
        updatePaperHint();
    }

    private BufferedImage readFrame(Frame frame) {
        if (frame.isBlank()) {
            return null;
        }
        try {
            return Pictures.fromPng(frame.getImage());
        } catch (IOException e) {
            showMessage("This frame couldn't be read, so it is shown blank");
            return null;
        }
    }

    /** Packs what is on the artboard into the current frame. */
    private void storeCurrentFrame() {
        if (currentFrame != null && artboardChanged) {
            Artboard artboard = canvas.getArtboard();
            currentFrame.setImage(artboard.isBlank() ? null : Pictures.toPng(artboard.getPage()));
            artboardChanged = false;
        }
    }

    private void updateSelection(int index) {
        timelinePanel.showSelectedFrame(index + 1);
        statusPanel.setFrameInfo(index + 1, getFrames().size());
    }

    private void updateTimeline() {
        timelinePanel.setFrames(getFrames().stream().map(thumbnails::get).toList());
    }

    /** Points at the paper until something has been drawn. */
    private void updatePaperHint() {
        paperHint.setVisible(getFrames().size() == 1 && currentFrame.isBlank() && canvas.getArtboard().isBlank());
    }

    private void updateOnionSkin() {
        int index = getCurrentIndex();
        canvas.setOnionSkin(onionSkinToggle.isSelected() && index > 0 ? readFrame(getFrames().get(index - 1)) : null);
    }

    private void setThumbnail(Frame frame, Image image) {
        thumbnails.put(frame, image);
        timelinePanel.setFrameImage(getFrames().indexOf(frame) + 1, image);
    }

    private void updateCurrentThumbnail() {
        setThumbnail(currentFrame, toImage(Pictures.thumbnail(canvas.getArtboard().getPage(),
                project.getBackgroundArgb(), THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT)));
    }

    private static Image toImage(BufferedImage picture) {
        int width = picture.getWidth();
        int height = picture.getHeight();
        BufferedImage opaque = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
        opaque.createGraphics().drawImage(picture, 0, 0, null);
        WritableImage image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbPreInstance(),
                ((DataBufferInt) opaque.getRaster().getDataBuffer()).getData(), 0, width);
        return image;
    }

    @FXML
    private void addFrame() {
        insertNewFrame("add frame", new Frame());
    }

    @FXML
    private void duplicateFrame() {
        if (!isBusy()) {
            storeCurrentFrame();
            Frame copy = currentFrame.duplicate();
            insertNewFrame("duplicate frame", copy);
        }
    }

    private void insertNewFrame(String description, Frame added) {
        if (isBusy()) {
            return;
        }
        stopPlayback();
        int index = getCurrentIndex();
        if (!added.isBlank()) {
            thumbnails.put(added, thumbnails.get(currentFrame));
        }
        change(new FrameListCommand(description,
                () -> insertFrame(index + 1, added),
                () -> removeFrame(index + 1, index)));
        showMessage("Frame " + (index + 2) + " added. Ctrl+Z removes it");
    }

    @FXML
    private void deleteFrame() {
        if (isBusy()) {
            return;
        }
        stopPlayback();
        if (getFrames().size() == 1) {
            showMessage("An animation needs at least one frame. Use Edit > Clear frame to empty it");
            return;
        }
        int index = getCurrentIndex();
        Frame deleted = currentFrame;
        change(new FrameListCommand("delete frame",
                () -> removeFrame(index, index),
                () -> insertFrame(index, deleted)));
        showMessage("Frame " + (index + 1) + " deleted. Ctrl+Z brings it back");
    }

    @FXML
    private void moveFrameEarlier() {
        moveFrame(getCurrentIndex(), getCurrentIndex() - 1);
    }

    @FXML
    private void moveFrameLater() {
        moveFrame(getCurrentIndex(), getCurrentIndex() + 1);
    }

    private void moveFrame(int from, int to) {
        if (isBusy() || from == to || to < 0 || to >= getFrames().size()) {
            return;
        }
        stopPlayback();
        change(new FrameListCommand("move frame",
                () -> reorderFrame(from, to),
                () -> reorderFrame(to, from)));
    }

    // The three ways the list of frames changes. Only undoable commands call these.

    private void insertFrame(int index, Frame frame) {
        thumbnails.computeIfAbsent(frame, added -> toImage(Pictures.thumbnail(
                new BufferedImage(project.getWidth(), project.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE),
                project.getBackgroundArgb(), THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT)));
        getFrames().add(index, frame);
        updateTimeline();
        showFrame(index);
    }

    private void removeFrame(int index, int thenShow) {
        storeCurrentFrame(); // the frame keeps its drawing in case it comes back
        getFrames().remove(index);
        updateTimeline();
        showFrame(thenShow);
    }

    private void reorderFrame(int from, int to) {
        getFrames().add(to, getFrames().remove(from));
        updateTimeline();
        showFrame(to);
    }

    @FXML
    private void previousFrame() {
        showFrame((player != null ? playingIndex : getCurrentIndex()) - 1);
    }

    @FXML
    private void nextFrame() {
        showFrame((player != null ? playingIndex : getCurrentIndex()) + 1);
    }

    // ---------------------------------------------------------------- drawing

    private void selectTool(DrawingTool selected) {
        tool = selected;
        toolsPanel.selectTool(selected.name());
        canvas.setTool(selected);
        toolName.setText(selected.getDisplayName());
        colorBox.setDisable(selected == DrawingTool.ERASER);
        brushSizeSlider.setValue(toolSizes.get(selected));
        canvas.setBrushSize(toolSizes.get(selected));
    }

    /** A stroke was drawn. It is already on the page, so it only needs remembering. */
    private void strokeDrawn(DrawingTool used, Artboard.Edit edit) {
        artboardChanged = true;
        history.remember(new FrameEditCommand(used.getDisplayName().toLowerCase(), currentFrame, edit, this::applyPixels));
        updateCurrentThumbnail();
        updatePaperHint();
        markUnsaved();
        showMessage("");
    }

    private void applyPixels(Frame frame, int x, int y, int width, int height, int[] pixels) {
        showFrame(getFrames().indexOf(frame));
        canvas.getArtboard().setPixels(x, y, width, height, pixels);
        canvas.repaint(new java.awt.Rectangle(x, y, width, height));
        artboardChanged = true;
        updateCurrentThumbnail();
        updatePaperHint();
    }

    @FXML
    private void clearCanvas() {
        if (isBusy()) {
            return;
        }
        stopPlayback();
        Artboard.Edit edit = canvas.getArtboard().clear();
        if (edit != null) {
            canvas.repaintAll();
            artboardChanged = true;
            history.remember(new FrameEditCommand("clear frame", currentFrame, edit, this::applyPixels));
            updateCurrentThumbnail();
            updatePaperHint();
            markUnsaved();
        }
    }

    /** Does something that can be undone. */
    private void change(FrameListCommand command) {
        history.execute(command);
        markUnsaved();
        showMessage("");
    }

    @FXML
    private void undo() {
        if (!isBusy()) {
            stopPlayback();
            if (history.undo()) {
                markUnsaved();
                showMessage("");
            }
        }
    }

    @FXML
    private void redo() {
        if (!isBusy()) {
            stopPlayback();
            if (history.redo()) {
                markUnsaved();
                showMessage("");
            }
        }
    }

    // ---------------------------------------------------------------- playback

    @FXML
    private void togglePlayback() {
        if (player != null) {
            showFrame(playingIndex); // stops, and stays on the frame that was showing
            return;
        }
        if (isBusy()) {
            timelinePanel.setPlaybackState(false);
            return;
        }
        if (getFrames().size() == 1) {
            timelinePanel.setPlaybackState(false);
            showMessage("Add a second frame to see it move (press N)");
            return;
        }
        storeCurrentFrame();
        int current = getCurrentIndex();
        playingIndex = current == getFrames().size() - 1 ? 0 : current;
        player = new FramePlayer(project, getFrames(), playingIndex, loopToggle.isSelected(),
                new FramePlayer.Listener() {
                    @Override
                    public void showFrame(int index, BufferedImage picture) {
                        playingIndex = index;
                        canvas.showPlayback(picture);
                        timelinePanel.showSelectedFrame(index + 1);
                        statusPanel.setFrameInfo(index + 1, getFrames().size());
                    }

                    @Override
                    public void finished() {
                        MainController.this.showFrame(playingIndex);
                    }
                });
        timelinePanel.setPlaybackState(true);
        showMessage("Playing. Press Space to stop");
        player.start();
    }

    private void stopPlayback() {
        if (player != null) {
            player.stop();
            player = null;
            canvas.hidePlayback();
            timelinePanel.setPlaybackState(false);
            showMessage("");
        }
    }

    private void changeSpeed() {
        Integer fps = speedBox.getValue();
        if (project != null && fps != null && fps != project.getFps()) {
            project.setFps(fps);
            markUnsaved();
        }
        if (canvas != null) {
            canvas.requestFocus();
        }
    }

    // ---------------------------------------------------------------- zoom

    @FXML
    private void zoomIn() {
        zoomAroundCenter(zoom * ZOOM_STEP);
    }

    @FXML
    private void zoomOut() {
        zoomAroundCenter(zoom / ZOOM_STEP);
    }

    @FXML
    private void actualSize() {
        zoomAroundCenter(1);
    }

    @FXML
    private void fitToWindow() {
        fitToWindow = true;
        double width = canvasScrollPane.getViewportBounds().getWidth() - 2 * CANVAS_MARGIN;
        double height = canvasScrollPane.getViewportBounds().getHeight() - 2 * CANVAS_MARGIN;
        if (project != null && width > 0 && height > 0) {
            setZoom(Math.min(1, Math.min(width / project.getWidth(), height / project.getHeight())));
        }
    }

    private void zoomAroundCenter(double newZoom) {
        double x = canvasScrollPane.getViewportBounds().getWidth() / 2;
        double y = canvasScrollPane.getViewportBounds().getHeight() / 2;
        zoomAround(newZoom, canvasScrollPane.localToScene(x, y));
    }

    /** Zooms so that the part of the drawing under the given point in the window stays there. */
    private void zoomAround(double newZoom, Point2D point) {
        fitToWindow = false;
        Point2D paper = canvas.sceneToLocal(point);
        setZoom(newZoom);
        mainBorderPane.applyCss();
        mainBorderPane.layout();

        Point2D moved = canvas.localToScene(paper).subtract(point);
        double hiddenWidth = canvasHolder.getWidth() - canvasScrollPane.getViewportBounds().getWidth();
        double hiddenHeight = canvasHolder.getHeight() - canvasScrollPane.getViewportBounds().getHeight();
        if (hiddenWidth > 0) {
            canvasScrollPane.setHvalue(canvasScrollPane.getHvalue() + moved.getX() / hiddenWidth);
        }
        if (hiddenHeight > 0) {
            canvasScrollPane.setVvalue(canvasScrollPane.getVvalue() + moved.getY() / hiddenHeight);
        }
    }

    private void setZoom(double newZoom) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, newZoom));
        canvas.setScaleX(zoom);
        canvas.setScaleY(zoom);
        canvas.setZoom(zoom);
        zoomButton.setText(Math.round(zoom * 100) + "%");
    }

    private void handleScroll(ScrollEvent event) {
        if (event.isControlDown()) {
            if (event.getDeltaY() != 0 && !isBusy()) {
                zoomAround(event.getDeltaY() > 0 ? zoom * ZOOM_STEP : zoom / ZOOM_STEP,
                        new Point2D(event.getSceneX(), event.getSceneY()));
            }
            event.consume();
        }
    }

    /** Holding the mouse wheel down and dragging moves the paper around. */
    private void enableMiddleButtonPanning() {
        double[] last = new double[2];
        canvasScrollPane.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            last[0] = event.getSceneX();
            last[1] = event.getSceneY();
        });
        canvasScrollPane.addEventFilter(MouseEvent.MOUSE_DRAGGED, event -> {
            if (event.getButton() == MouseButton.MIDDLE) {
                double hiddenWidth = canvasHolder.getWidth() - canvasScrollPane.getViewportBounds().getWidth();
                double hiddenHeight = canvasHolder.getHeight() - canvasScrollPane.getViewportBounds().getHeight();
                if (hiddenWidth > 0) {
                    canvasScrollPane.setHvalue(
                            canvasScrollPane.getHvalue() - (event.getSceneX() - last[0]) / hiddenWidth);
                }
                if (hiddenHeight > 0) {
                    canvasScrollPane.setVvalue(
                            canvasScrollPane.getVvalue() - (event.getSceneY() - last[1]) / hiddenHeight);
                }
                last[0] = event.getSceneX();
                last[1] = event.getSceneY();
                event.consume();
            }
        });
    }

    // ---------------------------------------------------------------- keyboard

    /** Single-key shortcuts. The ones with Ctrl belong to the menus. */
    private void handleKey(KeyEvent event) {
        Node focused = stage.getScene().getFocusOwner();
        if (event.isShortcutDown() || event.isAltDown() || focused instanceof TextInputControl) {
            return;
        }
        Runnable action = switch (event.getCode()) {
            case P, B -> () -> selectTool(DrawingTool.PENCIL);
            case E -> () -> selectTool(DrawingTool.ERASER);
            case L -> () -> selectTool(DrawingTool.LINE);
            case R -> () -> selectTool(DrawingTool.RECTANGLE);
            case C -> () -> selectTool(DrawingTool.CIRCLE);
            case O -> () -> onionSkinToggle.setSelected(!onionSkinToggle.isSelected());
            case N -> this::addFrame;
            case SPACE -> this::togglePlayback;
            case LEFT -> this::previousFrame;
            case RIGHT -> this::nextFrame;
            case HOME -> () -> showFrame(0);
            case END -> () -> showFrame(getFrames().size() - 1);
            case DELETE -> this::deleteFrame;
            case OPEN_BRACKET -> () -> brushSizeSlider.setValue(brushSizeSlider.getValue() - brushStep());
            case CLOSE_BRACKET -> () -> brushSizeSlider.setValue(brushSizeSlider.getValue() + brushStep());
            default -> null;
        };
        if (action != null) {
            if (!isBusy() || event.getCode() == KeyCode.SPACE) {
                action.run();
            }
            event.consume();
        }
    }

    private double brushStep() {
        return brushSizeSlider.getValue() < 20 ? 1 : 5;
    }

    // ---------------------------------------------------------------- files

    @FXML
    private void newProject() {
        if (confirmLeaving()) {
            NewProjectDialog.show(stage, this::showProject);
        }
    }

    @FXML
    private void openProject() {
        if (!confirmLeaving()) {
            return;
        }
        File file = WelcomeController.askForProject(stage, project);
        if (file != null) {
            try {
                showProject(ProjectFile.load(file.toPath()));
            } catch (IOException e) {
                Dialogs.showError(stage, "Couldn't open the project", FileNames.explain(e));
            }
        }
    }

    @FXML
    private boolean saveProject() {
        return project.getFile() == null ? saveProjectAs() : saveTo(project.getFile());
    }

    @FXML
    private boolean saveProjectAs() {
        stopPlayback();
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save project");
        chooser.setInitialDirectory(FileNames.startFolder(project));
        chooser.setInitialFileName(FileNames.fromProjectName(project.getName()) + ProjectFile.EXTENSION);
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Scenory projects", "*" + ProjectFile.EXTENSION));
        Optional<Path> file = FileNames.withExtension(stage, chooser.showSaveDialog(stage), ProjectFile.EXTENSION);
        if (file.isEmpty()) {
            return false;
        }
        // The project takes the name it was saved under.
        String fileName = file.get().getFileName().toString();
        String previousName = project.getName();
        project.setName(fileName.substring(0, fileName.length() - ProjectFile.EXTENSION.length()));
        if (!saveTo(file.get())) {
            project.setName(previousName);
            return false;
        }
        return true;
    }

    private boolean saveTo(Path file) {
        if (isBusy()) {
            return false;
        }
        stopPlayback();
        storeCurrentFrame();
        try {
            ProjectFile.save(project, file);
        } catch (IOException e) {
            Dialogs.showError(stage, "Couldn't save the project", FileNames.explain(e));
            return false;
        }
        new RecentProjects().add(project.getFile(), project.getName());
        unsaved = false;
        updateTitle();
        showMessage("Saved to " + project.getFile());
        return true;
    }

    @FXML
    private void exportAnimation() {
        if (isBusy()) {
            return;
        }
        stopPlayback();
        storeCurrentFrame();
        exportPage = ExportPage.open(stage, project, getFrames(),
                file -> showMessage("Exported to " + file));
    }

    @FXML
    private void closeProject() {
        if (confirmLeaving()) {
            Navigator.showWelcome(stage);
        }
    }

    @FXML
    private void exitApplication() {
        if (confirmLeaving()) {
            Platform.exit();
        }
    }

    /** Offers to save first. Returns false if the user would rather stay. */
    private boolean confirmLeaving() {
        stopPlayback();
        if (!unsaved) {
            return true;
        }
        return switch (Dialogs.askToSave(stage, project.getName())) {
            case SAVE -> saveProject();
            case DISCARD -> true;
            case CANCEL -> false;
        };
    }

    // ---------------------------------------------------------------- help and messages

    @FXML
    private void showGuide() {
        Dialogs.showGuide(stage);
    }

    @FXML
    private void showShortcuts() {
        Dialogs.showShortcuts(stage);
    }

    @FXML
    private void showAbout() {
        Dialogs.showAbout(stage);
    }

    private void markUnsaved() {
        if (!unsaved) {
            unsaved = true;
            updateTitle();
        }
    }

    private void updateTitle() {
        stage.setTitle((unsaved ? "* " : "") + project.getName() + " - Scenory");
    }

    private void showMessage(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("status-label");
        messageBox.getChildren().setAll(label);
    }
}
