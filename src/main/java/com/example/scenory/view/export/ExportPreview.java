package com.example.scenory.view.export;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.util.List;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.export.ExportShape;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;
import com.example.scenory.playback.FramePlayer;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;

/** Plays the animation exactly as it will be exported: the chosen frames, on paper of the chosen shape. */
class ExportPreview extends Region {

    private final Project project;
    private final Region paper = new Region();
    private final ImageView view = new ImageView();
    private final WritableImage image;

    private List<Frame> frames = List.of();
    private ExportShape.Size size;
    private boolean transparent;
    private FramePlayer player;
    private final ReadOnlyIntegerWrapper position = new ReadOnlyIntegerWrapper(-1);
    private final ReadOnlyBooleanWrapper playing = new ReadOnlyBooleanWrapper();

    ExportPreview(Project project) {
        this.project = project;
        this.size = ExportShape.ORIGINAL.size(project, ExportShape.naturalSize(project));
        image = new WritableImage(project.getWidth(), project.getHeight());
        view.setImage(image);
        paper.getStyleClass().add("export-paper");
        getChildren().addAll(paper, view);
        setMinSize(120, 120);
        updatePaper();
        // Leaving the page stops the animation.
        sceneProperty().addListener((observable, before, scene) -> {
            if (scene == null) {
                pause();
            }
        });
    }

    void setFrames(List<Frame> shown) {
        if (!shown.equals(frames)) {
            boolean wasPlaying = player != null;
            pause();
            frames = List.copyOf(shown);
            showFrame(0);
            if (wasPlaying) {
                play();
            }
        }
    }

    void setSize(ExportShape.Size size) {
        this.size = size;
        requestLayout();
    }

    void setTransparent(boolean transparent) {
        if (this.transparent != transparent) {
            this.transparent = transparent;
            updatePaper();
            int current = position.get();
            boolean wasPlaying = player != null;
            pause();
            showFrame(Math.max(0, current));
            if (wasPlaying) {
                play();
            }
        }
    }

    private void updatePaper() {
        paper.setStyle(transparent ? null : "-fx-background-color: " + project.getBackgroundColor() + ";");
        paper.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("transparent"), transparent);
    }

    /** The frame on screen, counting from 0. */
    ReadOnlyIntegerProperty positionProperty() {
        return position.getReadOnlyProperty();
    }

    ReadOnlyBooleanProperty playingProperty() {
        return playing.getReadOnlyProperty();
    }

    void play() {
        if (player != null) {
            return;
        }
        player = new FramePlayer(project, frames, Math.max(0, position.get()), true, !transparent,
                new FramePlayer.Listener() {
                    @Override
                    public void showFrame(int index, BufferedImage picture) {
                        show(picture);
                        position.set(index);
                    }

                    @Override
                    public void finished() {
                        // It loops, so it never finishes.
                    }
                });
        player.start();
        playing.set(true);
    }

    void pause() {
        if (player != null) {
            player.stop();
            player = null;
            playing.set(false);
        }
    }

    /** Stops on one frame. */
    void showFrame(int index) {
        pause();
        BufferedImage picture = new BufferedImage(
                project.getWidth(), project.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        try {
            Pictures.render(project, frames.get(index), picture, !transparent);
        } catch (IOException e) {
            System.err.println("Could not show a frame: " + e.getMessage()); // it stays empty
        }
        show(picture);
        position.set(index);
    }

    private void show(BufferedImage picture) {
        image.getPixelWriter().setPixels(0, 0, picture.getWidth(), picture.getHeight(),
                PixelFormat.getIntArgbPreInstance(),
                ((DataBufferInt) picture.getRaster().getDataBuffer()).getData(), 0, picture.getWidth());
    }

    @Override
    protected void layoutChildren() {
        double scale = Math.min(getWidth() / size.width(), getHeight() / size.height());
        double paperWidth = Math.round(size.width() * scale);
        double paperHeight = Math.round(size.height() * scale);
        double left = Math.round((getWidth() - paperWidth) / 2);
        double top = Math.round((getHeight() - paperHeight) / 2);
        paper.resizeRelocate(left, top, paperWidth, paperHeight);

        double fit = Math.min(paperWidth / project.getWidth(), paperHeight / project.getHeight());
        double width = project.getWidth() * fit;
        double height = project.getHeight() * fit;
        view.setFitWidth(width);
        view.setFitHeight(height);
        view.relocate(left + (paperWidth - width) / 2, top + (paperHeight - height) / 2);
    }
}
