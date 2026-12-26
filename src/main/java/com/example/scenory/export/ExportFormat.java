package com.example.scenory.export;

/** What an animation can be exported as. */
public enum ExportFormat {
    MP4("MP4 video", ".mp4"),
    GIF("GIF", ".gif"),
    PNG_SEQUENCE("PNG images", "");

    private final String displayName;
    private final String extension;

    ExportFormat(String displayName, String extension) {
        this.displayName = displayName;
        this.extension = extension;
    }

    public String getExtension() {
        return extension;
    }

    public boolean isFolder() {
        return this == PNG_SEQUENCE;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
