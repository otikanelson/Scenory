package com.example.scenory.model;

import java.util.UUID;

/**
 * One drawing in the animation.
 *
 * The drawing is kept as a transparent PNG at the project's full size, so a long
 * animation takes little memory. A frame nobody has drawn on has no image.
 */
public class Frame {

    private final String id;
    private byte[] image;

    public Frame() {
        this(UUID.randomUUID().toString(), null);
    }

    public Frame(String id, byte[] image) {
        this.id = id;
        this.image = image;
    }

    public String getId() {
        return id;
    }

    /** The drawing as PNG bytes, or null when the frame is blank. */
    public byte[] getImage() {
        return image;
    }

    public void setImage(byte[] image) {
        this.image = image;
    }

    public boolean isBlank() {
        return image == null;
    }

    /** A new frame with the same drawing. PNG bytes are never edited in place, so sharing them is safe. */
    public Frame duplicate() {
        return new Frame(UUID.randomUUID().toString(), image);
    }
}
