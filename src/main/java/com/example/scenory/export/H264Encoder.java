package com.example.scenory.export;

import java.util.Arrays;

/**
 * A small H.264 video encoder, made for drawings.
 *
 * It uses only the simplest parts of the standard (Constrained Baseline profile), which
 * is what phones, browsers and social apps all play. The picture is coded in squares of
 * 16 x 16 pixels. A square that hasn't changed since the previous frame costs almost
 * nothing; a square that has changed is predicted from its neighbours above and to the
 * left, and the difference is transformed, rounded and written.
 *
 * Having it here means exporting needs no other program and no extra library.
 */
final class H264Encoder {

    /** One encoded picture. Each part of {@code data} starts with its length, as MP4 files expect. */
    record Picture(byte[] data, boolean keyFrame) { }

    private static final int[] ZIGZAG = {0, 1, 4, 8, 5, 2, 3, 6, 9, 12, 13, 10, 7, 11, 14, 15};

    // Rounding steps for coefficient positions (0,0), (1,1) and the rest, for each quality step modulo 6.
    private static final int[][] FORWARD = {
        {13107, 5243, 8066}, {11916, 4660, 7490}, {10082, 4194, 6554},
        {9362, 3647, 5825}, {8192, 3355, 5243}, {7282, 2893, 4559},
    };
    private static final int[][] INVERSE = {
        {10, 16, 13}, {11, 18, 14}, {13, 20, 16}, {14, 23, 18}, {16, 25, 20}, {18, 29, 23},
    };
    private static final int[] CHROMA_QP = {
        29, 30, 31, 32, 32, 33, 34, 34, 35, 35, 36, 36, 37, 37, 37, 38, 38, 38, 39, 39, 39, 39,
    };

    private static final int VERTICAL = 0;
    private static final int HORIZONTAL = 1;
    private static final int AVERAGE = 2;
    /** The same three predictions have different numbers for colour. */
    private static final int[] CHROMA_MODE = {2, 1, 0};

    private final int width;
    private final int height;
    private final int fps;
    private final int columns;
    private final int rows;
    private final int qp;
    private final int chromaQp;
    private final int keyFrameInterval;

    /** Brightness and the two colour planes: this frame, the previous one, and what the viewer's player will show. */
    private byte[][] source;
    private byte[][] previous;
    private final byte[][] shown;
    private final int[] strides;

    /** How many coefficients each 4 x 4 block had, which decides the code table its neighbours use. */
    private final byte[][] counts;

    private int frameNumber;
    private int keyFrameCount;

    // Scratch space, reused for every square.
    private final int[] predicted = new int[256];
    private final int[] candidate = new int[256];
    private final int[][] lumaBlocks = new int[16][16];
    private final int[][] chromaBlocks = new int[8][16];
    private final int[] lumaDc = new int[16];
    private final int[] chromaDc = new int[8];
    private final int[] scan = new int[16];

    /**
     * @param qp quality from 12 (nearly perfect, large) to 40 (rough, small)
     */
    H264Encoder(int width, int height, int fps, int qp) {
        if ((width & 1) != 0 || (height & 1) != 0) {
            throw new IllegalArgumentException("Video needs an even width and height");
        }
        if (qp < 12 || qp > 40) {
            throw new IllegalArgumentException("Quality out of range: " + qp);
        }
        this.width = width;
        this.height = height;
        this.fps = fps;
        this.qp = qp;
        this.chromaQp = qp < 30 ? qp : CHROMA_QP[qp - 30];
        this.columns = (width + 15) / 16;
        this.rows = (height + 15) / 16;
        this.keyFrameInterval = fps * 2;
        this.strides = new int[] {columns * 16, columns * 8, columns * 8};
        this.source = createPlanes();
        this.previous = createPlanes();
        this.shown = createPlanes();
        this.counts = new byte[][] {
            new byte[columns * 4 * rows * 4], new byte[columns * 2 * rows * 2], new byte[columns * 2 * rows * 2],
        };
    }

    private byte[][] createPlanes() {
        int squares = columns * rows;
        return new byte[][] {new byte[squares * 256], new byte[squares * 64], new byte[squares * 64]};
    }

    // ---------------------------------------------------------------- headers

    /** Describes the video: size, speed and colours. */
    byte[] sequenceParameters() {
        BitWriter out = new BitWriter();
        out.bits(0x67, 8);
        out.bits(66, 8);          // Baseline profile
        out.bits(0b11000000, 8);  // ...the constrained kind
        out.bits(level(), 8);
        out.ue(0);
        out.ue(0);                // frame numbers count up to 16
        out.ue(2);                // pictures are shown in the order they are stored
        out.ue(1);                // each picture refers back to one other
        out.bits(0, 1);
        out.ue(columns - 1);
        out.ue(rows - 1);
        out.bits(1, 1);           // not interlaced
        out.bits(1, 1);
        int cropRight = (columns * 16 - width) / 2;
        int cropBottom = (rows * 16 - height) / 2;
        boolean crop = cropRight > 0 || cropBottom > 0;
        out.bits(crop ? 1 : 0, 1);
        if (crop) {
            out.ue(0);
            out.ue(cropRight);
            out.ue(0);
            out.ue(cropBottom);
        }
        out.bits(1, 1);           // extra information follows:
        out.bits(1, 1);
        out.bits(1, 8);           //   square pixels
        out.bits(0, 1);
        out.bits(1, 1);           //   HD colours (BT.709), limited range
        out.bits(5, 3);
        out.bits(0, 1);
        out.bits(1, 1);
        out.bits(1, 8);
        out.bits(1, 8);
        out.bits(1, 8);
        out.bits(0, 1);
        out.bits(1, 1);           //   a steady frame rate
        out.bits(0, 16);
        out.bits(1, 16);
        out.bits(0, 16);
        out.bits(fps * 2, 16);
        out.bits(1, 1);
        out.bits(0, 4);
        out.trailingBits();
        return escape(out.toByteArray());
    }

    byte[] pictureParameters() {
        BitWriter out = new BitWriter();
        out.bits(0x68, 8);
        out.ue(0);
        out.ue(0);
        out.bits(0, 2);
        out.ue(0);
        out.ue(0);
        out.ue(0);
        out.bits(0, 3);
        out.se(qp - 26);
        out.se(0);
        out.se(0);
        out.bits(1, 1);           // each picture says whether it wants edge smoothing (they don't)
        out.bits(0, 2);
        out.trailingBits();
        return escape(out.toByteArray());
    }

    /** The lowest H.264 level that allows this size and speed. */
    private int level() {
        int squares = columns * rows;
        long perSecond = (long) squares * fps;
        int[][] limits = {
            {30, 1620, 40500}, {31, 3600, 108000}, {32, 5120, 216000}, {40, 8192, 245760},
            {42, 8704, 522240}, {50, 22080, 589824}, {51, 36864, 983040}, {52, 36864, 2073600},
        };
        for (int[] limit : limits) {
            // No side may be longer than the square root of 8 x the size limit.
            double longest = Math.sqrt(8.0 * limit[1]);
            if (squares <= limit[1] && perSecond <= limit[2] && columns <= longest && rows <= longest) {
                return limit[0];
            }
        }
        return 52;
    }

    /** No run of bytes inside the data may look like the start of a new part, so a 3 is slipped in where one would. */
    private static byte[] escape(byte[] data) {
        byte[] out = new byte[data.length + data.length / 2 + 1];
        int length = 0;
        int zeros = 0;
        for (byte b : data) {
            if (zeros == 2 && (b & 0xFF) <= 3) {
                out[length++] = 3;
                zeros = 0;
            }
            out[length++] = b;
            zeros = b == 0 ? zeros + 1 : 0;
        }
        return Arrays.copyOf(out, length);
    }

    // ---------------------------------------------------------------- pictures

    /** Encodes the next picture, given as width x height pixels of 0xRRGGBB. */
    Picture encode(int[] rgb) {
        byte[][] swap = previous;
        previous = source;
        source = swap;
        convert(rgb);

        boolean keyFrame = frameNumber % keyFrameInterval == 0;
        int sinceKeyFrame = frameNumber % keyFrameInterval;
        frameNumber++;

        BitWriter out = new BitWriter();
        out.bits(keyFrame ? 0x65 : 0x61, 8);
        out.ue(0);
        out.ue(keyFrame ? 7 : 5);
        out.ue(0);
        out.bits(sinceKeyFrame & 15, 4);
        if (keyFrame) {
            out.ue(keyFrameCount++ & 1);
            out.bits(0, 2);
        } else {
            out.bits(0, 3);
        }
        out.se(0);
        out.ue(1);

        for (byte[] plane : counts) {
            Arrays.fill(plane, (byte) 0);
        }
        int skipped = 0;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (!keyFrame) {
                    if (isUnchanged(column, row)) {
                        skipped++;
                        continue;
                    }
                    out.ue(skipped);
                    skipped = 0;
                }
                encodeSquare(out, column, row, keyFrame ? 0 : 5);
            }
        }
        if (skipped > 0) {
            out.ue(skipped);
        }
        out.trailingBits();

        byte[] part = escape(out.toByteArray());
        byte[] data = new byte[part.length + 4];
        data[0] = (byte) (part.length >>> 24);
        data[1] = (byte) (part.length >>> 16);
        data[2] = (byte) (part.length >>> 8);
        data[3] = (byte) part.length;
        System.arraycopy(part, 0, data, 4, part.length);
        return new Picture(data, keyFrame);
    }

    /** Converts to brightness and half-size colour planes, stretching the edges to fill the last squares. */
    private void convert(int[] rgb) {
        int stride = strides[0];
        for (int y = 0; y < rows * 16; y++) {
            int from = Math.min(y, height - 1) * width;
            for (int x = 0; x < stride; x++) {
                int p = rgb[from + Math.min(x, width - 1)];
                int r = p >> 16 & 0xFF;
                int g = p >> 8 & 0xFF;
                int b = p & 0xFF;
                source[0][y * stride + x] = (byte) ((11966 * r + 40254 * g + 4064 * b + (16 << 16) + 32768) >> 16);
            }
        }
        int half = strides[1];
        for (int y = 0; y < rows * 8; y++) {
            int from = Math.min(y * 2, height - 2) * width;
            for (int x = 0; x < half; x++) {
                int i = from + Math.min(x * 2, width - 2);
                int r = 0;
                int g = 0;
                int b = 0;
                for (int p : new int[] {rgb[i], rgb[i + 1], rgb[i + width], rgb[i + width + 1]}) {
                    r += p >> 16 & 0xFF;
                    g += p >> 8 & 0xFF;
                    b += p & 0xFF;
                }
                source[1][y * half + x] = (byte) ((-6596 * r - 22189 * g + 28784 * b + (128 << 18) + 131072) >> 18);
                source[2][y * half + x] = (byte) ((28784 * r - 26145 * g - 2640 * b + (128 << 18) + 131072) >> 18);
            }
        }
    }

    private boolean isUnchanged(int column, int row) {
        for (int plane = 0; plane < 3; plane++) {
            int size = plane == 0 ? 16 : 8;
            int stride = strides[plane];
            for (int y = 0; y < size; y++) {
                int at = (row * size + y) * stride + column * size;
                if (Arrays.mismatch(source[plane], at, at + size, previous[plane], at, at + size) >= 0) {
                    return false;
                }
            }
        }
        return true;
    }

    private void encodeSquare(BitWriter out, int column, int row, int typeOffset) {
        // Brightness: predict, take the difference, transform it in sixteen 4 x 4 blocks.
        int lumaMode = choosePrediction(0, column, row);
        boolean lumaDetail = false;
        for (int i = 0; i < 16; i++) {
            transform(0, column, row, i & 3, i >> 2, 16, lumaBlocks[i]);
            lumaDc[i] = lumaBlocks[i][0];
            lumaDetail |= quantize(lumaBlocks[i], qp);
        }
        quantizeLumaDc();
        rebuildLuma(column, row, lumaDetail);

        // Colour, the same way at half size.
        int chromaMode = choosePrediction(1, column, row);
        boolean chromaDetail = false;
        boolean chromaAny = false;
        for (int plane = 0; plane < 2; plane++) {
            predict(plane + 1, column, row, chromaMode, predicted);
            for (int i = 0; i < 4; i++) {
                int[] block = chromaBlocks[plane * 4 + i];
                transform(plane + 1, column, row, i & 1, i >> 1, 8, block);
                chromaDc[plane * 4 + i] = block[0];
                chromaDetail |= quantize(block, chromaQp);
            }
            chromaAny |= quantizeChromaDc(plane * 4);
            rebuildChroma(plane, column, row);
        }
        int chromaCoding = chromaDetail ? 2 : chromaAny ? 1 : 0;

        out.ue(typeOffset + 1 + lumaMode + 4 * chromaCoding + (lumaDetail ? 12 : 0));
        out.ue(CHROMA_MODE[chromaMode]);
        out.se(0);

        int across = columns * 4;
        for (int i = 0; i < 16; i++) {
            scan[i] = lumaDc[ZIGZAG[i]];
        }
        Cavlc.write(out, scan, 0, 16, context(0, across, column * 4, row * 4));
        if (lumaDetail) {
            for (int i = 0; i < 16; i++) {
                // The standard's order: the four blocks of each quarter, then the next quarter.
                int x = (i & 1) + (i >> 1 & 2);
                int y = (i >> 1 & 1) + (i >> 2 & 2);
                writeDetail(out, lumaBlocks[y * 4 + x], 0, across, column * 4 + x, row * 4 + y);
            }
        }
        if (chromaCoding > 0) {
            Cavlc.write(out, chromaDc, 0, 4, -1);
            Cavlc.write(out, chromaDc, 4, 4, -1);
        }
        if (chromaCoding == 2) {
            for (int i = 0; i < 8; i++) {
                writeDetail(out, chromaBlocks[i], 1 + i / 4, columns * 2,
                        column * 2 + (i & 1), row * 2 + (i >> 1 & 1));
            }
        }
    }

    private void writeDetail(BitWriter out, int[] block, int plane, int across, int x, int y) {
        for (int i = 1; i < 16; i++) {
            scan[i - 1] = block[ZIGZAG[i]];
        }
        counts[plane][y * across + x] =
                (byte) Cavlc.write(out, scan, 0, 15, context(plane, across, x, y));
    }

    private int context(int plane, int across, int x, int y) {
        byte[] count = counts[plane];
        int at = y * across + x;
        if (x > 0 && y > 0) {
            return (count[at - 1] + count[at - across] + 1) >> 1;
        }
        return x > 0 ? count[at - 1] : y > 0 ? count[at - across] : 0;
    }

    // ---------------------------------------------------------------- prediction

    /** Tries the predictions that are possible here and leaves the closest in {@link #predicted}. */
    private int choosePrediction(int plane, int column, int row) {
        int best = AVERAGE;
        long bestDifference = Long.MAX_VALUE;
        for (int mode = AVERAGE; mode >= VERTICAL; mode--) {
            if (mode == VERTICAL && row == 0 || mode == HORIZONTAL && column == 0) {
                continue;
            }
            long difference = 0;
            for (int p = plane; p < (plane == 0 ? 1 : 3); p++) {
                predict(p, column, row, mode, candidate);
                difference += difference(p, column, row);
            }
            if (difference < bestDifference) {
                bestDifference = difference;
                best = mode;
                if (plane == 0) {
                    System.arraycopy(candidate, 0, predicted, 0, 256);
                }
            }
        }
        return best;
    }

    private long difference(int plane, int column, int row) {
        int size = plane == 0 ? 16 : 8;
        int stride = strides[plane];
        long sum = 0;
        for (int y = 0; y < size; y++) {
            int at = (row * size + y) * stride + column * size;
            for (int x = 0; x < size; x++) {
                sum += Math.abs((source[plane][at + x] & 0xFF) - candidate[y * size + x]);
            }
        }
        return sum;
    }

    private void predict(int plane, int column, int row, int mode, int[] into) {
        int size = plane == 0 ? 16 : 8;
        int stride = strides[plane];
        byte[] pixels = shown[plane];
        int corner = row * size * stride + column * size;
        if (mode == VERTICAL) {
            for (int i = 0; i < size * size; i++) {
                into[i] = pixels[corner - stride + i % size] & 0xFF;
            }
        } else if (mode == HORIZONTAL) {
            for (int i = 0; i < size * size; i++) {
                into[i] = pixels[corner + i / size * stride - 1] & 0xFF;
            }
        } else if (plane == 0) {
            Arrays.fill(into, 0, 256, average(pixels, corner, stride, 16, column > 0, row > 0));
        } else {
            for (int block = 0; block < 4; block++) {
                int bx = (block & 1) * 4;
                int by = (block >> 1) * 4;
                boolean left = column > 0;
                boolean above = row > 0;
                // The two outer corners look at one side only, when they can.
                if (block == 1 && above) {
                    left = false;
                } else if (block == 2 && left) {
                    above = false;
                }
                int value = chromaAverage(pixels, corner, stride, bx, by, left, above);
                for (int y = 0; y < 4; y++) {
                    Arrays.fill(into, (by + y) * 8 + bx, (by + y) * 8 + bx + 4, value);
                }
            }
        }
    }

    private static int average(byte[] pixels, int corner, int stride, int size, boolean left, boolean above) {
        int sum = 0;
        for (int i = 0; i < size; i++) {
            sum += left ? pixels[corner + i * stride - 1] & 0xFF : 0;
            sum += above ? pixels[corner - stride + i] & 0xFF : 0;
        }
        int count = (left ? size : 0) + (above ? size : 0);
        return count == 0 ? 128 : (sum + count / 2) / count;
    }

    private static int chromaAverage(byte[] pixels, int corner, int stride, int bx, int by,
                                     boolean left, boolean above) {
        int sum = 0;
        for (int i = 0; i < 4; i++) {
            sum += left ? pixels[corner + (by + i) * stride - 1] & 0xFF : 0;
            sum += above ? pixels[corner - stride + bx + i] & 0xFF : 0;
        }
        int count = (left ? 4 : 0) + (above ? 4 : 0);
        return count == 0 ? 128 : (sum + count / 2) / count;
    }

    // ---------------------------------------------------------------- transform and rounding

    /** The difference between the picture and its prediction, as 4 x 4 frequencies. */
    private void transform(int plane, int column, int row, int bx, int by, int size, int[] block) {
        int stride = strides[plane];
        int at = (row * size + by * 4) * stride + column * size + bx * 4;
        int p = by * 4 * size + bx * 4;
        for (int y = 0; y < 4; y++) {
            int a = (source[plane][at + y * stride] & 0xFF) - predicted[p + y * size];
            int b = (source[plane][at + y * stride + 1] & 0xFF) - predicted[p + y * size + 1];
            int c = (source[plane][at + y * stride + 2] & 0xFF) - predicted[p + y * size + 2];
            int d = (source[plane][at + y * stride + 3] & 0xFF) - predicted[p + y * size + 3];
            block[y * 4] = a + b + c + d;
            block[y * 4 + 1] = 2 * a + b - c - 2 * d;
            block[y * 4 + 2] = a - b - c + d;
            block[y * 4 + 3] = a - 2 * b + 2 * c - d;
        }
        for (int x = 0; x < 4; x++) {
            int a = block[x];
            int b = block[4 + x];
            int c = block[8 + x];
            int d = block[12 + x];
            block[x] = a + b + c + d;
            block[4 + x] = 2 * a + b - c - 2 * d;
            block[8 + x] = a - b - c + d;
            block[12 + x] = a - 2 * b + 2 * c - d;
        }
    }

    private static int position(int i) {
        boolean oddX = (i & 1) != 0;
        boolean oddY = (i >> 2 & 1) != 0;
        return oddX && oddY ? 1 : oddX || oddY ? 2 : 0;
    }

    /** Rounds everything but the block's average, which is handled separately. Returns whether anything is left. */
    private static boolean quantize(int[] block, int qp) {
        int shift = 15 + qp / 6;
        int rounding = (1 << shift) / 3;
        boolean any = false;
        for (int i = 1; i < 16; i++) {
            int value = block[i];
            int level = Math.abs(value) * FORWARD[qp % 6][position(i)] + rounding >> shift;
            block[i] = value < 0 ? -level : level;
            any |= level != 0;
        }
        return any;
    }

    private static void hadamard(int[] m) {
        for (int i = 0; i < 16; i += 4) {
            butterfly(m, i, 1);
        }
        for (int i = 0; i < 4; i++) {
            butterfly(m, i, 4);
        }
    }

    private static void butterfly(int[] m, int at, int step) {
        int a = m[at];
        int b = m[at + step];
        int c = m[at + 2 * step];
        int d = m[at + 3 * step];
        m[at] = a + b + c + d;
        m[at + step] = a + b - c - d;
        m[at + 2 * step] = a - b - c + d;
        m[at + 3 * step] = a - b + c - d;
    }

    private static int roundDc(int value, int qp) {
        int shift = 16 + qp / 6;
        long level = (long) Math.abs(value) * FORWARD[qp % 6][0] + 2L * ((1 << 15 + qp / 6) / 3) >> shift;
        return (int) (value < 0 ? -level : level);
    }

    private void quantizeLumaDc() {
        hadamard(lumaDc);
        for (int i = 0; i < 16; i++) {
            lumaDc[i] = roundDc(lumaDc[i] / 2, qp);
        }
    }

    private boolean quantizeChromaDc(int at) {
        chromaHadamard(chromaDc, at);
        boolean any = false;
        for (int i = at; i < at + 4; i++) {
            chromaDc[i] = roundDc(chromaDc[i], chromaQp);
            any |= chromaDc[i] != 0;
        }
        return any;
    }

    private static void chromaHadamard(int[] m, int at) {
        int a = m[at];
        int b = m[at + 1];
        int c = m[at + 2];
        int d = m[at + 3];
        m[at] = a + b + c + d;
        m[at + 1] = a - b + c - d;
        m[at + 2] = a + b - c - d;
        m[at + 3] = a - b - c + d;
    }

    // ---------------------------------------------------------------- rebuilding what the viewer will see

    private void rebuildLuma(int column, int row, boolean detail) {
        int[] averages = lumaDc.clone();
        hadamard(averages);
        int scale = INVERSE[qp % 6][0];
        int[] block = new int[16];
        for (int i = 0; i < 16; i++) {
            block[0] = averages[i] * scale << qp / 6 >> 2; // qp is at least 12, so this never loses a bit
            for (int j = 1; j < 16; j++) {
                block[j] = detail ? lumaBlocks[i][j] * INVERSE[qp % 6][position(j)] << qp / 6 : 0;
            }
            rebuild(0, column, row, i & 3, i >> 2, 16, block);
        }
    }

    private void rebuildChroma(int plane, int column, int row) {
        int[] averages = Arrays.copyOfRange(chromaDc, plane * 4, plane * 4 + 4);
        chromaHadamard(averages, 0);
        int scale = INVERSE[chromaQp % 6][0];
        int[] block = new int[16];
        for (int i = 0; i < 4; i++) {
            block[0] = averages[i] * scale << chromaQp / 6 >> 1;
            for (int j = 1; j < 16; j++) {
                block[j] = chromaBlocks[plane * 4 + i][j] * INVERSE[chromaQp % 6][position(j)] << chromaQp / 6;
            }
            rebuild(plane + 1, column, row, i & 1, i >> 1, 8, block);
        }
    }

    private void rebuild(int plane, int column, int row, int bx, int by, int size, int[] m) {
        for (int i = 0; i < 16; i += 4) {
            inverse(m, i, 1);
        }
        for (int i = 0; i < 4; i++) {
            inverse(m, i, 4);
        }
        int stride = strides[plane];
        int at = (row * size + by * 4) * stride + column * size + bx * 4;
        int p = by * 4 * size + bx * 4;
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                int value = predicted[p + y * size + x] + (m[y * 4 + x] + 32 >> 6);
                shown[plane][at + y * stride + x] = (byte) Math.max(0, Math.min(255, value));
            }
        }
    }

    private static void inverse(int[] m, int at, int step) {
        int a = m[at] + m[at + 2 * step];
        int b = m[at] - m[at + 2 * step];
        int c = (m[at + step] >> 1) - m[at + 3 * step];
        int d = m[at + step] + (m[at + 3 * step] >> 1);
        m[at] = a + d;
        m[at + step] = b + c;
        m[at + 2 * step] = b - c;
        m[at + 3 * step] = a - d;
    }

    /** The picture as a player will show it, for checking the encoder against a real decoder. */
    byte[][] getShownPlanes() {
        return shown;
    }
}
