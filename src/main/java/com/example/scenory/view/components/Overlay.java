package com.example.scenory.view.components;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Something shown on top of the current screen, inside the same window: a pop-up card
 * over a dimmed background, or a whole page.
 *
 * Staying inside the window means it is always centred on it. While it is open, the
 * keyboard and the menus' shortcuts belong to it.
 */
public final class Overlay {

    private final Scene scene;
    private final StackPane root;
    private final StackPane layer = new StackPane();
    private final Region content;
    private final Node focusedBefore;
    private final ChangeListener<Node> keepFocus;
    private boolean closed;
    private boolean waiting;
    private boolean dismissable = true;
    private Button defaultButton;

    private Overlay(Scene scene, Region content) {
        this.scene = scene;
        this.root = (StackPane) scene.getRoot(); // see Navigator
        this.content = content;
        this.focusedBefore = scene.getFocusOwner();
        this.keepFocus = (observable, before, now) -> {
            if (now != null && !isInside(now) && isOnTop()) {
                Platform.runLater(content::requestFocus);
            }
        };
        layer.getProperties().put(Overlay.class, this);
        layer.getChildren().add(content);
        content.setFocusTraversable(true);
        layer.addEventHandler(KeyEvent.KEY_PRESSED, this::handleKey);
    }

    /** Shows a card in the middle of the window, over a dimmed background. */
    public static Overlay showCard(Scene scene, Region card) {
        Overlay overlay = new Overlay(scene, card);
        overlay.layer.getStyleClass().add("modal-backdrop");
        card.getStyleClass().add("modal-card");
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        overlay.layer.setOnMousePressed(event -> {
            if (event.getTarget() == overlay.layer && overlay.dismissable) {
                overlay.close();
            }
        });
        overlay.open();
        overlay.appear();
        return overlay;
    }

    /** Covers the whole window with a page. */
    public static Overlay showPage(Scene scene, Region page) {
        Overlay overlay = new Overlay(scene, page);
        overlay.open();
        return overlay;
    }

    /** Whether a card is open, which has to be answered before anything else happens. */
    public static boolean isCardOpen(Scene scene) {
        return scene.getRoot().getChildrenUnmodifiable().stream()
                .anyMatch(node -> node.getStyleClass().contains("modal-backdrop"));
    }

    /** Only the card's own buttons close it, not Escape or a click beside it. */
    public Overlay requireAnswer() {
        dismissable = false;
        return this;
    }

    /** The button that Enter presses. */
    public Overlay setDefaultButton(Button button) {
        defaultButton = button;
        return this;
    }

    /** Waits here until the overlay is closed, while the rest of the app keeps running. */
    public void waitUntilClosed() {
        if (!closed) {
            waiting = true;
            Platform.enterNestedEventLoop(this);
        }
    }

    private void open() {
        root.getChildren().add(layer);
        content.requestFocus();
        scene.focusOwnerProperty().addListener(keepFocus);
    }

    private void appear() {
        FadeTransition fade = new FadeTransition(Duration.millis(140), layer);
        fade.setFromValue(0);
        fade.setToValue(1);
        ScaleTransition grow = new ScaleTransition(Duration.millis(140), content);
        grow.setFromX(0.97);
        grow.setFromY(0.97);
        grow.setToX(1);
        grow.setToY(1);
        new ParallelTransition(fade, grow).play();
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        scene.focusOwnerProperty().removeListener(keepFocus);
        root.getChildren().remove(layer);
        if (focusedBefore != null && focusedBefore.getScene() == scene) {
            focusedBefore.requestFocus();
        }
        if (waiting) {
            Platform.exitNestedEventLoop(this, null);
        }
    }

    private void handleKey(KeyEvent event) {
        if (event.getCode() == KeyCode.TAB) {
            return;
        }
        if (event.getCode() == KeyCode.ESCAPE && dismissable) {
            close();
        } else if (event.getCode() == KeyCode.ENTER && defaultButton != null) {
            defaultButton.fire();
        }
        // The menus underneath would otherwise react to Ctrl+S and the like.
        event.consume();
    }

    private boolean isOnTop() {
        return root.getChildren().get(root.getChildren().size() - 1) == layer;
    }

    private boolean isInside(Node node) {
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == layer) {
                return true;
            }
        }
        return false;
    }
}
