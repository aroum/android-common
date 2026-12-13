package io.github.aroum.android.common;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FileImportsTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void readsAndClosesSource() throws IOException {
        boolean[] closed = {false};
        byte[] payload = {1, 2};
        assertArrayEquals(payload, FileImports.read(() -> new ByteArrayInputStream(payload) {
            @Override public void close() {
                closed[0] = true;
            }
        }, 2, "limit"));
        assertEquals(true, closed[0]);
        assertThrows(FileNotFoundException.class, () -> FileImports.read(() -> null, 2, "limit"));
    }

    @Test
    public void cleansStagedFileOnSuccessAndFailure() throws IOException {
        byte[] payload = {1, 2};
        assertArrayEquals(payload, FileImports.withStagedFile(
                () -> new ByteArrayInputStream(payload), directory.getRoot(), "font-", ".tmp", 2, "limit",
                file -> Files.readAllBytes(file.toPath())));
        assertThrows(IOException.class, () -> FileImports.withStagedFile(
                () -> new ByteArrayInputStream(payload), directory.getRoot(), "font-", ".tmp", 2, "limit",
                file -> { throw new IOException("rejected"); }));
        assertThrows(IllegalArgumentException.class, () -> FileImports.withStagedFile(
                () -> new ByteArrayInputStream(payload), directory.getRoot(), "font-", ".tmp", 1, "limit",
                file -> { throw new AssertionError("Oversized file reached reader"); }));
        assertArrayEquals(new String[0], directory.getRoot().list());
    }
}
