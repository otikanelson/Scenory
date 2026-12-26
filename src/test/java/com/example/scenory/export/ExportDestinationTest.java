package com.example.scenory.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.scenory.export.ExportShape.Size;
import com.example.scenory.model.Project;

public class ExportDestinationTest {

    private static final List<Integer> SIZES = List.of(480, 720, 1080);

    private static Size suggest(ExportDestination destination, int width, int height) {
        Project project = Project.createNew("Test", width, height, 12);
        return destination.getShape().size(project, destination.suggestSize(project, SIZES));
    }

    @Test
    public void aDrawingInTheRightShapeKeepsItsSize() {
        assertEquals(new Size(720, 1280), suggest(ExportDestination.TIKTOK, 720, 1280));
        assertEquals(new Size(1080, 1920), suggest(ExportDestination.TIKTOK, 1080, 1920));
        assertEquals(new Size(1920, 1080), suggest(ExportDestination.YOUTUBE, 1920, 1080));
    }

    @Test
    public void chatsAndGifsStaySmall() {
        assertEquals(new Size(1280, 720), suggest(ExportDestination.WHATSAPP, 1920, 1080));
        assertEquals(new Size(854, 480), suggest(ExportDestination.GIF, 1920, 1080));
    }

    @Test
    public void nothingIsEnlargedByItself() {
        for (ExportDestination destination : ExportDestination.values()) {
            for (int[] size : new int[][] {{720, 1280}, {1280, 720}, {1920, 1080}, {1080, 1080}}) {
                Project project = Project.createNew("Test", size[0], size[1], 12);
                int suggested = destination.suggestSize(project, SIZES);
                assertTrue(destination.getShape().scale(project, suggested) <= 1.01,
                        destination + " " + size[0] + " x " + size[1]);
            }
        }
    }

    @Test
    public void sizesAreEvenBecauseVideoNeedsIt() {
        for (int[] size : new int[][] {{854, 480}, {333, 777}, {1280, 720}, {101, 100}}) {
            Project project = Project.createNew("Test", size[0], size[1], 12);
            for (ExportShape shape : ExportShape.values()) {
                for (int shorter : SIZES) {
                    Size result = shape.size(project, shorter);
                    assertEquals(0, result.width() % 2);
                    assertEquals(0, result.height() % 2);
                }
            }
        }
    }

    @Test
    public void theProjectsOwnShapeIsRecognised() {
        assertEquals(ExportShape.VERTICAL, ExportShape.of(Project.createNew("Test", 1080, 1920, 12)));
        assertEquals(ExportShape.WIDESCREEN, ExportShape.of(Project.createNew("Test", 1280, 720, 12)));
        assertEquals(ExportShape.SQUARE, ExportShape.of(Project.createNew("Test", 720, 720, 12)));
        assertEquals(ExportShape.ORIGINAL, ExportShape.of(Project.createNew("Test", 800, 600, 12)));
    }
}
