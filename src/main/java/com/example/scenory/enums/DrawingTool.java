package com.example.scenory.enums;

/** The tools a frame can be drawn with. */
public enum DrawingTool {
    PENCIL("Pencil", 6),
    ERASER("Eraser", 40),
    LINE("Line", 6),
    RECTANGLE("Rectangle", 6),
    CIRCLE("Circle", 6);

    private final String displayName;
    private final double defaultSize;

    DrawingTool(String displayName, double defaultSize) {
        this.displayName = displayName;
        this.defaultSize = defaultSize;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Each tool remembers its own size; this is where it starts. */
    public double getDefaultSize() {
        return defaultSize;
    }

    /** Shapes are dragged from one corner to the other instead of drawn freehand. */
    public boolean isShape() {
        return this == LINE || this == RECTANGLE || this == CIRCLE;
    }
}
