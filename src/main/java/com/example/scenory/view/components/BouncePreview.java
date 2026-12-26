package com.example.scenory.view.components;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;

/** A small sheet of paper in the shape of a template. Its drawing moves while the template is pointed at. */
public final class BouncePreview extends Canvas {

    private static final int FRAMES = 12;
    private static final int STILL = 4;
    private static final Color INK = Color.web("#16161d");
    private static final Color BALL = Color.web("#ff6b35");
    private static final Color PREVIOUS = Color.web("#9dbbff");

    private final double paperWidth;
    private final double paperHeight;
    private final Timeline timeline;
    private int frame = STILL;

    /** @param card the drawing moves while this is hovered or has the keyboard focus */
    public BouncePreview(double paperWidth, double paperHeight, Node card) {
        super(paperWidth, paperHeight);
        this.paperWidth = paperWidth;
        this.paperHeight = paperHeight;
        timeline = new Timeline(new KeyFrame(Duration.millis(1000 / 12.0), event -> {
            frame = (frame + 1) % FRAMES;
            draw();
        }));
        timeline.setCycleCount(Animation.INDEFINITE);
        card.hoverProperty().addListener((observable, before, now) -> play(now));
        card.focusedProperty().addListener((observable, before, now) -> {
            if (!now) {
                play(card.isHover());
            } else if (!card.isPressed()) {
                play(true);
            }
        });
        sceneProperty().addListener((observable, before, now) -> {
            if (now == null) {
                timeline.stop(); // the start screen was left
            }
        });
        draw();
    }

    private void play(boolean on) {
        if (on) {
            timeline.play();
        } else {
            timeline.stop();
            frame = STILL;
            draw();
        }
    }

    private void draw() {
        GraphicsContext g = getGraphicsContext2D();
        g.clearRect(0, 0, paperWidth, paperHeight);
        g.setFill(Color.WHITE);
        g.fillRoundRect(0, 0, paperWidth, paperHeight, 7, 7);
        double ground = paperHeight * 0.84;
        g.setStroke(INK);
        g.setLineWidth(1.8);
        g.setLineCap(StrokeLineCap.ROUND);
        g.strokeLine(paperWidth * 0.12, ground, paperWidth * 0.88, ground);
        drawBall(g, (frame + FRAMES - 1) % FRAMES, ground, true);
        drawBall(g, frame, ground, false);
    }

    /** One bounce up and down. The ball drifts sideways as far as the paper has room, and back again. */
    private void drawBall(GraphicsContext g, int index, double ground, boolean previous) {
        double t = (double) index / FRAMES;
        double height = 4 * t * (1 - t); // 0 on the ground, 1 at the top
        double size = Math.min(paperWidth, paperHeight) * 0.24;
        double squash = height < 0.05 ? 0.3 : 0;
        double w = size * (1 + squash);
        double h = size * (1 - squash);
        double travel = Math.max(0, paperWidth - paperHeight) * 0.35;
        double x = paperWidth / 2 - travel * Math.cos(2 * Math.PI * t);
        double y = ground - 1 - h - height * (ground - size - paperHeight * 0.12);
        if (previous) {
            g.setStroke(PREVIOUS);
            g.setLineWidth(1.4);
            g.strokeOval(x - w / 2, y, w, h);
        } else {
            g.setFill(BALL);
            g.fillOval(x - w / 2, y, w, h);
        }
    }
}
