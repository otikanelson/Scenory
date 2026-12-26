package com.example.scenory.view.components;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.BiConsumer;

import com.example.scenory.drawing.Artboard;
import com.example.scenory.enums.DrawingTool;

import javafx.scene.Cursor;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The paper on screen. It shows, from bottom to top: the paper colour, the previous
 * frame as a faint guide, the frame being drawn, and during playback the animation.
 *
 * The drawing itself lives in the {@link Artboard}; this class passes the mouse to it
 * and repaints whatever changed.
 */
public class DrawingCanvas extends Pane {

    /** How strongly the previous frame shows through, and the blue it is tinted with. */
    private static final double ONION_OPACITY = 0.4;
    private static final int ONION_RED = 0x3B;
    private static final int ONION_GREEN = 0x82;
    private static final int ONION_BLUE = 0xF6;

    private final Artboard artboard;
    private final WritableImage drawing;
    private final ImageView drawingView;
    private final ImageView onionView = new ImageView();
    private final ImageView playbackView = new ImageView();
    private final WritableImage playbackImage;
    private final Circle brushOutline = new Circle();
    private final Circle brushOutlineLight = new Circle();

    private DrawingTool tool = DrawingTool.PENCIL;
    private Color color = Color.BLACK;
    private double brushSize = DrawingTool.PENCIL.getDefaultSize();
    private double brushOpacity = 1;
    private double zoom = 1;

    private BiConsumer<DrawingTool, Artboard.Edit> onEdit = (usedTool, edit) -> { };

    public DrawingCanvas(int width, int height, Color paper) {
        artboard = new Artboard(width, height);
        drawing = new WritableImage(width, height);
        drawingView = new ImageView(drawing);
        playbackImage = new WritableImage(width, height);
        playbackView.setImage(playbackImage);
        playbackView.setVisible(false);
        onionView.setOpacity(ONION_OPACITY);

        setMinSize(width, height);
        setPrefSize(width, height);
        setMaxSize(width, height);
        setClip(new javafx.scene.shape.Rectangle(width, height));
        setPaper(paper);
        setFocusTraversable(true);

        for (Circle outline : new Circle[] {brushOutlineLight, brushOutline}) {
            outline.setFill(null);
            outline.setMouseTransparent(true);
            outline.setVisible(false);
        }
        brushOutlineLight.setStroke(Color.color(1, 1, 1, 0.8));
        brushOutline.setStroke(Color.color(0, 0, 0, 0.6));
        getChildren().addAll(onionView, drawingView, brushOutlineLight, brushOutline, playbackView);

        setCursor(Cursor.CROSSHAIR);
        updateBrushOutline();
        setOnMousePressed(this::mousePressed);
        setOnMouseDragged(this::mouseDragged);
        setOnMouseReleased(this::mouseReleased);
        setOnMouseMoved(this::moveBrushOutline);
        setOnMouseExited(event -> showBrushOutline(false));
    }

    // ---------------------------------------------------------------- drawing

    private void mousePressed(MouseEvent event) {
        requestFocus();
        if (event.getButton() != MouseButton.PRIMARY || isPlaying() || artboard.isDrawing()) {
            return;
        }
        int rgb = (int) Math.round(color.getRed() * 255) << 16
                | (int) Math.round(color.getGreen() * 255) << 8
                | (int) Math.round(color.getBlue() * 255);
        repaint(artboard.beginStroke(tool, rgb, brushSize, brushOpacity, event.getX(), event.getY()));
        event.consume();
    }

    private void mouseDragged(MouseEvent event) {
        moveBrushOutline(event);
        if (artboard.isDrawing()) {
            repaint(artboard.continueStroke(event.getX(), event.getY(), event.isShiftDown()));
            event.consume();
        }
    }

    private void mouseReleased(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || !artboard.isDrawing()) {
            return;
        }
        repaint(artboard.finishLine());
        Artboard.Edit edit = artboard.endStroke();
        if (edit != null) {
            onEdit.accept(tool, edit);
        }
        event.consume();
    }

    /** Called with the tool and the change after every stroke that altered the page. */
    public void setOnEdit(BiConsumer<DrawingTool, Artboard.Edit> onEdit) {
        this.onEdit = onEdit;
    }

    public Artboard getArtboard() {
        return artboard;
    }

    /** Shows the whole page again, after it was replaced. */
    public void repaintAll() {
        repaint(new Rectangle(0, 0, artboard.getWidth(), artboard.getHeight()));
    }

    public void repaint(Rectangle r) {
        if (!r.isEmpty()) {
            drawing.getPixelWriter().setPixels(r.x, r.y, r.width, r.height, PixelFormat.getIntArgbPreInstance(),
                    artboard.getPixels(), r.y * artboard.getWidth() + r.x, artboard.getWidth());
        }
    }

    // ---------------------------------------------------------------- the brush

    public void setTool(DrawingTool tool) {
        this.tool = tool;
        updateBrushOutline();
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public void setBrushSize(double size) {
        this.brushSize = size;
        updateBrushOutline();
    }

    /** From 0 to 1. */
    public void setBrushOpacity(double opacity) {
        this.brushOpacity = opacity;
    }

    /** Tells the canvas how large it is shown, so the brush outline stays one pixel thin. */
    public void setZoom(double zoom) {
        this.zoom = zoom;
        updateBrushOutline();
    }

    private void updateBrushOutline() {
        double line = 1 / zoom;
        brushOutline.setRadius(brushSize / 2);
        brushOutline.setStrokeWidth(line);
        brushOutlineLight.setRadius(brushSize / 2 + line);
        brushOutlineLight.setStrokeWidth(line);
    }

    private void moveBrushOutline(MouseEvent event) {
        for (Circle outline : new Circle[] {brushOutline, brushOutlineLight}) {
            outline.setCenterX(event.getX());
            outline.setCenterY(event.getY());
        }
        // A ring around a brush this small would only hide where it points.
        showBrushOutline(!isPlaying() && !tool.isShape() && brushSize * zoom >= 8);
    }

    private void showBrushOutline(boolean visible) {
        brushOutline.setVisible(visible);
        brushOutlineLight.setVisible(visible);
    }

    // ---------------------------------------------------------------- paper, previous frame, playback

    public final void setPaper(Color paper) {
        setStyle("-fx-background-color: " + String.format("#%02x%02x%02x;",
                Math.round(paper.getRed() * 255), Math.round(paper.getGreen() * 255),
                Math.round(paper.getBlue() * 255)));
    }

    /** Shows a faint blue copy of the previous frame under the drawing, or nothing when it is null. */
    public void setOnionSkin(BufferedImage previous) {
        if (previous == null) {
            onionView.setImage(null);
            return;
        }
        int width = artboard.getWidth();
        int height = artboard.getHeight();
        int[] pixels = previous.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            if (p >>> 24 != 0) {
                pixels[i] = p & 0xFF000000
                        | tint(p >> 16 & 0xFF, ONION_RED) << 16
                        | tint(p >> 8 & 0xFF, ONION_GREEN) << 8
                        | tint(p & 0xFF, ONION_BLUE);
            }
        }
        WritableImage image = new WritableImage(width, height);
        image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
        onionView.setImage(image);
    }

    private static int tint(int part, int toward) {
        return (part + 3 * toward) / 4;
    }

    public boolean isPlaying() {
        return playbackView.isVisible();
    }

    /** Covers the drawing with one picture of the animation. */
    public void showPlayback(BufferedImage picture) {
        int[] pixels = ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
        playbackImage.getPixelWriter().setPixels(0, 0, picture.getWidth(), picture.getHeight(),
                PixelFormat.getIntArgbPreInstance(), pixels, 0, picture.getWidth());
        playbackView.setVisible(true);
        showBrushOutline(false);
        setCursor(Cursor.DEFAULT);
    }

    public void hidePlayback() {
        playbackView.setVisible(false);
        setCursor(Cursor.CROSSHAIR);
    }
}
