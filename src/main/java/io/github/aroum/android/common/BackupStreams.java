package io.github.aroum.android.common;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class BackupStreams {
    private BackupStreams() {}

    public static byte[] readBounded(InputStream input, int limit) throws IOException {
        return readBounded(input, limit, "File exceeds size limit");
    }

    public static byte[] readBounded(InputStream input, int limit, String limitMessage)
            throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        copyBounded(input, output, limit, limitMessage);
        return output.toByteArray();
    }

    public static long copyBounded(InputStream input, OutputStream output, long limit,
                                   String limitMessage) throws IOException {
        byte[] buffer = new byte[8192];
        long written = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (count > limit - written) {
                throw new IllegalArgumentException(limitMessage);
            }
            output.write(buffer, 0, count);
            written += count;
        }
        return written;
    }

    @FunctionalInterface
    public interface EntryReader {
        void read(ZipEntry entry, InputStream contents) throws IOException;
    }

    public static void readZip(InputStream input, EntryReader reader) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                reader.read(entry, zip);
                zip.closeEntry();
            }
        }
    }

    @FunctionalInterface
    public interface EntryWriter<T> {
        T write(OutputStream contents) throws IOException;
    }

    public static <T> T writeEntry(ZipOutputStream zip, String name, EntryWriter<T> writer)
            throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        T result = writer.write(zip);
        zip.closeEntry();
        return result;
    }
}
