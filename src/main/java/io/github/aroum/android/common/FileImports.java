package io.github.aroum.android.common;

import java.io.Closeable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public final class FileImports {
    private FileImports() {}

    @FunctionalInterface
    public interface InputSource {
        InputStream open() throws IOException;
    }

    @FunctionalInterface
    public interface FileReader<T> {
        T read(File file) throws IOException;
    }

    /** Opens and closes the source and reads at most the caller's byte limit. */
    public static byte[] read(InputSource source, int limit, String limitMessage) throws IOException {
        try (InputStream input = open(source)) {
            return BackupStreams.readBounded(input, limit, limitMessage);
        }
    }

    /** Copies to a temporary file and removes it after the callback, including on failure. */
    public static <T> T withStagedFile(InputSource source, File directory, String prefix,
                                      String suffix, long limit, String limitMessage,
                                      FileReader<T> reader) throws IOException {
        try (TemporaryFile temporary = new TemporaryFile(File.createTempFile(prefix, suffix, directory))) {
            try (InputStream input = open(source);
                 FileOutputStream output = new FileOutputStream(temporary.file)) {
                BackupStreams.copyBounded(input, output, limit, limitMessage);
            }
            return reader.read(temporary.file);
        }
    }

    private static final class TemporaryFile implements Closeable {
        private final File file;

        TemporaryFile(File file) {
            this.file = file;
        }

        @Override
        public void close() throws IOException {
            if (!file.delete() && file.exists()) {
                throw new IOException("Could not remove temporary import file: " + file.getName());
            }
        }
    }

    private static InputStream open(InputSource source) throws IOException {
        InputStream input = source.open();
        if (input == null) throw new FileNotFoundException("Could not open import");
        return input;
    }
}
