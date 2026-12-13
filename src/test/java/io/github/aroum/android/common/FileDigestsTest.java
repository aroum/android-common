package io.github.aroum.android.common;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FileDigestsTest {
    @Rule public TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void hashesFilesAndBytesAsLowercaseHex() throws IOException {
        byte[] payload = {'a', 'b', 'c'};
        String expected = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        File file = directory.newFile();
        Files.write(file.toPath(), payload);
        assertEquals(expected, FileDigests.sha256(payload));
        assertEquals(expected, FileDigests.sha256(file));
    }
}
