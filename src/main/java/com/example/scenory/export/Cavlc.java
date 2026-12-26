package com.example.scenory.export;

/**
 * Writes blocks of coefficients the way baseline H.264 requires (CAVLC).
 * The numbers are the code tables of the H.264 standard, section 9.2:
 * for every code, its length in bits and its value.
 */
final class Cavlc {

    private Cavlc() { }

    // Indexed by [table][4 * totalCoefficients + trailingOnes].
    private static final int[][] COEFF_TOKEN_LENGTH = {
        {
            1, 0, 0, 0,
            6, 2, 0, 0,       8, 6, 3, 0,       9, 8, 7, 5,       10, 9, 8, 6,
            11, 10, 9, 7,     13, 11, 10, 8,    13, 13, 11, 9,    13, 13, 13, 10,
            14, 14, 13, 11,   14, 14, 14, 13,   15, 15, 14, 14,   15, 15, 15, 14,
            16, 15, 15, 15,   16, 16, 16, 15,   16, 16, 16, 16,   16, 16, 16, 16,
        }, {
            2, 0, 0, 0,
            6, 2, 0, 0,       6, 5, 3, 0,       7, 6, 6, 4,       8, 6, 6, 4,
            8, 7, 7, 5,       9, 8, 8, 6,       11, 9, 9, 6,      11, 11, 11, 7,
            12, 11, 11, 9,    12, 12, 12, 11,   12, 12, 12, 11,   13, 13, 13, 12,
            13, 13, 13, 13,   13, 14, 13, 13,   14, 14, 14, 13,   14, 14, 14, 14,
        }, {
            4, 0, 0, 0,
            6, 4, 0, 0,       6, 5, 4, 0,       6, 5, 5, 4,       7, 5, 5, 4,
            7, 5, 5, 4,       7, 6, 6, 4,       7, 6, 6, 4,       8, 7, 7, 5,
            8, 8, 7, 6,       9, 8, 8, 7,       9, 9, 8, 8,       9, 9, 9, 8,
            10, 9, 9, 9,      10, 10, 10, 10,   10, 10, 10, 10,   10, 10, 10, 10,
        }, {
            6, 0, 0, 0,
            6, 6, 0, 0,       6, 6, 6, 0,       6, 6, 6, 6,       6, 6, 6, 6,
            6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,
            6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,
            6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,       6, 6, 6, 6,
        }
    };
    private static final int[][] COEFF_TOKEN_BITS = {
        {
            1, 0, 0, 0,
            5, 1, 0, 0,       7, 4, 1, 0,       7, 6, 5, 3,       7, 6, 5, 3,
            7, 6, 5, 4,       15, 6, 5, 4,      11, 14, 5, 4,     8, 10, 13, 4,
            15, 14, 9, 4,     11, 10, 13, 12,   15, 14, 9, 12,    11, 10, 13, 8,
            15, 1, 9, 12,     11, 14, 13, 8,    7, 10, 9, 12,     4, 6, 5, 8,
        }, {
            3, 0, 0, 0,
            11, 2, 0, 0,      7, 7, 3, 0,       7, 10, 9, 5,      7, 6, 5, 4,
            4, 6, 5, 6,       7, 6, 5, 8,       15, 6, 5, 4,      11, 14, 13, 4,
            15, 10, 9, 4,     11, 14, 13, 12,   8, 10, 9, 8,      15, 14, 13, 12,
            11, 10, 9, 12,    7, 11, 6, 8,      9, 8, 10, 1,      7, 6, 5, 4,
        }, {
            15, 0, 0, 0,
            15, 14, 0, 0,     11, 15, 13, 0,    8, 12, 14, 12,    15, 10, 11, 11,
            11, 8, 9, 10,     9, 14, 13, 9,     8, 10, 9, 8,      15, 14, 13, 13,
            11, 14, 10, 12,   15, 10, 13, 12,   11, 14, 9, 12,    8, 10, 13, 8,
            13, 7, 9, 12,     9, 12, 11, 10,    5, 8, 7, 6,       1, 4, 3, 2,
        }, {
            3, 0, 0, 0,
            0, 1, 0, 0,       4, 5, 6, 0,       8, 9, 10, 11,     12, 13, 14, 15,
            16, 17, 18, 19,   20, 21, 22, 23,   24, 25, 26, 27,   28, 29, 30, 31,
            32, 33, 34, 35,   36, 37, 38, 39,   40, 41, 42, 43,   44, 45, 46, 47,
            48, 49, 50, 51,   52, 53, 54, 55,   56, 57, 58, 59,   60, 61, 62, 63,
        }
    };
    private static final int[] CHROMA_DC_TOKEN_LENGTH = {
        2, 0, 0, 0,   6, 1, 0, 0,   6, 6, 3, 0,   6, 7, 7, 6,   6, 8, 8, 7,
    };
    private static final int[] CHROMA_DC_TOKEN_BITS = {
        1, 0, 0, 0,   7, 1, 0, 0,   4, 6, 1, 0,   3, 3, 2, 5,   2, 3, 2, 0,
    };

    // Indexed by [totalCoefficients - 1][totalZeros].
    private static final int[][] TOTAL_ZEROS_LENGTH = {
        {1, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 9},
        {3, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 6, 6, 6, 6},
        {4, 3, 3, 3, 4, 4, 3, 3, 4, 5, 5, 6, 5, 6},
        {5, 3, 4, 4, 3, 3, 3, 4, 3, 4, 5, 5, 5},
        {4, 4, 4, 3, 3, 3, 3, 3, 4, 5, 4, 5},
        {6, 5, 3, 3, 3, 3, 3, 3, 4, 3, 6},
        {6, 5, 3, 3, 3, 2, 3, 4, 3, 6},
        {6, 4, 5, 3, 2, 2, 3, 3, 6},
        {6, 6, 4, 2, 2, 3, 2, 5},
        {5, 5, 3, 2, 2, 2, 4},
        {4, 4, 3, 3, 1, 3},
        {4, 4, 2, 1, 3},
        {3, 3, 1, 2},
        {2, 2, 1},
        {1, 1},
    };
    private static final int[][] TOTAL_ZEROS_BITS = {
        {1, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 3, 2, 1},
        {7, 6, 5, 4, 3, 5, 4, 3, 2, 3, 2, 3, 2, 1, 0},
        {5, 7, 6, 5, 4, 3, 4, 3, 2, 3, 2, 1, 1, 0},
        {3, 7, 5, 4, 6, 5, 4, 3, 3, 2, 2, 1, 0},
        {5, 4, 3, 7, 6, 5, 4, 3, 2, 1, 1, 0},
        {1, 1, 7, 6, 5, 4, 3, 2, 1, 1, 0},
        {1, 1, 5, 4, 3, 3, 2, 1, 1, 0},
        {1, 1, 1, 3, 3, 2, 2, 1, 0},
        {1, 0, 1, 3, 2, 1, 1, 1},
        {1, 0, 1, 3, 2, 1, 1},
        {0, 1, 1, 2, 1, 3},
        {0, 1, 1, 1, 1},
        {0, 1, 1, 1},
        {0, 1, 1},
        {0, 1},
    };
    private static final int[][] CHROMA_DC_ZEROS_LENGTH = {{1, 2, 3, 3}, {1, 2, 2}, {1, 1}};
    private static final int[][] CHROMA_DC_ZEROS_BITS = {{1, 1, 1, 0}, {1, 1, 0}, {1, 0}};

    // Indexed by [min(zerosLeft, 7) - 1][run].
    private static final int[][] RUN_LENGTH = {
        {1, 1}, {1, 2, 2}, {2, 2, 2, 2}, {2, 2, 2, 3, 3}, {2, 2, 3, 3, 3, 3}, {2, 3, 3, 3, 3, 3, 3},
        {3, 3, 3, 3, 3, 3, 3, 4, 5, 6, 7, 8, 9, 10, 11},
    };
    private static final int[][] RUN_BITS = {
        {1, 0}, {1, 1, 0}, {3, 2, 1, 0}, {3, 2, 1, 1, 0}, {3, 2, 3, 2, 1, 0}, {3, 0, 1, 3, 2, 5, 4},
        {7, 6, 5, 4, 3, 2, 1, 1, 1, 1, 1, 1, 1, 1, 1},
    };

    /**
     * Writes one block and returns how many of its coefficients aren't zero.
     *
     * @param levels  the coefficients, lowest frequency first
     * @param offset  where the block starts in {@code levels}
     * @param max     how many coefficients the block has: 16, 15, or 4 for chroma DC
     * @param context the average count of the neighbouring blocks, or -1 for chroma DC
     */
    static int write(BitWriter out, int[] levels, int offset, int max, int context) {
        int total = 0;
        int last = -1;
        for (int i = 0; i < max; i++) {
            if (levels[offset + i] != 0) {
                total++;
                last = i;
            }
        }

        // Up to three final coefficients of 1 or -1 are written with a sign bit only.
        int ones = 0;
        for (int i = last; i >= 0 && ones < 3; i--) {
            int level = levels[offset + i];
            if (level == 1 || level == -1) {
                ones++;
            } else if (level != 0) {
                break;
            }
        }

        int token = 4 * total + ones;
        if (context < 0) {
            out.bits(CHROMA_DC_TOKEN_BITS[token], CHROMA_DC_TOKEN_LENGTH[token]);
        } else {
            int table = context < 2 ? 0 : context < 4 ? 1 : context < 8 ? 2 : 3;
            out.bits(COEFF_TOKEN_BITS[table][token], COEFF_TOKEN_LENGTH[table][token]);
        }
        if (total == 0) {
            return 0;
        }

        writeLevels(out, levels, offset, last, total, ones);

        int zeros = last + 1 - total;
        if (total < max) {
            int[][] lengths = context < 0 ? CHROMA_DC_ZEROS_LENGTH : TOTAL_ZEROS_LENGTH;
            int[][] bits = context < 0 ? CHROMA_DC_ZEROS_BITS : TOTAL_ZEROS_BITS;
            out.bits(bits[total - 1][zeros], lengths[total - 1][zeros]);
        }

        // Then how many zeros come before each coefficient, last one first.
        int position = last;
        for (int remaining = total; remaining > 1 && zeros > 0; remaining--) {
            int previous = position - 1;
            while (levels[offset + previous] == 0) {
                previous--;
            }
            int run = position - previous - 1;
            int table = Math.min(zeros, 7) - 1;
            out.bits(RUN_BITS[table][run], RUN_LENGTH[table][run]);
            zeros -= run;
            position = previous;
        }
        return total;
    }

    private static void writeLevels(BitWriter out, int[] levels, int offset, int last, int total, int ones) {
        int suffixLength = total > 10 && ones < 3 ? 1 : 0;
        int written = 0;
        for (int i = last; written < total; i--) {
            int level = levels[offset + i];
            if (level == 0) {
                continue;
            }
            if (written < ones) {
                out.bits(level < 0 ? 1 : 0, 1);
                written++;
                continue;
            }

            int code = level > 0 ? 2 * level - 2 : -2 * level - 1;
            if (written == ones && ones < 3) {
                code -= 2; // it can't be 1 or -1, or it would have been counted among the ones
            }
            written++;

            if (suffixLength == 0 && code < 14) {
                out.bits(1, code + 1);
            } else if (suffixLength == 0 && code < 30) {
                out.bits(1, 15);
                out.bits(code - 14, 4);
            } else if (suffixLength > 0 && code < 15 << suffixLength) {
                out.bits(1, (code >> suffixLength) + 1);
                out.bits(code & (1 << suffixLength) - 1, suffixLength);
            } else {
                int escape = code - (suffixLength == 0 ? 30 : 15 << suffixLength);
                if (escape >= 1 << 12) {
                    throw new IllegalStateException("Coefficient too large for this quality setting: " + level);
                }
                out.bits(1, 16);
                out.bits(escape, 12);
            }

            if (suffixLength == 0) {
                suffixLength = 1;
            }
            if (Math.abs(level) > 3 << suffixLength - 1 && suffixLength < 6) {
                suffixLength++;
            }
        }
    }
}
