package com.example.scenory.persistence;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;
import com.example.scenory.model.Scene;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Saves and opens .scenory files.
 *
 * A .scenory file is an ordinary zip:
 * <pre>
 *   project.json        name, picture size, speed, and the order of the frames
 *   preview.png         a small picture for the start screen
 *   frames/0001.png     one transparent PNG for each frame that has a drawing
 * </pre>
 */
public final class ProjectFile {

    public static final String EXTENSION = ".scenory";

    private static final String FORMAT = "scenory";
    private static final int VERSION = 1;
    private static final String PROJECT_ENTRY = "project.json";
    private static final String PREVIEW_ENTRY = "preview.png";
    private static final int PREVIEW_WIDTH = 440;
    private static final int PREVIEW_HEIGHT = 200;
    private static final int MAX_FRAMES = 20_000;
    private static final long MAX_ENTRY_BYTES = 128L * 1024 * 1024;

    private static final ObjectMapper JSON = new ObjectMapper();

    private ProjectFile() { }

    /** Saves the project. If anything goes wrong, a file that was already there is left as it was. */
    public static void save(Project project, Path file) throws IOException {
        Path target = file.toAbsolutePath();
        LocalDateTime now = LocalDateTime.now();
        Path temporary = Files.createTempFile(target.getParent(), ".scenory-", ".tmp");
        try {
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(temporary));
                 ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
                write(project, now, zip);
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
        project.setModifiedDate(now);
        project.setFile(target);
    }

    private static void write(Project project, LocalDateTime modified, ZipOutputStream zip) throws IOException {
        ObjectNode root = JSON.createObjectNode();
        root.put("format", FORMAT);
        root.put("version", VERSION);
        root.put("name", project.getName());
        root.put("width", project.getWidth());
        root.put("height", project.getHeight());
        root.put("fps", project.getFps());
        root.put("background", project.getBackgroundColor());
        root.put("created", project.getCreatedDate().toString());
        root.put("modified", modified.toString());

        zip.setLevel(1); // PNGs are already compressed
        int number = 0;
        ArrayNode scenes = root.putArray("scenes");
        for (Scene scene : project.getScenes()) {
            ObjectNode sceneNode = scenes.addObject();
            sceneNode.put("id", scene.getId());
            sceneNode.put("name", scene.getName());
            ArrayNode frames = sceneNode.putArray("frames");
            for (Frame frame : scene.getFrames()) {
                number++;
                ObjectNode frameNode = frames.addObject();
                frameNode.put("id", frame.getId());
                if (!frame.isBlank()) {
                    String entry = String.format("frames/%04d.png", number);
                    frameNode.put("image", entry);
                    writeEntry(zip, entry, frame.getImage());
                }
            }
        }

        writeEntry(zip, PREVIEW_ENTRY, createPreview(project));
        writeEntry(zip, PROJECT_ENTRY, JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(root));
    }

    private static byte[] createPreview(Project project) throws IOException {
        // The first frame somebody drew on says more than a blank first frame.
        Frame shown = project.getActiveScene().getFrames().stream()
                .filter(frame -> !frame.isBlank())
                .findFirst()
                .orElse(project.getActiveScene().getFrames().get(0));
        double scale = Math.min((double) PREVIEW_WIDTH / project.getWidth(),
                (double) PREVIEW_HEIGHT / project.getHeight());
        int width = Math.max(1, (int) Math.round(project.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(project.getHeight() * scale));
        return Pictures.toPng(Pictures.render(project, shown, width, height));
    }

    private static void writeEntry(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    /** Opens a project. The message of any exception is written for the user to read. */
    public static Project load(Path file) throws IOException {
        try (ZipFile zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8)) {
            JsonNode root;
            try {
                root = JSON.readTree(readEntry(zip, PROJECT_ENTRY));
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new IOException("This project file is damaged.", e);
            }
            if (!FORMAT.equals(root.path("format").asText())) {
                throw new IOException("This isn't a Scenory project.");
            }
            if (root.path("version").asInt() > VERSION) {
                throw new IOException("This project was made with a newer version of Scenory.");
            }
            Project project = read(root, zip);
            project.setFile(file.toAbsolutePath());
            return project;
        } catch (ZipException e) {
            throw new IOException("This isn't a Scenory project.", e);
        } catch (IllegalArgumentException | DateTimeParseException e) {
            throw new IOException("This project file is damaged.", e);
        }
    }

    private static Project read(JsonNode root, ZipFile zip) throws IOException {
        Project project = new Project(root.path("name").asText("Untitled"),
                root.path("width").asInt(), root.path("height").asInt());
        project.setFps(root.path("fps").asInt(Project.DEFAULT_FPS));
        project.setBackgroundColor(root.path("background").asText("#FFFFFF"));
        if (root.hasNonNull("created")) {
            project.setCreatedDate(LocalDateTime.parse(root.get("created").asText()));
        }
        if (root.hasNonNull("modified")) {
            project.setModifiedDate(LocalDateTime.parse(root.get("modified").asText()));
        }

        int count = 0;
        for (JsonNode sceneNode : root.path("scenes")) {
            Scene scene = new Scene(sceneNode.path("id").asText(), sceneNode.path("name").asText("Scene"));
            for (JsonNode frameNode : sceneNode.path("frames")) {
                if (++count > MAX_FRAMES) {
                    throw new IOException("This project has too many frames to open.");
                }
                byte[] image = frameNode.hasNonNull("image")
                        ? readEntry(zip, frameNode.get("image").asText()) : null;
                scene.getFrames().add(new Frame(frameNode.path("id").asText(), image));
            }
            project.getScenes().add(scene);
        }
        if (project.getScenes().isEmpty()) {
            project.getScenes().add(new Scene("Scene 1"));
        }
        if (project.getActiveScene().getFrames().isEmpty()) {
            project.getActiveScene().getFrames().add(new Frame());
        }
        return project;
    }

    private static byte[] readEntry(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) {
            throw new IOException(PROJECT_ENTRY.equals(name)
                    ? "This isn't a Scenory project." : "This project file is damaged: a frame is missing.");
        }
        try (InputStream in = zip.getInputStream(entry)) {
            byte[] content = in.readNBytes((int) MAX_ENTRY_BYTES + 1);
            if (content.length > MAX_ENTRY_BYTES) {
                throw new IOException("This project file is damaged.");
            }
            return content;
        }
    }

    /** The preview picture's PNG bytes, or null if the file has none or can't be read. */
    public static byte[] loadPreview(Path file) {
        try (ZipFile zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8)) {
            return zip.getEntry(PREVIEW_ENTRY) == null ? null : readEntry(zip, PREVIEW_ENTRY);
        } catch (IOException e) {
            return null;
        }
    }

}
