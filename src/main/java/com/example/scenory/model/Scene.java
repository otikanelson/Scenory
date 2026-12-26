package com.example.scenory.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** An ordered list of frames. A project currently has one scene. */
public class Scene {

    private final String id;
    private String name;
    private final List<Frame> frames = new ArrayList<>();

    public Scene(String name) {
        this(UUID.randomUUID().toString(), name);
    }

    public Scene(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Frame> getFrames() {
        return frames;
    }
}
