package com.example.scenory.model;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** An animation: its picture size, its speed, and its frames. */
public class Project {

    public static final int MIN_FPS = 1;
    public static final int MAX_FPS = 60;
    /** Hand-drawn animation usually runs at 12 drawings a second. */
    public static final int DEFAULT_FPS = 12;
    public static final int MIN_SIZE = 16;
    public static final int MAX_SIZE = 4096;

    private String name;
    private final int width;
    private final int height;
    private int fps = DEFAULT_FPS;
    private String backgroundColor = "#FFFFFF";
    private LocalDateTime createdDate = LocalDateTime.now();
    private LocalDateTime modifiedDate = LocalDateTime.now();
    private final List<Scene> scenes = new ArrayList<>();
    private Path file;

    public Project(String name, int width, int height) {
        if (width < MIN_SIZE || height < MIN_SIZE || width > MAX_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException("Unsupported picture size: " + width + " x " + height);
        }
        this.name = name;
        this.width = width;
        this.height = height;
    }

    /** A project ready to draw in: one scene holding one blank frame. */
    public static Project createNew(String name, int width, int height, int fps) {
        Project project = new Project(name, width, height);
        project.setFps(fps);
        Scene scene = new Scene("Scene 1");
        scene.getFrames().add(new Frame());
        project.getScenes().add(scene);
        return project;
    }

    /** The scene being edited. */
    public Scene getActiveScene() {
        return scenes.get(0);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** Drawings shown each second. */
    public int getFps() {
        return fps;
    }

    public void setFps(int fps) {
        this.fps = Math.max(MIN_FPS, Math.min(MAX_FPS, fps));
    }

    /** Paper colour as #RRGGBB. */
    public String getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(String backgroundColor) {
        if (!backgroundColor.matches("#[0-9A-Fa-f]{6}")) {
            throw new IllegalArgumentException("Not a colour: " + backgroundColor);
        }
        this.backgroundColor = backgroundColor;
    }

    /** Paper colour as an opaque 0xAARRGGBB number. */
    public int getBackgroundArgb() {
        return 0xFF000000 | Integer.parseInt(backgroundColor.substring(1), 16);
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public LocalDateTime getModifiedDate() {
        return modifiedDate;
    }

    public void setModifiedDate(LocalDateTime modifiedDate) {
        this.modifiedDate = modifiedDate;
    }

    public List<Scene> getScenes() {
        return scenes;
    }

    /** Where the project was last saved, or null if it never was. */
    public Path getFile() {
        return file;
    }

    public void setFile(Path file) {
        this.file = file;
    }

    @Override
    public String toString() {
        return name;
    }
}
