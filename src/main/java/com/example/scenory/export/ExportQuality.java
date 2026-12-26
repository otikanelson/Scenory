package com.example.scenory.export;

/** How much detail an MP4 keeps, against how large it gets. */
public enum ExportQuality {
    BEST("Best", 18),
    GOOD("Good", 24),
    SMALL("Small file", 30);

    private final String displayName;
    private final int quantizer;

    ExportQuality(String displayName, int quantizer) {
        this.displayName = displayName;
        this.quantizer = quantizer;
    }

    /** The encoder's own scale, where lower means more detail. */
    int getQuantizer() {
        return quantizer;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
