package com.example.scenory.export;

import java.util.List;

import com.example.scenory.model.Project;

/** Where people send their animations, and the settings that suit each place. */
public enum ExportDestination {
    TIKTOK("TikTok, Reels", "Vertical video", ExportFormat.MP4, ExportShape.VERTICAL, ExportQuality.BEST),
    YOUTUBE("YouTube", "Widescreen video", ExportFormat.MP4, ExportShape.WIDESCREEN, ExportQuality.BEST),
    WHATSAPP("WhatsApp", "Smaller video file", ExportFormat.MP4, ExportShape.ORIGINAL, ExportQuality.SMALL),
    GIF("GIF", "Loops by itself", ExportFormat.GIF, ExportShape.ORIGINAL, ExportQuality.BEST),
    EDITOR("Video editor", "Separate pictures", ExportFormat.PNG_SEQUENCE, ExportShape.ORIGINAL, ExportQuality.BEST);

    /** Phones show nothing larger in a chat, and it keeps the files small. */
    private static final int CHAT_SIZE = 720;
    private static final int GIF_SIZE = 480;
    /** Rounding to whole pixels doesn't count as enlarging. */
    private static final double NOT_ENLARGED = 1.01;

    private final String displayName;
    private final String description;
    private final ExportFormat format;
    private final ExportShape shape;
    private final ExportQuality quality;

    ExportDestination(String displayName, String description, ExportFormat format,
                      ExportShape shape, ExportQuality quality) {
        this.displayName = displayName;
        this.description = description;
        this.format = format;
        this.shape = shape;
        this.quality = quality;
    }

    public String getDescription() {
        return description;
    }

    public ExportFormat getFormat() {
        return format;
    }

    public ExportShape getShape() {
        return shape;
    }

    public ExportQuality getQuality() {
        return quality;
    }

    /**
     * The best of the sizes on offer: the largest that suits the place without enlarging
     * the drawing, which would only make it softer.
     *
     * @param sizes lengths of the picture's shorter side, smallest first
     */
    public int suggestSize(Project project, List<Integer> sizes) {
        int limit = switch (this) {
            case WHATSAPP -> CHAT_SIZE;
            case GIF -> GIF_SIZE;
            default -> Integer.MAX_VALUE;
        };
        int best = sizes.get(0);
        for (int size : sizes) {
            if (size <= limit && shape.scale(project, size) <= NOT_ENLARGED) {
                best = size;
            }
        }
        return best;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
