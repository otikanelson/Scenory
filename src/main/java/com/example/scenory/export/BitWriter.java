package com.example.scenory.export;

import java.util.Arrays;

/** Writes single bits, and the variable-length numbers H.264 headers are made of. */
final class BitWriter {

    private byte[] bytes = new byte[1 << 16];
    private int length;
    private int current;
    private int free = 8;

    void bits(int value, int count) {
        for (int i = count - 1; i >= 0; i--) {
            current = current << 1 | (value >>> i & 1);
            if (--free == 0) {
                append(current);
                current = 0;
                free = 8;
            }
        }
    }

    /** Unsigned Exp-Golomb: small numbers take few bits. */
    void ue(int value) {
        int coded = value + 1;
        int size = 32 - Integer.numberOfLeadingZeros(coded);
        bits(0, size - 1);
        bits(coded, size);
    }

    /** Signed Exp-Golomb. */
    void se(int value) {
        ue(value > 0 ? 2 * value - 1 : -2 * value);
    }

    /** Ends the data with a 1 and enough zeros to fill the last byte. */
    void trailingBits() {
        bits(1, 1);
        while (free != 8) {
            bits(0, 1);
        }
    }

    private void append(int value) {
        if (length == bytes.length) {
            bytes = Arrays.copyOf(bytes, length * 2);
        }
        bytes[length++] = (byte) value;
    }

    byte[] toByteArray() {
        return Arrays.copyOf(bytes, length);
    }
}
