package com.example.scenory.view.components;

import java.util.List;

import javafx.animation.AnimationTimer;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * A short looping film of someone making an animation in Scenory, for the quick guide.
 *
 * It is not a video: it is a small model of the editor, drawn from scratch for any moment
 * in time by {@link #draw(double)}. That keeps it sharp on every screen, lets it jump to
 * any step, and means it can simply be changed when the app changes.
 */
public class GuideDemo extends Pane {

    /** One part of the film, matching one step of the guide. */
    public record Step(String title, String text, double start) { }

    // When things happen, in seconds.
    private static final double CLICK_PENCIL = 0.9;
    private static final double DRAW_FIRST = 1.7;
    private static final double DRAW_FIRST_END = 4.4;
    private static final double SECOND = 5.2;
    private static final double CLICK_NEW_FRAME = 6.1;
    private static final double THIRD = 7.6;
    private static final double DRAW_SECOND = 8.3;
    private static final double DRAW_SECOND_END = 10.0;
    private static final double FAST_FORWARD = 10.3;
    private static final double FAST_FRAME = 0.44;
    private static final double FOURTH = 13.4;
    private static final double CLICK_PLAY = 14.3;
    private static final double FIFTH = 18.4;
    private static final double CLICK_EXPORT = 19.3;
    private static final double EXPORT_START = 19.8;
    private static final double EXPORT_END = 21.3;
    private static final double END = 23.6;

    public static final List<Step> STEPS = List.of(
            new Step("Draw your first frame", "Pick the pencil and draw where your subject starts.", 0),
            new Step("Add the next frame", "The frame before shows through in faint blue.", SECOND),
            new Step("Move it a little, and repeat", "Draw the same thing slightly further along each time.", THIRD),
            new Step("Press Play", "Watch your drawings move. Change the speed if you like.", FOURTH),
            new Step("Export", "Save a video for TikTok, YouTube or WhatsApp.", FIFTH));

    // The model of the editor, in its own units.
    private static final double WIDTH = 600;
    private static final double HEIGHT = 380;
    private static final double TOP = 32;
    private static final double SIDE = 58;
    private static final double STRIP = 306;
    private static final double PAPER_X = 114;
    private static final double PAPER_Y = 46;
    private static final double PAPER_WIDTH = 430;
    private static final double PAPER_HEIGHT = 242;
    private static final Point2D PENCIL_BUTTON = new Point2D(29, 56);
    private static final Point2D PLAY_BUTTON = new Point2D(43, 330);
    private static final Point2D NEW_FRAME_BUTTON = new Point2D(51, 357);
    private static final Point2D EXPORT_BUTTON = new Point2D(562, 16);

    private static final Color ACCENT = Color.web("#ff6b35");
    private static final Color INK = Color.web("#1d1d1d");
    private static final Color GHOST = Color.web("#a9c4f5");
    private static final Color QUIET = Color.web("#9a9a9a");

    // The ball in the film: where it is, and how squashed, in each of the frames.
    private static final int FRAMES = 8;
    private static final double[] BALL_X = {2.0, 3.5, 5.0, 6.6, 8.2, 9.8, 11.4, 13.2};
    private static final double[] BALL_Y = {2.0, 3.6, 6.45, 4.2, 3.0, 4.2, 6.45, 4.4};
    private static final double[] BALL_WIDTH = {1.05, 0.95, 1.35, 0.95, 1.05, 0.95, 1.35, 0.95};
    private static final double[] BALL_HEIGHT = {1.05, 1.2, 0.72, 1.2, 1.05, 1.2, 0.72, 1.2};
    private static final double GROUND = 7.2;
    /** How the time of one drawing is shared: up to here the ground, then the ball, then its face. */
    private static final double GROUND_DONE = 0.25;
    private static final double BALL_DONE = 0.72;
    private static final double EYES_DONE = 0.86;
    private static final double FRAMES_PER_SECOND = 8;

    private final Canvas canvas = new Canvas();
    private final ReadOnlyDoubleWrapper time = new ReadOnlyDoubleWrapper();
    private final ReadOnlyBooleanWrapper playing = new ReadOnlyBooleanWrapper();
    private long lastTick;

    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            // Never jump ahead after a pause of the whole app.
            double passed = lastTick == 0 ? 0 : Math.min(0.1, (now - lastTick) / 1e9);
            lastTick = now;
            time.set((time.get() + passed) % END);
            draw(time.get());
        }
    };

    public GuideDemo(double width) {
        double height = Math.round(width * HEIGHT / WIDTH);
        canvas.setWidth(width);
        canvas.setHeight(height);
        setMinSize(width, height);
        setMaxSize(width, height);
        setPrefSize(width, height);
        getChildren().add(canvas);
        draw(0);
        // Closing the guide also stops the film.
        sceneProperty().addListener((observable, before, scene) -> {
            if (scene == null) {
                pause();
            }
        });
    }

    public void play() {
        lastTick = 0;
        timer.start();
        playing.set(true);
    }

    public void pause() {
        timer.stop();
        playing.set(false);
    }

    public ReadOnlyBooleanProperty playingProperty() {
        return playing.getReadOnlyProperty();
    }

    /** Where the film is, in seconds. */
    public ReadOnlyDoubleProperty timeProperty() {
        return time.getReadOnlyProperty();
    }

    /** Jumps to the start of a step. */
    public void showStep(int step) {
        time.set(STEPS.get(step).start());
        draw(time.get());
    }

    /** The step that is on screen at a moment. */
    public static int stepAt(double time) {
        int step = STEPS.size() - 1;
        while (STEPS.get(step).start() > time) {
            step--;
        }
        return step;
    }

    /** How far through its step a moment is, from 0 to 1. */
    public static double progressAt(double time) {
        int step = stepAt(time);
        double end = step + 1 < STEPS.size() ? STEPS.get(step + 1).start() : END;
        return (time - STEPS.get(step).start()) / (end - STEPS.get(step).start());
    }

    // ---------------------------------------------------------------- the film

    /** Draws the whole picture for one moment. */
    void draw(double t) {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double scale = canvas.getWidth() / WIDTH;
        g.save();
        g.scale(scale, scale);
        g.clearRect(0, 0, WIDTH, HEIGHT);
        g.setTextBaseline(VPos.CENTER);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);

        boolean playingBack = t >= CLICK_PLAY && t < FIFTH;
        int frames = framesAt(t);
        int current = playingBack ? (int) ((t - CLICK_PLAY) * FRAMES_PER_SECOND) % FRAMES : frames - 1;

        drawEditor(g, t, playingBack);
        drawPaper(g, t, current, playingBack);
        drawStrip(g, t, frames, current);
        if (t >= CLICK_EXPORT) {
            drawExport(g, t);
        }
        drawCursor(g, t);

        // Fade between the end and the beginning.
        double fade = Math.max(1 - t / 0.3, 1 - (END - t) / 0.3);
        if (fade > 0) {
            g.setFill(Color.web("#121212", Math.min(1, fade)));
            g.fillRoundRect(0, 0, WIDTH, HEIGHT, 16, 16);
        }
        g.restore();
    }

    private static int framesAt(double t) {
        if (t < CLICK_NEW_FRAME) {
            return 1;
        }
        return t < FAST_FORWARD ? 2 : Math.min(FRAMES, 3 + (int) ((t - FAST_FORWARD) / FAST_FRAME));
    }

    /** How much of a frame's drawing is finished, from 0 to 1. */
    private static double drawnAt(int frame, double t) {
        if (frame == 0) {
            return part(t, DRAW_FIRST, DRAW_FIRST_END);
        }
        if (frame == 1) {
            return part(t, DRAW_SECOND, DRAW_SECOND_END);
        }
        double start = FAST_FORWARD + (frame - 2) * FAST_FRAME;
        return part(t, start + 0.03, start + FAST_FRAME - 0.05);
    }

    /** 0 before {@code from}, 1 after {@code to}, and evenly in between. */
    private static double part(double t, double from, double to) {
        return Math.max(0, Math.min(1, (t - from) / (to - from)));
    }

    /** The same, starting and stopping gently. */
    private static double ease(double t, double from, double to) {
        double p = part(t, from, to);
        return p * p * (3 - 2 * p);
    }

    // ---------------------------------------------------------------- the editor around the paper

    private void drawEditor(GraphicsContext g, double t, boolean playingBack) {
        g.setFill(Color.web("#0a0a0a"));
        g.fillRoundRect(0, 0, WIDTH, HEIGHT, 16, 16);
        g.setFill(Color.web("#1e1e1e"));
        g.fillRoundRect(0, 0, WIDTH, TOP + 10, 16, 16);
        g.setFill(Color.web("#181818"));
        g.fillRect(0, TOP, SIDE, STRIP - TOP);
        g.fillRoundRect(0, STRIP, WIDTH, HEIGHT - STRIP, 16, 16);
        g.fillRect(0, STRIP, WIDTH, 20);
        g.setFill(Color.web("#0a0a0a"));
        g.fillRect(SIDE, TOP, WIDTH - SIDE, 12);
        g.setStroke(Color.web("#2c2c2c"));
        g.setLineWidth(1);
        g.strokeLine(0, TOP, WIDTH, TOP);
        g.strokeLine(SIDE, TOP, SIDE, STRIP);
        g.strokeLine(0, STRIP, WIDTH, STRIP);
        g.strokeLine(102, STRIP, 102, HEIGHT);

        // Top bar
        text(g, "Pencil", 14, 16, 10, FontWeight.BOLD, Color.web("#ededed"), TextAlignment.LEFT);
        text(g, "Size", 62, 16, 9, FontWeight.NORMAL, QUIET, TextAlignment.LEFT);
        g.setStroke(Color.web("#4a4a4a"));
        g.setLineWidth(3);
        g.strokeLine(86, 16, 146, 16);
        g.setFill(Color.web("#ededed"));
        g.fillOval(92, 11.5, 9, 9);
        button(g, EXPORT_BUTTON, 56, "Export", ACCENT, INK, press(t, CLICK_EXPORT));

        // Tools
        boolean pencil = t >= CLICK_PENCIL;
        String[] names = {"Pencil", "Eraser", "Line", "Circle"};
        for (int i = 0; i < names.length; i++) {
            double y = PENCIL_BUTTON.getY() + i * 46;
            boolean selected = i == 0 && pencil;
            if (selected) {
                double size = 46 - 3 * press(t, CLICK_PENCIL);
                g.setFill(ACCENT);
                g.fillRoundRect(29 - size / 2, y - 18, size, 36, 8, 8);
            }
            Color color = selected ? INK : Color.web("#d0d0d0");
            toolIcon(g, i, 29, y - 6, color);
            text(g, names[i], 29, y + 10, 8, selected ? FontWeight.BOLD : FontWeight.NORMAL,
                    selected ? INK : QUIET, TextAlignment.CENTER);
        }

        // Play and New frame
        button(g, PLAY_BUTTON, 62, playingBack ? "Stop" : "Play", Color.web("#ededed"), INK, press(t, CLICK_PLAY));
        button(g, NEW_FRAME_BUTTON, 78, "+ New frame", Color.web("#2a2a2a"), Color.web("#ededed"),
                press(t, CLICK_NEW_FRAME));
    }

    private static void toolIcon(GraphicsContext g, int tool, double x, double y, Color color) {
        g.setStroke(color);
        g.setFill(color);
        g.setLineWidth(1.4);
        switch (tool) {
            case 0 -> g.fillPolygon(new double[] {x - 6, x - 6, x + 3, x + 6, x - 3},
                    new double[] {y + 6, y + 3, y - 6, y - 3, y + 6}, 5);
            case 1 -> g.strokePolygon(new double[] {x - 2, x - 6, x + 2, x + 6},
                    new double[] {y + 6, y + 2, y - 6, y - 2}, 4);
            case 2 -> g.strokeLine(x - 6, y + 5, x + 6, y - 5);
            default -> g.strokeOval(x - 5.5, y - 5.5, 11, 11);
        }
    }

    private static void button(GraphicsContext g, Point2D center, double width, String label,
                               Color fill, Color text, double pressed) {
        double w = width - 3 * pressed;
        double h = 21 - 2 * pressed;
        g.setFill(pressed > 0 ? fill.interpolate(Color.WHITE, 0.25 * pressed) : fill);
        g.fillRoundRect(center.getX() - w / 2, center.getY() - h / 2, w, h, 8, 8);
        text(g, label, center.getX(), center.getY(), 9.5, FontWeight.BOLD, text, TextAlignment.CENTER);
    }

    /** 1 at the moment of a click, fading to 0 shortly after. */
    private static double press(double t, double click) {
        return t < click ? 0 : 1 - part(t, click, click + 0.25);
    }

    private static void text(GraphicsContext g, String text, double x, double y, double size,
                             FontWeight weight, Color color, TextAlignment alignment) {
        g.setFont(Font.font("Inter 18pt", weight, size));
        g.setFill(color);
        g.setTextAlign(alignment);
        g.fillText(text, x, y);
    }

    // ---------------------------------------------------------------- the drawings

    private void drawPaper(GraphicsContext g, double t, int current, boolean playingBack) {
        g.setFill(Color.WHITE);
        g.fillRect(PAPER_X, PAPER_Y, PAPER_WIDTH, PAPER_HEIGHT);

        if (t < DRAW_FIRST) {
            text(g, "Draw your first frame here", PAPER_X + PAPER_WIDTH / 2, PAPER_Y + PAPER_HEIGHT / 2,
                    13, FontWeight.NORMAL, QUIET, TextAlignment.CENTER);
        }
        double unit = PAPER_WIDTH / 16;
        if (playingBack) {
            drawFrame(g, current, 1, PAPER_X, PAPER_Y, unit, INK);
            return;
        }
        if (current > 0 && t < FOURTH) {
            drawFrame(g, current - 1, 1, PAPER_X, PAPER_Y, unit, GHOST);
        }
        drawFrame(g, current, drawnAt(current, t), PAPER_X, PAPER_Y, unit, INK);

        if (t >= FAST_FORWARD && t < FAST_FORWARD + FAST_FRAME * (FRAMES - 2)) {
            g.setFill(Color.web("#1d1d1d", 0.85));
            g.fillRoundRect(PAPER_X + PAPER_WIDTH - 92, PAPER_Y + 10, 82, 21, 21, 21);
            g.setFill(Color.WHITE);
            for (int i = 0; i < 2; i++) {
                double x = PAPER_X + PAPER_WIDTH - 82 + i * 7;
                g.fillPolygon(new double[] {x, x + 7, x}, new double[] {PAPER_Y + 16, PAPER_Y + 20.5, PAPER_Y + 25}, 3);
            }
            text(g, "Sped up", PAPER_X + PAPER_WIDTH - 62, PAPER_Y + 20.5, 9, FontWeight.BOLD,
                    Color.WHITE, TextAlignment.LEFT);
        }
    }

    /** Draws a frame as far as it has got. {@code unit} is a sixteenth of the paper's width. */
    private static void drawFrame(GraphicsContext g, int frame, double drawn, double x, double y,
                                  double unit, Color color) {
        if (drawn <= 0) {
            return;
        }
        g.setStroke(color);
        g.setLineWidth(Math.max(0.8, unit * 0.14));
        // Each line stops just short of where the pencil is lifted and moved to the next one.
        double lift = 0.0001;
        double secondEye = (BALL_DONE + EYES_DONE) / 2;
        trace(g, frame, 0, Math.min(drawn, GROUND_DONE - lift), x, y, unit);
        trace(g, frame, GROUND_DONE, Math.min(drawn, BALL_DONE - lift), x, y, unit);
        trace(g, frame, BALL_DONE, Math.min(drawn, secondEye - lift), x, y, unit);
        trace(g, frame, secondEye, Math.min(drawn, EYES_DONE - lift), x, y, unit);
        trace(g, frame, EYES_DONE, drawn, x, y, unit);
    }

    /** One unbroken pencil line. */
    private static void trace(GraphicsContext g, int frame, double from, double to, double x, double y, double unit) {
        if (to <= from) {
            return;
        }
        int points = Math.max(2, (int) ((to - from) * 160));
        g.beginPath();
        for (int i = 0; i <= points; i++) {
            Point2D p = pencilAt(frame, from + (to - from) * i / points);
            if (i == 0) {
                g.moveTo(x + p.getX() * unit, y + p.getY() * unit);
            } else {
                g.lineTo(x + p.getX() * unit, y + p.getY() * unit);
            }
        }
        g.stroke();
    }

    /** Where the pencil is, on a paper 16 wide and 9 high, when this much of a frame is drawn. */
    private static Point2D pencilAt(int frame, double drawn) {
        double x = BALL_X[frame];
        double y = BALL_Y[frame];
        double w = BALL_WIDTH[frame];
        double h = BALL_HEIGHT[frame];
        if (drawn < GROUND_DONE) {
            double p = drawn / GROUND_DONE;
            return new Point2D(0.7 + 14.6 * p, GROUND + 0.05 * Math.sin(p * 9 + frame));
        }
        if (drawn < BALL_DONE) {
            double angle = -Math.PI / 2 + 2.05 * Math.PI * (drawn - GROUND_DONE) / (BALL_DONE - GROUND_DONE);
            return new Point2D(x + w * Math.cos(angle), y + h * Math.sin(angle));
        }
        if (drawn < EYES_DONE) {
            double p = (drawn - BALL_DONE) / (EYES_DONE - BALL_DONE) * 2;
            boolean second = p >= 1;
            return new Point2D(x + w * (second ? 0.3 : -0.25), y - h * 0.3 + h * 0.28 * (second ? p - 1 : p));
        }
        double p = (drawn - EYES_DONE) / (1 - EYES_DONE);
        double angle = Math.PI * (0.85 - 0.7 * p);
        return new Point2D(x + w * 0.55 * Math.cos(angle), y + h * (0.12 + 0.42 * Math.sin(angle)));
    }

    // ---------------------------------------------------------------- the frames along the bottom

    private void drawStrip(GraphicsContext g, double t, int frames, int current) {
        double width = 52;
        double height = 29;
        for (int i = 0; i < frames; i++) {
            double x = 112 + i * 60.5;
            double y = STRIP + 14;
            double added = i == 0 ? 0 : i == 1 ? CLICK_NEW_FRAME : FAST_FORWARD + (i - 2) * FAST_FRAME;
            double grown = i == 0 ? 1 : 0.7 + 0.3 * ease(t, added, added + 0.18);
            g.save();
            g.translate(x + width / 2, y + height / 2);
            g.scale(grown, grown);
            g.translate(-x - width / 2, -y - height / 2);
            boolean selected = i == current;
            g.setFill(Color.web("#262626"));
            g.fillRoundRect(x - 3, y - 3, width + 6, height + 21, 7, 7);
            if (selected) {
                g.setStroke(ACCENT);
                g.setLineWidth(1.8);
                g.strokeRoundRect(x - 3, y - 3, width + 6, height + 21, 7, 7);
            }
            g.setFill(Color.WHITE);
            g.fillRect(x, y, width, height);
            drawFrame(g, i, drawnAt(i, t), x, y, width / 16, INK);
            text(g, String.valueOf(i + 1), x + width / 2, y + height + 9, 8,
                    selected ? FontWeight.BOLD : FontWeight.NORMAL, selected ? Color.WHITE : QUIET, TextAlignment.CENTER);
            g.restore();
        }
    }

    // ---------------------------------------------------------------- exporting

    private void drawExport(GraphicsContext g, double t) {
        double shown = ease(t, CLICK_EXPORT + 0.1, CLICK_EXPORT + 0.4);
        g.save();
        g.setGlobalAlpha(shown);
        g.setFill(Color.web("#000000", 0.55));
        g.fillRect(SIDE, TOP, WIDTH - SIDE, STRIP - TOP);
        double w = 220;
        double h = 118;
        double x = PAPER_X + (PAPER_WIDTH - w) / 2;
        double y = PAPER_Y + (PAPER_HEIGHT - h) / 2 + 12 * (1 - shown);
        g.setFill(Color.web("#1c1c1c"));
        g.fillRoundRect(x, y, w, h, 16, 16);
        g.setStroke(Color.web("#3a3a3a"));
        g.setLineWidth(1);
        g.strokeRoundRect(x, y, w, h, 16, 16);

        double middle = x + w / 2;
        double ready = ease(t, EXPORT_END, EXPORT_END + 0.25);
        if (ready == 0) {
            text(g, "Making your video", middle, y + 38, 13, FontWeight.BOLD, Color.WHITE, TextAlignment.CENTER);
            double progress = ease(t, EXPORT_START, EXPORT_END);
            g.setFill(Color.web("#3a3a3a"));
            g.fillRoundRect(x + 28, y + 62, w - 56, 7, 7, 7);
            g.setFill(ACCENT);
            g.fillRoundRect(x + 28, y + 62, Math.max(7, (w - 56) * progress), 7, 7, 7);
            text(g, Math.round(progress * 100) + "%", middle, y + 88, 10, FontWeight.NORMAL, QUIET, TextAlignment.CENTER);
        } else {
            double radius = 17 * (0.7 + 0.3 * ready);
            g.setFill(Color.web("#2fb66d"));
            g.fillOval(middle - radius, y + 34 - radius, radius * 2, radius * 2);
            g.setStroke(Color.WHITE);
            g.setLineWidth(3);
            g.strokePolyline(new double[] {middle - 7, middle - 2, middle + 8}, new double[] {y + 34, y + 39.5, y + 28}, 3);
            text(g, "Ready to share", middle, y + 70, 13, FontWeight.BOLD, Color.WHITE, TextAlignment.CENTER);
            text(g, "bouncing ball.mp4", middle, y + 90, 10, FontWeight.NORMAL, QUIET, TextAlignment.CENTER);
        }
        g.restore();
    }

    // ---------------------------------------------------------------- the cursor

    private void drawCursor(GraphicsContext g, double t) {
        int frame = framesAt(t) - 1;
        double drawn = drawnAt(frame, t);
        boolean pencil = drawn > 0 && drawn < 1 || t >= FAST_FORWARD && t < FAST_FORWARD + FAST_FRAME * (FRAMES - 2);
        if (pencil) {
            Point2D p = onPaper(frame, drawn);
            g.setFill(ACCENT);
            g.fillPolygon(new double[] {p.getX(), p.getX() + 3, p.getX() + 21, p.getX() + 27, p.getX() + 9},
                    new double[] {p.getY(), p.getY() - 9, p.getY() - 27, p.getY() - 21, p.getY() - 3}, 5);
            g.setFill(INK);
            g.fillPolygon(new double[] {p.getX(), p.getX() + 2, p.getX() + 5},
                    new double[] {p.getY(), p.getY() - 5, p.getY() - 2}, 3);
            return;
        }

        Point2D p = cursorAt(t);
        for (double click : new double[] {CLICK_PENCIL, CLICK_NEW_FRAME, CLICK_PLAY, CLICK_EXPORT}) {
            double ring = part(t, click, click + 0.45);
            if (ring > 0 && ring < 1) {
                g.setStroke(Color.color(1, 1, 1, 0.8 * (1 - ring)));
                g.setLineWidth(2);
                double r = 5 + 17 * ring;
                g.strokeOval(p.getX() - r, p.getY() - r, r * 2, r * 2);
            }
        }
        double x = p.getX();
        double y = p.getY();
        double[] xs = {x, x, x + 4.4, x + 7.4, x + 10.4, x + 7.4, x + 13};
        double[] ys = {y, y + 18, y + 14, y + 21, y + 19.6, y + 12.8, y + 12.8};
        g.setFill(Color.WHITE);
        g.fillPolygon(xs, ys, xs.length);
        g.setStroke(Color.BLACK);
        g.setLineWidth(1.2);
        g.strokePolygon(xs, ys, xs.length);
    }

    private static Point2D onPaper(int frame, double drawn) {
        double unit = PAPER_WIDTH / 16;
        Point2D p = pencilAt(frame, drawn);
        return new Point2D(PAPER_X + p.getX() * unit, PAPER_Y + p.getY() * unit);
    }

    /** The arrow's path from one button to the next. */
    private static Point2D cursorAt(double t) {
        if (t < DRAW_FIRST_END) {
            Point2D start = new Point2D(300, 190);
            return t < 1.05 ? move(start, PENCIL_BUTTON, t, 0.25, 0.85)
                    : move(PENCIL_BUTTON, onPaper(0, 0), t, 1.05, DRAW_FIRST - 0.05);
        }
        if (t < DRAW_SECOND_END) {
            return t < THIRD ? move(onPaper(0, 1), NEW_FRAME_BUTTON, t, SECOND + 0.1, CLICK_NEW_FRAME - 0.05)
                    : move(NEW_FRAME_BUTTON, onPaper(1, 0), t, THIRD, DRAW_SECOND - 0.05);
        }
        Point2D last = onPaper(FRAMES - 1, 1);
        if (t < FAST_FORWARD) {
            return onPaper(1, 1);
        }
        if (t < FIFTH) {
            Point2D aside = new Point2D(80, 286);
            return t < CLICK_PLAY + 0.5 ? move(last, PLAY_BUTTON, t, FOURTH + 0.1, CLICK_PLAY - 0.05)
                    : move(PLAY_BUTTON, aside, t, CLICK_PLAY + 0.5, CLICK_PLAY + 1.1);
        }
        return move(new Point2D(80, 286), EXPORT_BUTTON, t, FIFTH + 0.1, CLICK_EXPORT - 0.05);
    }

    private static Point2D move(Point2D from, Point2D to, double t, double start, double end) {
        return from.add(to.subtract(from).multiply(ease(t, start, end)));
    }
}
