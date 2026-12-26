package com.example.scenory.persistence;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

public class ProjectFileTest {

    @TempDir
    Path folder;

    private static byte[] picture(int argb) {
        BufferedImage image = new BufferedImage(64, 36, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(5, 5, argb);
        return Pictures.toPng(image);
    }

    private static Project createProject() {
        Project project = Project.createNew("Égbé & friends: \"take 1\"", 64, 36, 15);
        List<Frame> frames = project.getActiveScene().getFrames();
        frames.get(0).setImage(picture(0xFFFF0000));
        frames.add(new Frame()); // blank
        frames.add(new Frame("last", picture(0x8000FF00)));
        return project;
    }

    private Path zipWith(String json) throws IOException {
        Path file = folder.resolve("made.scenory");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("project.json"));
            zip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return file;
    }

    private static String message(Path file) {
        return assertThrows(IOException.class, () -> ProjectFile.load(file)).getMessage();
    }

    @Test
    public void openingGivesBackWhatWasSaved() throws IOException {
        Project saved = createProject();
        Path file = folder.resolve("test.scenory");
        ProjectFile.save(saved, file);
        Project opened = ProjectFile.load(file);

        assertEquals(saved.getName(), opened.getName());
        assertEquals(64, opened.getWidth());
        assertEquals(36, opened.getHeight());
        assertEquals(15, opened.getFps());
        assertEquals(saved.getCreatedDate(), opened.getCreatedDate());
        assertEquals(file.toAbsolutePath(), opened.getFile());

        List<Frame> before = saved.getActiveScene().getFrames();
        List<Frame> after = opened.getActiveScene().getFrames();
        assertEquals(3, after.size());
        for (int i = 0; i < 3; i++) {
            assertEquals(before.get(i).getId(), after.get(i).getId());
            assertArrayEquals(before.get(i).getImage(), after.get(i).getImage());
        }
        assertTrue(after.get(1).isBlank());
        assertNotNull(ProjectFile.loadPreview(file));
    }

    @Test
    public void aFailedSaveLeavesTheOldFileAlone() throws IOException {
        Path file = folder.resolve("test.scenory");
        ProjectFile.save(createProject(), file);
        byte[] good = Files.readAllBytes(file);

        Project broken = createProject();
        broken.getActiveScene().getFrames().get(0).setImage(new byte[] {1, 2, 3});
        assertThrows(IOException.class, () -> ProjectFile.save(broken, file));

        assertArrayEquals(good, Files.readAllBytes(file));
        try (var files = Files.list(folder)) {
            assertEquals(1, files.count()); // no temporary file left behind
        }
    }

    @Test
    public void filesThatAreNotProjectsAreExplained() throws IOException {
        Path text = Files.writeString(folder.resolve("text.scenory"), "hello");
        assertEquals("This isn't a Scenory project.", message(text));
        assertEquals("This isn't a Scenory project.", message(zipWith("{\"format\":\"other\"}")));
        assertEquals("This project file is damaged.", message(zipWith("{ not json")));
        assertEquals("This project file is damaged.",
                message(zipWith("{\"format\":\"scenory\",\"version\":1,\"width\":-5,\"height\":99999999}")));
        assertEquals("This project was made with a newer version of Scenory.",
                message(zipWith("{\"format\":\"scenory\",\"version\":99}")));
        assertEquals("This project file is damaged: a frame is missing.",
                message(zipWith("{\"format\":\"scenory\",\"version\":1,\"width\":64,\"height\":36,"
                        + "\"scenes\":[{\"frames\":[{\"id\":\"a\",\"image\":\"frames/0001.png\"}]}]}")));
        assertNull(ProjectFile.loadPreview(text));
    }

    @Test
    public void aProjectAlwaysHasAFrameToDrawOn() throws IOException {
        Project project = ProjectFile.load(
                zipWith("{\"format\":\"scenory\",\"version\":1,\"width\":64,\"height\":36}"));
        assertEquals(1, project.getActiveScene().getFrames().size());
    }

    @Test
    public void recentProjectsAreNewestFirstWithoutMissingFiles() throws IOException {
        RecentProjects recent = new RecentProjects(folder.resolve("settings").resolve("recent.json"));
        assertEquals(List.of(), recent.list());

        Path one = Files.writeString(folder.resolve("one.scenory"), "");
        Path two = Files.writeString(folder.resolve("two.scenory"), "");
        recent.add(one, "One");
        recent.add(two, "Two");
        recent.add(one, "One again");
        assertEquals(List.of("One again", "Two"), recent.list().stream().map(RecentProjects.Entry::name).toList());

        Files.delete(two);
        assertEquals(List.of("One again"), recent.list().stream().map(RecentProjects.Entry::name).toList());
    }
}
