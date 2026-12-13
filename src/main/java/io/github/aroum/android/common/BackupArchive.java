package io.github.aroum.android.common;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.zip.ZipOutputStream;

/** A streaming ZIP archive with limits supplied by the application. */
public final class BackupArchive {
    private BackupArchive() {}

    /** Return the entry's byte limit, or a negative value for an unsupported name. */
    public record Limits(int maxEntries, long maxBytes, ToLongFunction<String> entryLimit) {
        public Limits {
            if (maxEntries < 0 || maxBytes < 0) {
                throw new IllegalArgumentException("Negative archive limit");
            }
            Objects.requireNonNull(entryLimit);
        }
    }

    private static final class Budget {
        private final Limits limits;
        private final Set<String> names = new HashSet<>();
        private long remaining;

        Budget(Limits limits) {
            this.limits = limits;
            remaining = limits.maxBytes();
        }

        long open(String name) {
            if (name.isEmpty() || name.endsWith("/") || !names.add(name)) {
                throw new IllegalArgumentException("Invalid or duplicate ZIP entry: " + name);
            }
            if (names.size() > limits.maxEntries()) {
                throw new IllegalArgumentException("Too many ZIP entries");
            }
            long limit = limits.entryLimit().applyAsLong(name);
            if (limit < 0) {
                throw new IllegalArgumentException("Unsupported ZIP entry: " + name);
            }
            return Math.min(limit, remaining);
        }
    }

    /**
     * Visits entries in archive order and closes the archive input. The callback can consume
     * the entry only during the call. Any unread data still counts toward the size limits.
     */
    public static void read(InputStream input, Limits limits, BackupStreams.EntryReader reader)
            throws IOException {
        Budget budget = new Budget(limits);
        BackupStreams.readZip(input, (entry, contents) -> {
            long limit = budget.open(entry.getName());
            if (entry.getSize() > limit) {
                throw new IllegalArgumentException("Archive exceeds size limit");
            }
            EntryInput bounded = new EntryInput(contents, limit);
            reader.read(entry, bounded);
            byte[] buffer = new byte[8192];
            while (bounded.read(buffer) != -1) {
                // Finish the entry through the same limit checks.
            }
            budget.remaining -= bounded.consumed;
        });
    }

    /** Reads small entries into memory under the same archive limits. */
    public static Map<String, byte[]> readBytes(InputStream input, Limits limits) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        read(input, limits, (entry, contents) -> entries.put(entry.getName(),
                BackupStreams.readBounded(contents, Integer.MAX_VALUE)));
        return entries;
    }

    /** Stages entries in a caller-owned directory. The caller manages cleanup on failure. */
    public static Map<String, File> stageFiles(InputStream input, Limits limits, File directory,
                                                boolean allowEmpty) throws IOException {
        File root = directory.getCanonicalFile();
        if (!root.isDirectory() && !root.mkdirs()) {
            throw new IllegalArgumentException("Cannot create archive staging directory");
        }
        String prefix = root.getPath() + File.separator;
        Map<String, File> files = new LinkedHashMap<>();
        read(input, limits, (entry, contents) -> {
            String name = entry.getName();
            File file = new File(root, name);
            if (!file.getCanonicalPath().equals(prefix + name)) {
                throw new IllegalArgumentException("Invalid ZIP entry path: " + name);
            }
            File parent = file.getParentFile();
            if (!parent.isDirectory() && !parent.mkdirs()) {
                throw new IOException("Cannot create ZIP entry directory");
            }
            try (OutputStream output = new FileOutputStream(file)) {
                long size = BackupStreams.copyBounded(contents, output, Long.MAX_VALUE, "Archive exceeds size limit");
                if (!allowEmpty && size == 0) throw new IllegalArgumentException("Empty ZIP entry: " + name);
            }
            files.put(name, file);
        });
        return files;
    }

    @FunctionalInterface
    public interface Entries {
        void write(EntryWriter writer) throws IOException;
    }

    @FunctionalInterface
    public interface EntryWriter {
        /** Adds an entry without closing its input. */
        void write(String name, InputStream contents) throws IOException;
    }

    /** Writes entries in caller order and closes the archive output. */
    public static void write(OutputStream output, Limits limits, Entries entries) throws IOException {
        Budget budget = new Budget(limits);
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            entries.write((name, input) -> {
                long limit = budget.open(name);
                budget.remaining -= BackupStreams.writeEntry(zip, name, contents ->
                        BackupStreams.copyBounded(input, contents, limit, "Archive exceeds size limit"));
            });
        }
    }

    private static final class EntryInput extends InputStream {
        private final InputStream input;
        private final long limit;
        private long consumed;
        private boolean finished;
        private boolean exceeded;

        EntryInput(InputStream input, long limit) {
            this.input = input;
            this.limit = limit;
        }

        @Override
        public int read() throws IOException {
            checkLimit();
            int value = finished ? -1 : input.read();
            record(value == -1 ? -1 : 1);
            return value;
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            if (offset < 0 || length < 0 || offset > bytes.length - length) {
                throw new IndexOutOfBoundsException();
            }
            if (length == 0) return 0;
            checkLimit();
            int count = finished ? -1 : input.read(bytes, offset, length);
            record(count);
            return count;
        }

        private void record(int count) {
            if (count == -1) {
                finished = true;
                return;
            }
            exceeded = count > limit - consumed;
            checkLimit();
            consumed += count;
        }

        private void checkLimit() {
            if (exceeded) throw new IllegalArgumentException("Archive exceeds size limit");
        }
    }
}
