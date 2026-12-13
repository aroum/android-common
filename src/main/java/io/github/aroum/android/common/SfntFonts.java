package io.github.aroum.android.common;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/** Inspects standalone SFNT fonts without decoding glyphs. */
public final class SfntFonts {
    private static final int HEADER_BYTES = 12;
    private static final int TABLE_BYTES = 16;
    private static final int NAME_HEADER_BYTES = 6;
    private static final int NAME_RECORD_BYTES = 12;
    private static final int NAME_TAG = 0x6e616d65;

    private SfntFonts() {}

    public enum Format {
        TRUE_TYPE("ttf"), OPEN_TYPE_CFF("otf"), APPLE_TRUE_TYPE("ttf");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }
    }

    /** Classifies a complete SFNT header. Returns null for unsupported signatures. */
    public static Format detect(byte[] header) {
        if (header.length < HEADER_BYTES) return null;
        return format(ByteBuffer.wrap(header).getInt());
    }

    /** Validates the declared table ranges, leaving glyph validation to the font renderer. */
    public static Format validate(File file, long maxBytes, Set<Format> accepted) throws IOException {
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            long size = input.length();
            if (size < HEADER_BYTES || size > maxBytes) {
                throw new IllegalArgumentException("Invalid font size");
            }
            Format format = format(input.readInt());
            if (format == null || !accepted.contains(format)) {
                throw new IllegalArgumentException("Unsupported font format");
            }
            ByteBuffer directory = readDirectory(input);
            if (!directory.hasRemaining()) {
                throw new IllegalArgumentException("Empty font directory");
            }
            for (int offset = 0; offset < directory.limit(); offset += TABLE_BYTES) {
                checkRange(unsignedInt(directory, offset + 8), unsignedInt(directory, offset + 12), size);
            }
            return format;
        }
    }

    public static final Set<Format> STANDARD_FORMATS =
            Collections.unmodifiableSet(EnumSet.of(Format.TRUE_TYPE, Format.OPEN_TYPE_CFF));

    /** One name-table record. Applications decide which records to display and how to rank them. */
    public record NameRecord(int platform, int encoding, int language, int id,
                             ByteBuffer contents) {
        public NameRecord {
            contents = contents.asReadOnlyBuffer();
        }

        @Override
        public ByteBuffer contents() {
            return contents.asReadOnlyBuffer();
        }

        public String decode(Charset charset) {
            return charset.decode(contents()).toString();
        }

        /** Ranks full name above typographic family and legacy family. */
        public int displayNamePriority() {
            return switch (id) {
                case 4 -> 3;
                case 16 -> 2;
                case 1 -> 1;
                default -> 0;
            };
        }

        public boolean isUnicode() {
            return platform == 0 || platform == 3 && (encoding == 0 || encoding == 1 || encoding == 10);
        }

        /** Decodes standard Unicode or Macintosh Roman records. */
        public String decodeStandard() {
            if (isUnicode() && contents.remaining() % 2 == 0) {
                return decode(StandardCharsets.UTF_16BE);
            }
            if (platform == 1 && encoding == 0 && Charset.isSupported("x-MacRoman")) {
                return decode(Charset.forName("x-MacRoman"));
            }
            return null;
        }
    }

    @FunctionalInterface
    public interface NameReader {
        void read(NameRecord name);
    }

    /** Selects the highest-ranked decoded name, retaining the first valid name on ties. */
    public static final class NameSelector implements NameReader {
        private final ToIntFunction<NameRecord> rank;
        private final Function<NameRecord, String> label;
        private int bestScore;
        private String best;

        public NameSelector(ToIntFunction<NameRecord> rank, Function<NameRecord, String> label) {
            this.rank = rank;
            this.label = label;
        }

        @Override
        public void read(NameRecord record) {
            int score = rank.applyAsInt(record);
            if (score <= bestScore) return;
            String name = label.apply(record);
            if (name != null && !name.isEmpty()) {
                bestScore = score;
                best = name;
            }
        }

        public String name() {
            return best;
        }
    }

    /** Reads name records without loading any other table data. */
    public static void readNames(File file, int maxTableBytes, NameReader reader) throws IOException {
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            ByteBuffer directory = readDirectory(input);
            int entry = findNameTable(directory);
            if (entry < 0) return;
            long offset = unsignedInt(directory, entry + 8);
            long length = unsignedInt(directory, entry + 12);
            checkNameRange(offset, length, input.length(), maxTableBytes);
            byte[] data = new byte[(int) length];
            input.seek(offset);
            input.readFully(data);
            readNames(ByteBuffer.wrap(data), reader);
        }
    }

    public static void readNames(byte[] bytes, int maxTableBytes, NameReader reader) {
        ByteBuffer input = ByteBuffer.wrap(bytes);
        if (bytes.length < HEADER_BYTES) {
            throw new IllegalArgumentException("Incomplete font header");
        }
        ByteBuffer directory = directory(input, u16(input, 4));
        int entry = findNameTable(directory);
        if (entry < 0) return;
        long offset = unsignedInt(directory, entry + 8);
        long length = unsignedInt(directory, entry + 12);
        checkNameRange(offset, length, bytes.length, maxTableBytes);
        readNames(slice(input, (int) offset, (int) length), reader);
    }

    private static void readNames(ByteBuffer table, NameReader reader) {
        int format = u16(table, 0);
        int count = u16(table, 2);
        int storage = u16(table, 4);
        if (format > 1 || NAME_HEADER_BYTES + count * NAME_RECORD_BYTES > storage
                || storage > table.limit()) {
            throw new IllegalArgumentException("Invalid font name table");
        }
        for (int i = 0; i < count; i++) {
            int record = NAME_HEADER_BYTES + i * NAME_RECORD_BYTES;
            int size = u16(table, record + 8);
            int start = storage + u16(table, record + 10);
            if (size == 0 || start + size > table.limit()) continue;
            reader.read(new NameRecord(u16(table, record), u16(table, record + 2),
                    u16(table, record + 4), u16(table, record + 6), slice(table, start, size)));
        }
    }

    private static Format format(int signature) {
        return switch (signature) {
            case 0x00010000 -> Format.TRUE_TYPE;
            case 0x4f54544f -> Format.OPEN_TYPE_CFF;
            case 0x74727565 -> Format.APPLE_TRUE_TYPE;
            default -> null;
        };
    }

    private static ByteBuffer readDirectory(RandomAccessFile input) throws IOException {
        if (input.length() < HEADER_BYTES) {
            throw new IllegalArgumentException("Incomplete font header");
        }
        input.seek(4);
        int bytes = input.readUnsignedShort() * TABLE_BYTES;
        checkRange(HEADER_BYTES, bytes, input.length());
        byte[] directory = new byte[bytes];
        input.seek(HEADER_BYTES);
        input.readFully(directory);
        return ByteBuffer.wrap(directory);
    }

    private static ByteBuffer directory(ByteBuffer input, int count) {
        int bytes = count * TABLE_BYTES;
        checkRange(HEADER_BYTES, bytes, input.limit());
        return slice(input, HEADER_BYTES, bytes);
    }

    private static int findNameTable(ByteBuffer directory) {
        for (int offset = 0; offset < directory.limit(); offset += TABLE_BYTES) {
            if (directory.getInt(offset) == NAME_TAG) return offset;
        }
        return -1;
    }

    private static void checkNameRange(long offset, long length, long size, int maxTableBytes) {
        checkRange(offset, length, size);
        if (length < NAME_HEADER_BYTES || length > maxTableBytes) {
            throw new IllegalArgumentException("Invalid font name table size");
        }
    }

    private static void checkRange(long offset, long length, long size) {
        if (offset > size || length > size - offset) {
            throw new IllegalArgumentException("Incomplete font table or directory");
        }
    }

    private static ByteBuffer slice(ByteBuffer input, int offset, int length) {
        ByteBuffer view = input.duplicate();
        view.position(offset);
        view.limit(offset + length);
        return view.slice();
    }

    private static long unsignedInt(ByteBuffer data, int offset) {
        return data.getInt(offset) & 0xffffffffL;
    }

    private static int u16(ByteBuffer data, int offset) {
        return data.getShort(offset) & 0xffff;
    }
}
