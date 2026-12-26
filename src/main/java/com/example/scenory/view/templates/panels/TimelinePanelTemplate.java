package com.example.scenory.view.templates.panels;

import com.example.scenory.view.templates.config.TimelinePanelConfig;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Template for horizontal timeline panels with frame navigation and playback controls.
 * <p>
 * TimelinePanelTemplate shows every frame once, as a small numbered picture, next to the
 * buttons that play the animation and change its frames.
 * </p>
 * 
 * <h3>Key Features:</h3>
 * <ul>
 *   <li>Horizontal layout for frame markers, with a picture of each frame</li>
 *   <li>Dragging frames into a new order, and a right-click menu</li>
 *   <li>Playback button with play/pause toggle state</li>
 *   <li>Add frame button</li>
 *   <li>Frame selection with visual highlighting</li>
 *   <li>Scrollable view for timelines with many frames</li>
 *   <li>Configurable frame marker dimensions</li>
 *   <li>Automatic CSS stylesheet loading</li>
 * </ul>
 * 
 * <h3>Usage Example:</h3>
 * <pre>{@code
 * // Create configuration
 * TimelinePanelConfig config = TimelinePanelConfig.builder()
 *     .frameMarkerDimensions(70, 50)
 *     .showPlaybackButton(true)
 *     .onFrameSelect(frameNum -> System.out.println("Frame: " + frameNum))
 *     .onPlaybackToggle(playing -> System.out.println("Playing: " + playing))
 *     .build();
 * 
 * // Create timeline panel
 * TimelinePanelTemplate timeline = new TimelinePanelTemplate(config);
 * 
 * // Add frame markers
 * for (int i = 1; i <= 10; i++) {
 *     timeline.addFrameMarker(i);
 * }
 * 
 * // Set up add frame action
 * timeline.setOnAddFrame(() -> addNewFrame());
 * }</pre>
 * 
 * <h3>Requirements Validated:</h3>
 * <ul>
 *   <li><strong>Requirement 4.1</strong>: THE Timeline_Panel Template SHALL provide a horizontal container for frame navigation</li>
 *   <li><strong>Requirement 4.2</strong>: THE Timeline_Panel Template SHALL support adding frame markers with frame number labels</li>
 *   <li><strong>Requirement 4.3</strong>: THE Timeline_Panel Template SHALL display a playback button with play/pause toggle state</li>
 *   <li><strong>Requirement 4.4</strong>: WHEN the playback button is clicked, THE Timeline_Panel Template SHALL invoke the playback Consumer_Callback</li>
 *   <li><strong>Requirement 4.5</strong>: THE Timeline_Panel Template SHALL support frame selection by clicking on frame markers</li>
 *   <li><strong>Requirement 4.6</strong>: WHEN a frame marker is selected, THE Timeline_Panel Template SHALL visually highlight the selected frame</li>
 *   <li><strong>Requirement 4.7</strong>: THE Timeline_Panel Template SHALL support an add frame button that invokes a Consumer_Callback when clicked</li>
 *   <li><strong>Requirement 4.8</strong>: THE Timeline_Panel Template SHALL provide a scrollable view for timelines with many frames</li>
 *   <li><strong>Requirement 4.9</strong>: THE Timeline_Panel Template SHALL apply consistent styling from the CSS_Stylesheet</li>
 * </ul>
 * 
 * @see TimelinePanelConfig
 */
public class TimelinePanelTemplate extends HBox {
    
    private final TimelinePanelConfig config;
    private final Map<Integer, VBox> frameMarkers;
    private Integer selectedFrame;
    private boolean playing;
    
    private final Map<Integer, ImageView> frameImages = new HashMap<>();
    private final VBox controlsContainer;
    private final HBox playbackRow = new HBox(6);
    private final HBox frameActionsRow = new HBox(6);
    private final HBox framesContainer;
    private final ScrollPane scrollPane;
    private Button playbackButton;
    private Runnable onAddFrame;
    private BiConsumer<Integer, Integer> onReorder;
    private Supplier<ContextMenu> contextMenu;
    
    /**
     * Creates a new TimelinePanelTemplate with the specified configuration.
     * 
     * @param config The configuration object (must not be null)
     * @throws NullPointerException if config is null
     */
    public TimelinePanelTemplate(TimelinePanelConfig config) {
        this.config = Objects.requireNonNull(config, "TimelinePanelConfig cannot be null");
        this.frameMarkers = new HashMap<>();
        this.selectedFrame = null;
        this.playing = false;
        
        this.setSpacing(10);
        this.setAlignment(Pos.CENTER_LEFT);
        
        // Create controls container (playback, add frame buttons)
        playbackRow.setAlignment(Pos.CENTER_LEFT);
        frameActionsRow.setAlignment(Pos.CENTER_LEFT);
        this.controlsContainer = new VBox(8, playbackRow, frameActionsRow);
        controlsContainer.setAlignment(Pos.CENTER_LEFT);
        controlsContainer.getStyleClass().add("timeline-controls");
        // However many frames there are, they never squeeze the controls.
        controlsContainer.setMinWidth(Region.USE_PREF_SIZE);
        
        // Add playback button if enabled
        if (config.isShowPlaybackButton()) {
            playbackButton = new Button();
            playbackButton.setTooltip(new Tooltip("Play or stop the animation (Space)"));
            playbackButton.getStyleClass().add("playback-button");
            updatePlaybackButton();
            playbackButton.setOnAction(event -> togglePlayback());
            playbackRow.getChildren().add(playbackButton);
        }
        
        // Add frame button if enabled
        if (config.isShowAddFrameButton()) {
            Button addFrameButton = new Button("+ New frame");
            addFrameButton.setTooltip(new Tooltip("Add a frame after this one (N)"));
            addFrameButton.getStyleClass().add("add-frame-button");
            addFrameButton.setOnAction(event -> {
                if (onAddFrame != null) {
                    try {
                        onAddFrame.run();
                    } catch (Exception e) {
                        System.err.println("[TimelinePanelTemplate] Add frame error: " + e.getMessage());
                        e.printStackTrace();
                    }
                }
            });
            frameActionsRow.getChildren().add(addFrameButton);
        }
        
        // Create frames container
        this.framesContainer = new HBox(5);
        framesContainer.setAlignment(Pos.CENTER_LEFT);
        framesContainer.getStyleClass().add("timeline-frames");
        
        // Create scrollable area for frames
        this.scrollPane = new ScrollPane(framesContainer);
        scrollPane.setFitToHeight(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.getStyleClass().add("timeline-scroll");
        HBox.setHgrow(scrollPane, javafx.scene.layout.Priority.ALWAYS);
        // An ordinary mouse wheel should move a timeline sideways.
        scrollPane.addEventFilter(ScrollEvent.SCROLL, event -> {
            double hidden = framesContainer.getWidth() - scrollPane.getViewportBounds().getWidth();
            if (hidden > 0 && event.getDeltaY() != 0) {
                scrollPane.setHvalue(scrollPane.getHvalue() - event.getDeltaY() / hidden);
                event.consume();
            }
        });
        
        // Add components to panel
        this.getChildren().addAll(controlsContainer, scrollPane);
        
        // Load CSS and apply custom classes
        loadStylesheet();
        applyCustomCssClasses();
    }
    
    /**
     * Loads the CSS stylesheet from application resources.
     */
    private void loadStylesheet() {
        try {
            String cssFile = getClass()
                .getResource("/com/example/scenory/styles.css")
                .toExternalForm();
            this.getStylesheets().add(cssFile);
        } catch (Exception e) {
            System.err.println("[TimelinePanelTemplate] CSS loading failed: " + e.getMessage());
        }
    }
    
    /**
     * Applies custom CSS classes from the configuration.
     */
    private void applyCustomCssClasses() {
        if (config.getStyleClasses() != null && !config.getStyleClasses().isEmpty()) {
            this.getStyleClass().addAll(config.getStyleClasses());
        }
    }
    
    /**
     * Adds a frame marker to the timeline.
     * 
     * @param frameNumber The frame number (must be positive)
     */
    public void addFrameMarker(int frameNumber) {
        if (frameNumber <= 0) {
            throw new IllegalArgumentException("Frame number must be positive: " + frameNumber);
        }
        
        VBox frameMarker = createFrameMarker(frameNumber);

        // Store and add to container
        frameMarkers.put(frameNumber, frameMarker);
        
        // Insert in sorted order
        List<Integer> sortedFrames = new ArrayList<>(frameMarkers.keySet());
        Collections.sort(sortedFrames);
        
        framesContainer.getChildren().clear();
        for (Integer frameNum : sortedFrames) {
            framesContainer.getChildren().add(frameMarkers.get(frameNum));
        }
    }
    
    private VBox createFrameMarker(int frameNumber) {
        VBox frameMarker = new VBox(3);
        frameMarker.setAlignment(Pos.CENTER);
        frameMarker.setMinWidth(Region.USE_PREF_SIZE);

        // The picture fits inside the configured size, whatever the shape of the project
        ImageView image = new ImageView();
        image.setPreserveRatio(true);
        image.setFitWidth(config.getFrameMarkerWidth());
        image.setFitHeight(config.getFrameMarkerHeight());
        frameImages.put(frameNumber, image);
        frameMarker.getChildren().add(image);
        frameMarker.getStyleClass().add("frame-marker");
        
        // Add frame number label
        Label numberLabel = new Label(String.valueOf(frameNumber));
        numberLabel.getStyleClass().add("frame-number-label");
        frameMarker.getChildren().add(numberLabel);
        
        // Set up click handler
        frameMarker.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.isStillSincePress()) {
                selectFrame(frameNumber);
            }
        });
        enableReordering(frameMarker, frameNumber);
        return frameMarker;
    }

    private void enableReordering(VBox marker, int frameNumber) {
        marker.setOnDragDetected(event -> {
            if (onReorder != null && event.getButton() == MouseButton.PRIMARY) {
                ClipboardContent content = new ClipboardContent();
                content.putString("Frame " + frameNumber);
                marker.startDragAndDrop(TransferMode.MOVE).setContent(content);
                event.consume();
            }
        });
        marker.setOnDragOver(event -> {
            if (event.getGestureSource() != marker && framesContainer.getChildren().contains(event.getGestureSource())) {
                event.acceptTransferModes(TransferMode.MOVE);
                if (!marker.getStyleClass().contains("frame-marker-drop")) {
                    marker.getStyleClass().add("frame-marker-drop");
                }
                event.consume();
            }
        });
        marker.setOnDragExited(event -> marker.getStyleClass().remove("frame-marker-drop"));
        marker.setOnDragDropped(event -> {
            int from = framesContainer.getChildren().indexOf(event.getGestureSource());
            event.setDropCompleted(from >= 0);
            event.consume();
            if (from >= 0) {
                // The list changes once this drag is completely over.
                Platform.runLater(() -> onReorder.accept(from + 1, frameNumber));
            }
        });
        marker.setOnContextMenuRequested(event -> {
            if (contextMenu != null) {
                selectFrame(frameNumber);
                contextMenu.get().show(marker, event.getScreenX(), event.getScreenY());
                event.consume();
            }
        });
    }

    /**
     * Lets frames be dragged into a new order.
     *
     * @param onReorder receives the old and the new number of the frame
     */
    public void setOnReorder(BiConsumer<Integer, Integer> onReorder) {
        this.onReorder = onReorder;
    }

    /**
     * Shows a menu when a frame is right-clicked. The frame is selected first.
     *
     * @param contextMenu creates the menu
     */
    public void setFrameContextMenu(Supplier<ContextMenu> contextMenu) {
        this.contextMenu = contextMenu;
    }

    /**
     * Shows one marker for each picture, in order.
     *
     * @param pictures what each frame looks like
     */
    public void setFrames(List<Image> pictures) {
        setFrameCount(pictures.size());
        for (int i = 0; i < pictures.size(); i++) {
            setFrameImage(i + 1, pictures.get(i));
        }
    }

    /**
     * Changes the picture of one frame.
     *
     * @param frameNumber the frame, counting from 1
     * @param picture     what it looks like now
     */
    public void setFrameImage(int frameNumber, Image picture) {
        ImageView view = frameImages.get(frameNumber);
        if (view != null) {
            view.setImage(picture);
        }
    }

    private void setFrameCount(int count) {
        for (int number = frameMarkers.size(); number > count; number--) {
            removeFrameMarker(number);
        }
        for (int number = frameMarkers.size() + 1; number <= count; number++) {
            VBox marker = createFrameMarker(number);
            frameMarkers.put(number, marker);
            framesContainer.getChildren().add(marker);
        }
    }

    /**
     * Highlights a frame without telling the selection callback, for when the
     * selection was changed somewhere else, and scrolls to it.
     *
     * @param frameNumber the frame to highlight, counting from 1
     */
    public void showSelectedFrame(int frameNumber) {
        highlight(frameNumber);
        VBox marker = frameMarkers.get(frameNumber);
        if (marker != null) {
            // Sizes are only right once a marker that was just added has been laid out.
            Platform.runLater(() -> scrollTo(marker));
        }
    }

    private void scrollTo(VBox marker) {
        double visible = scrollPane.getViewportBounds().getWidth();
        double hidden = framesContainer.getWidth() - visible;
        if (hidden <= 0) {
            return;
        }
        double left = scrollPane.getHvalue() * hidden;
        double from = marker.getBoundsInParent().getMinX();
        double to = marker.getBoundsInParent().getMaxX();
        if (from < left) {
            scrollPane.setHvalue(from / hidden);
        } else if (to > left + visible) {
            scrollPane.setHvalue((to - visible) / hidden);
        }
    }

    private void highlight(int frameNumber) {
        // Deselect previously selected frame
        if (selectedFrame != null && frameMarkers.containsKey(selectedFrame)) {
            VBox prevMarker = frameMarkers.get(selectedFrame);
            prevMarker.getStyleClass().remove("frame-marker-selected");
        }
        
        // Update selection
        selectedFrame = frameNumber;
        
        // Apply visual highlighting
        VBox marker = frameMarkers.get(frameNumber);
        if (marker != null && !marker.getStyleClass().contains("frame-marker-selected")) {
            marker.getStyleClass().add("frame-marker-selected");
        }
    }

    /** Drawn rather than written, because not every font has these symbols. */
    private SVGPath createPlaybackIcon() {
        SVGPath icon = new SVGPath();
        icon.setContent(playing ? "M1,1 H11 V11 H1 Z" : "M1,0 L11,6 L1,12 Z");
        icon.getStyleClass().add("playback-icon");
        return icon;
    }

    /**
     * Adds something of your own next to the playback button.
     *
     * @param control the node to add
     */
    public void addControl(Node control) {
        playbackRow.getChildren().add(control);
    }

    /**
     * Adds a button next to the add frame button.
     *
     * @param label   what it says
     * @param tooltip a longer explanation
     * @param action  what it does
     */
    public void addFrameAction(String label, String tooltip, Runnable action) {
        Button button = new Button(label);
        button.setTooltip(new Tooltip(tooltip));
        button.setOnAction(event -> action.run());
        frameActionsRow.getChildren().add(button);
    }

    /**
     * Removes a frame marker from the timeline.
     * 
     * @param frameNumber The frame number to remove
     */
    public void removeFrameMarker(int frameNumber) {
        VBox marker = frameMarkers.remove(frameNumber);
        frameImages.remove(frameNumber);
        if (marker != null) {
            framesContainer.getChildren().remove(marker);
            
            // Clear selection if removing selected frame
            if (Integer.valueOf(frameNumber).equals(selectedFrame)) {
                selectedFrame = null;
            }
        }
    }
    
    /**
     * Clears all frame markers from the timeline.
     */
    public void clearFrameMarkers() {
        frameMarkers.clear();
        frameImages.clear();
        framesContainer.getChildren().clear();
        selectedFrame = null;
    }
    
    /**
     * Selects a frame by its frame number and updates visual highlighting.
     * 
     * @param frameNumber The frame number to select
     */
    public void selectFrame(int frameNumber) {
        if (!frameMarkers.containsKey(frameNumber)) {
            System.err.println("[TimelinePanelTemplate] Cannot select non-existent frame: " + frameNumber);
            return;
        }
        
        highlight(frameNumber);

        // Invoke selection callback
        if (config.getOnFrameSelect() != null) {
            try {
                config.getOnFrameSelect().accept(frameNumber);
            } catch (Exception e) {
                System.err.println("[TimelinePanelTemplate] Frame selection callback error: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }
    
    /**
     * Returns the currently selected frame number.
     * 
     * @return The selected frame number, or null if no frame is selected
     */
    public Integer getSelectedFrame() {
        return selectedFrame;
    }
    
    /**
     * Toggles the playback state and invokes the callback.
     */
    private void togglePlayback() {
        playing = !playing;
        updatePlaybackButton();
        
        // Invoke playback toggle callback
        if (config.getOnPlaybackToggle() != null) {
            try {
                config.getOnPlaybackToggle().accept(playing);
            } catch (Exception e) {
                System.err.println("[TimelinePanelTemplate] Playback toggle callback error: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }
    
    /**
     * Sets the playback state without invoking the callback.
     * 
     * @param playing Whether playback is active
     */
    public void setPlaybackState(boolean playing) {
        this.playing = playing;
        updatePlaybackButton();
    }
    
    /**
     * Updates the playback button based on the current state.
     */
    private void updatePlaybackButton() {
        if (playbackButton != null) {
            playbackButton.setGraphic(createPlaybackIcon());
            playbackButton.setText(playing ? "Stop" : "Play");
        }
    }
    
    /**
     * Returns whether playback is currently active.
     * 
     * @return true if playing, false if paused
     */
    public boolean isPlaying() {
        return playing;
    }
    
    /**
     * Sets the action to perform when the add frame button is clicked.
     * 
     * @param action The action to perform
     */
    public void setOnAddFrame(Runnable action) {
        this.onAddFrame = action;
    }
    
    /**
     * Returns the configuration object.
     * 
     * @return The TimelinePanelConfig instance
     */
    protected TimelinePanelConfig getConfig() {
        return config;
    }
    
    /**
     * Returns the map of frame markers.
     * 
     * @return The frame markers map
     */
    public Map<Integer, VBox> getFrameMarkers() {
        return frameMarkers;
    }
}
