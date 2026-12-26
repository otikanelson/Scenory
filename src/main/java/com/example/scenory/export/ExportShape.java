package com.example.scenory.export;

import com.example.scenory.model.Project;

/** The shape of the exported picture. A drawing of another shape is centred on more paper, never cut off. */
public enum ExportShape {
    ORIGINAL("As drawn", 0, 0),
    VERTICAL("Vertical", 9, 16),
    SQUARE("Square", 1, 1),
    WIDESCREEN("Wide", 16, 9);

    /** Width and height in pixels. Both are always even, because video needs that. */
    public record Size(int width, int height) {
        @Override
        public String toString() {
            return width + " x " + height;
        }
    }

    private final String displayName;
    private final int across;
    private final int down;

    ExportShape(String displayName, int across, int down) {
        this.displayName = displayName;
        this.across = across;
        this.down = down;
    }

    /** The picture's size when its shorter side has about {@code shorter} pixels. */
    public Size size(Project project, int shorter) {
        double w = this == ORIGINAL ? project.getWidth() : across;
        double h = this == ORIGINAL ? project.getHeight() : down;
        double scale = shorter / Math.min(w, h);
        return new Size(even(w * scale), even(h * scale));
    }

    /** How large the drawing becomes in that picture: 1 is as drawn, more is enlarged. */
    public double scale(Project project, int shorter) {
        Size size = size(project, shorter);
        return Math.min((double) size.width() / project.getWidth(), (double) size.height() / project.getHeight());
    }

    private static int even(double value) {
        return Math.max(2, (int) Math.round(value / 2) * 2);
    }

    /** The length of the project's shorter side. */
    public static int naturalSize(Project project) {
        return Math.min(project.getWidth(), project.getHeight());
    }

    /** The named shape that the project already has, or {@link #ORIGINAL} if it is none of them. */
    public static ExportShape of(Project project) {
        for (ExportShape shape : new ExportShape[] {VERTICAL, SQUARE, WIDESCREEN}) {
            if (project.getWidth() * shape.down == project.getHeight() * shape.across) {
                return shape;
            }
        }
        return ORIGINAL;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
