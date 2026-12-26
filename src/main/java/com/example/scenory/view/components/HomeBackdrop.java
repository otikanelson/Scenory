package com.example.scenory.view.components;

import com.example.scenory.ScenoryApplication;
import com.example.scenory.persistence.HomePicture;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

/**
 * The picture behind the start screen. It fills the space without being stretched.
 *
 * In the two pictures that come with Scenory the sun or moon is drawn here instead of
 * being part of the file: when the app opens it bounces in, one frame at a time.
 */
public final class HomeBackdrop extends Region {

    /** The size of the built-in pictures. The sun's path is measured in their pixels. */
    private static final double WIDTH = 1920;
    private static final double HEIGHT = 1080;
    private static final int STEPS = 8;
    private static final Duration STEP = Duration.millis(1000 / 12.0); // 12 frames a second, like a new project
    private static final int OWN_PICTURE_WIDTH = 1920;

    /** Where the heading on top of the picture ends. In a small window the trail would run through it. */
    private static final double HEADING_END = 805;

    private static boolean alreadyBounced; // coming back from the editor shouldn't play it again

    private final ImageView view = new ImageView();
    private final Canvas ball = new Canvas();
    private final Region shade = new Region();

    private HomePicture.Choice choice = HomePicture.Choice.PLAIN;
    private int step = STEPS;

    public HomeBackdrop() {
        getStyleClass().add("home-backdrop");
        shade.getStyleClass().add("home-shade");
        getChildren().addAll(view, ball, shade);
        for (var child : getChildren()) {
            child.setManaged(false);
        }
        setMouseTransparent(true);
        setMinSize(0, 0);
        setPrefSize(0, 0); // takes the space it is given, never asks for more
    }

    public void show(HomePicture picture) {
        choice = picture.getChoice();
        view.setImage(load(picture, choice, 0));
        if (view.getImage() != null) {
            // A picture of the user's own loads in the background.
            view.getImage().progressProperty().addListener((observable, before, now) -> requestLayout());
        }
        shade.getStyleClass().setAll("home-shade");
        if (choice == HomePicture.Choice.OWN) {
            shade.getStyleClass().add("home-shade-own");
        }
        shade.setVisible(choice != HomePicture.Choice.PLAIN);
        requestLayout();
    }

    /** The first time only: the sun takes its path frame by frame. */
    public void playEntrance() {
        if (alreadyBounced || !hasBall()) {
            return;
        }
        alreadyBounced = true;
        step = -1;
        Timeline bounce = new Timeline(new KeyFrame(STEP, event -> {
            step++;
            drawBall();
        }));
        bounce.setCycleCount(STEPS + 1);
        bounce.setDelay(Duration.millis(600));
        Platform.runLater(bounce::play); // counts from when the window is open, not from while it is being prepared
    }

    /** @param width how wide to load it, or 0 for the best size */
    public static Image load(HomePicture picture, HomePicture.Choice choice, double width) {
        return switch (choice) {
            case SUNSET, MOONLIGHT -> new Image(ScenoryApplication.class.getResource(
                    "images/home-" + choice.name().toLowerCase(java.util.Locale.ROOT) + ".jpg").toExternalForm(),
                    width, 0, true, true);
            case OWN -> new Image(picture.getOwnPicture().toUri().toString(),
                    width == 0 ? OWN_PICTURE_WIDTH : width, 0, true, true, true);
            case PLAIN -> null;
        };
    }

    private boolean hasBall() {
        return choice == HomePicture.Choice.SUNSET || choice == HomePicture.Choice.MOONLIGHT;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        shade.resizeRelocate(0, 0, w, h);
        ball.setWidth(w);
        ball.setHeight(h);
        Image image = view.getImage();
        if (image != null && image.getWidth() > 0 && w > 0 && h > 0) {
            double scale = Math.max(w / image.getWidth(), h / image.getHeight());
            double shownWidth = w / scale;
            double shownHeight = h / scale;
            // In a narrow window the text covers the left, so the right side is the one to keep.
            double x = (image.getWidth() - shownWidth) * (hasBall() ? 1 : 0.5);
            view.setViewport(new Rectangle2D(x, (image.getHeight() - shownHeight) / 2, shownWidth, shownHeight));
            view.setFitWidth(w);
            view.setFitHeight(h);
        }
        drawBall();
    }

    // ---------------------------------------------------------------- the sun

    private static double ballX(double t) {
        return 1185 + 505 * t;
    }

    private static double ballY(double t) {
        return 120 + 1070 * (t - 0.443) * (t - 0.443);
    }

    private static double ballRadius(double t) {
        return 32 + 14 * t;
    }

    private void drawBall() {
        GraphicsContext g = ball.getGraphicsContext2D();
        g.clearRect(0, 0, ball.getWidth(), ball.getHeight());
        if (!hasBall() || step < 0) {
            return;
        }
        double w = ball.getWidth();
        double h = ball.getHeight();
        double scale = Math.max(w / WIDTH, h / HEIGHT);
        double left = w - WIDTH * scale;
        double reached = (double) step / STEPS;
        g.save();
        g.translate(left, (h - HEIGHT * scale) / 2);
        g.scale(scale, scale);
        if (left + (ballX(0) - ballRadius(0)) * scale > HEADING_END) {
            drawTrail(g, reached);
        }

        boolean sun = choice == HomePicture.Choice.SUNSET;
        double r = ballRadius(reached);
        double x = ballX(reached);
        double y = ballY(reached);
        g.setFill(new RadialGradient(0, 0, x - r * 0.26, y - r * 0.3, r * 1.25, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(sun ? "#fff2d6" : "#ffffff")),
                new Stop(1, Color.web(sun ? "#ffc785" : "#dbf0fc"))));
        g.fillOval(x - r, y - r, r * 2, r * 2);
        g.restore();
    }

    /** The frames before this one, as faint as the previous frame is in the editor. */
    private void drawTrail(GraphicsContext g, double reached) {
        Color pencil = Color.web("#b3caff");
        g.setStroke(pencil.deriveColor(0, 1, 1, 0.45));
        g.setLineWidth(1.4);
        g.beginPath();
        g.moveTo(ballX(0), ballY(0));
        for (double t = 0.01; t <= reached + 0.001; t += 0.01) {
            g.lineTo(ballX(t), ballY(t));
        }
        g.stroke();

        for (int i = 0; i < step; i++) {
            double t = (double) i / STEPS;
            double r = ballRadius(t);
            g.setFill(pencil.deriveColor(0, 1, 1, 0.05 + 0.20 * t));
            g.fillOval(ballX(t) - r, ballY(t) - r, r * 2, r * 2);
            g.setStroke(pencil.deriveColor(0, 1, 1, 0.30 + 0.35 * t));
            g.strokeOval(ballX(t) - r, ballY(t) - r, r * 2, r * 2);
        }
    }
}
