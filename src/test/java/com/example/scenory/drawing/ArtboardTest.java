package com.example.scenory.drawing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import com.example.scenory.enums.DrawingTool;

public class ArtboardTest {

    private final Artboard artboard = new Artboard(100, 80);

    private Artboard.Edit draw(DrawingTool tool, double size, double opacity, double... points) {
        artboard.beginStroke(tool, 0xFF0000, size, opacity, points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            artboard.continueStroke(points[i], points[i + 1], false);
        }
        artboard.finishLine();
        return artboard.endStroke();
    }

    private int pixel(int x, int y) {
        return artboard.getPage().getRGB(x, y);
    }

    @Test
    public void pencilDrawsInTheChosenColour() {
        draw(DrawingTool.PENCIL, 6, 1, 10, 40, 50, 40, 90, 40);
        assertEquals(0xFFFF0000, pixel(50, 40));
        assertEquals(0, pixel(50, 60));
    }

    @Test
    public void aLineReachesTheLastPoint() {
        draw(DrawingTool.PENCIL, 6, 1, 10, 40, 90, 40);
        assertEquals(0xFFFF0000, pixel(90, 40));
    }

    @Test
    public void aClickLeavesADot() {
        draw(DrawingTool.PENCIL, 8, 1, 30, 30);
        assertEquals(0xFFFF0000, pixel(30, 30));
    }

    @Test
    public void eraserMakesThePageTransparentAgain() {
        draw(DrawingTool.PENCIL, 10, 1, 10, 40, 90, 40);
        draw(DrawingTool.ERASER, 30, 1, 50, 40);
        assertEquals(0, pixel(50, 40));
        assertEquals(0xFFFF0000, pixel(15, 40));
    }

    @Test
    public void erasingABlankPageChangesNothing() {
        assertNull(draw(DrawingTool.ERASER, 30, 1, 10, 10, 90, 70));
        assertTrue(artboard.isBlank());
    }

    @Test
    public void aSeeThroughStrokeDoesNotDarkenWhereItCrossesItself() {
        draw(DrawingTool.PENCIL, 10, 0.5, 10, 40, 90, 40, 10, 40, 90, 40);
        assertEquals(128, pixel(50, 40) >>> 24, 2);
    }

    @Test
    public void onlyTheLastPreviewOfAShapeStays() {
        artboard.beginStroke(DrawingTool.RECTANGLE, 0, 2, 1, 10, 10);
        artboard.continueStroke(90, 70, false);
        artboard.continueStroke(30, 30, false);
        assertNotNull(artboard.endStroke());
        assertEquals(0, pixel(90, 40));
        assertEquals(0xFF000000, pixel(30, 20));
    }

    @Test
    public void shiftMakesASquare() {
        artboard.beginStroke(DrawingTool.RECTANGLE, 0, 2, 1, 10, 10);
        artboard.continueStroke(50, 20, true);
        artboard.endStroke();
        assertEquals(0xFF000000, pixel(30, 50));
    }

    @Test
    public void undoingAnEditRestoresThePageExactly() {
        draw(DrawingTool.PENCIL, 5, 0.7, 5, 5, 60, 70);
        int[] before = artboard.getPixels().clone();
        Artboard.Edit edit = draw(DrawingTool.CIRCLE, 9, 0.4, 20, 10, 95, 75);
        int[] after = artboard.getPixels().clone();

        artboard.setPixels(edit.x(), edit.y(), edit.width(), edit.height(), edit.before());
        assertArrayEquals(before, artboard.getPixels());
        artboard.setPixels(edit.x(), edit.y(), edit.width(), edit.height(), edit.after());
        assertArrayEquals(after, artboard.getPixels());
    }

    @Test
    public void drawingOutsideThePageIsHarmless() {
        assertNull(draw(DrawingTool.PENCIL, 5, 1, -50, -50, -20, 200));
        assertNotNull(draw(DrawingTool.LINE, 5, 1, -50, 40, 500, 40));
        assertEquals(0xFFFF0000, pixel(0, 40));
    }

    @Test
    public void storingADrawingLosesNothing() throws IOException {
        draw(DrawingTool.PENCIL, 9, 1, 5, 5, 60, 70, 90, 10);
        byte[] once = Pictures.toPng(artboard.getPage());
        Artboard copy = new Artboard(100, 80);
        for (int i = 0; i < 5; i++) {
            copy.load(Pictures.fromPng(once));
            assertArrayEquals(once, Pictures.toPng(copy.getPage()));
        }
    }
}
