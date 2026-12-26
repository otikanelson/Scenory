package com.example.scenory.export;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Writes an MP4 file with one H.264 video track. */
final class Mp4Writer implements FrameSink {

    /** Many players and social apps handle very low frame rates badly, so slower animations repeat each drawing. */
    private static final int MIN_VIDEO_FPS = 24;

    private final RandomAccessFile file;
    private final H264Encoder encoder;
    private final int width;
    private final int height;
    private final int videoFps;
    private final int repeats;
    private final long dataStart;
    private final List<Integer> sizes = new ArrayList<>();
    private final List<Integer> keyFrames = new ArrayList<>();

    Mp4Writer(Path path, int width, int height, int fps, int qp) throws IOException {
        this.width = width;
        this.height = height;
        this.repeats = (MIN_VIDEO_FPS + fps - 1) / fps;
        this.videoFps = fps * repeats;
        this.encoder = new H264Encoder(width, height, videoFps, qp);
        this.file = new RandomAccessFile(path.toFile(), "rw");
        file.setLength(0);
        file.write(box("ftyp", text("isom"), int32(512), text("isomiso2avc1mp41")));
        dataStart = file.getFilePointer();
        file.write(int32(0)); // filled in at the end
        file.write(text("mdat"));
    }

    @Override
    public void add(BufferedImage picture) throws IOException {
        int[] rgb = picture.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < repeats; i++) {
            H264Encoder.Picture encoded = encoder.encode(rgb);
            file.write(encoded.data());
            sizes.add(encoded.data().length);
            if (encoded.keyFrame()) {
                keyFrames.add(sizes.size());
            }
        }
    }

    @Override
    public void close() throws IOException {
        try (file) {
            long dataEnd = file.getFilePointer();
            file.write(movie());
            file.seek(dataStart);
            file.write(int32((int) (dataEnd - dataStart)));
        }
    }

    // ---------------------------------------------------------------- the index at the end of the file

    private byte[] movie() {
        int count = sizes.size();
        byte[] matrix = concat(int32(0x10000), int32(0), int32(0), int32(0), int32(0x10000),
                int32(0), int32(0), int32(0), int32(0x40000000));

        byte[] sps = encoder.sequenceParameters();
        byte[] pps = encoder.pictureParameters();
        byte[] config = box("avcC", bytes(1, sps[1], sps[2], sps[3], 0xFF, 0xE1),
                int16(sps.length), sps, bytes(1), int16(pps.length), pps);
        byte[] colors = box("colr", text("nclx"), int16(1), int16(1), int16(1), bytes(0));
        byte[] name = new byte[32];
        byte[] description = box("avc1", new byte[6], int16(1), new byte[16], int16(width), int16(height),
                int32(0x480000), int32(0x480000), int32(0), int16(1), name, int16(24), int16(-1), config, colors);

        ByteArrayOutputStream sizeTable = new ByteArrayOutputStream();
        sizes.forEach(size -> sizeTable.writeBytes(int32(size)));
        ByteArrayOutputStream keyTable = new ByteArrayOutputStream();
        keyFrames.forEach(number -> keyTable.writeBytes(int32(number)));

        byte[] table = box("stbl",
                box("stsd", int32(0), int32(1), description),
                box("stts", int32(0), int32(1), int32(count), int32(1)),
                box("stss", int32(0), int32(keyFrames.size()), keyTable.toByteArray()),
                box("stsc", int32(0), int32(1), int32(1), int32(count), int32(1)),
                box("stsz", int32(0), int32(0), int32(count), sizeTable.toByteArray()),
                box("stco", int32(0), int32(1), int32((int) dataStart + 8)));

        byte[] media = box("mdia",
                box("mdhd", int32(0), int32(0), int32(0), int32(videoFps), int32(count), int16(0x55C4), int16(0)),
                box("hdlr", int32(0), int32(0), text("vide"), new byte[12], text("Scenory"), bytes(0)),
                box("minf",
                        box("vmhd", int32(1), new byte[8]),
                        box("dinf", box("dref", int32(0), int32(1), box("url ", int32(1)))),
                        table));
        byte[] track = box("trak",
                box("tkhd", int32(3), int32(0), int32(0), int32(1), int32(0), int32(count), new byte[8],
                        int16(0), int16(0), int16(0), int16(0), matrix, int32(width << 16), int32(height << 16)),
                media);
        return box("moov",
                box("mvhd", int32(0), int32(0), int32(0), int32(videoFps), int32(count), int32(0x10000),
                        int16(0x100), new byte[10], matrix, new byte[24], int32(2)),
                track);
    }

    private static byte[] box(String type, byte[]... contents) {
        byte[] content = concat(contents);
        return concat(int32(content.length + 8), text(type), content);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            for (byte[] part : parts) {
                out.write(part);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // writing to memory does not fail
        }
        return out.toByteArray();
    }

    private static byte[] int32(int value) {
        return new byte[] {(byte) (value >>> 24), (byte) (value >>> 16), (byte) (value >>> 8), (byte) value};
    }

    private static byte[] int16(int value) {
        return new byte[] {(byte) (value >>> 8), (byte) value};
    }

    private static byte[] bytes(int... values) {
        byte[] out = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = (byte) values[i];
        }
        return out;
    }

    private static byte[] text(String value) {
        return value.getBytes(StandardCharsets.US_ASCII);
    }
}
