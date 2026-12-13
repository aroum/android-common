package io.github.aroum.android.common;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipOutputStream;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class BackupArchiveTest {
    private static final BackupArchive.Limits LIMITS = new BackupArchive.Limits(
            2, 3, name -> name.equals("settings.json") || name.equals("note.md") ? 2 : -1);

    @Rule public TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void stagesAllowedFilesAndRejectsNonCanonicalPaths() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        BackupArchive.write(output, LIMITS, writer -> writer.write("note.md", bytes(1, 2)));
        var files = BackupArchive.stageFiles(new ByteArrayInputStream(output.toByteArray()),
                LIMITS, directory.getRoot(), false);
        assertArrayEquals(new byte[]{1, 2}, Files.readAllBytes(files.get("note.md").toPath()));

        output.reset();
        var limits = new BackupArchive.Limits(2, 10, name -> 10);
        BackupArchive.write(output, limits, writer -> writer.write("nested/../note.md", bytes(3)));
        assertThrows(IllegalArgumentException.class, () -> BackupArchive.stageFiles(
                new ByteArrayInputStream(output.toByteArray()), limits, directory.getRoot(), false));
    }

    @Test
    public void roundTripsEntriesInOrder() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        BackupArchive.write(output, LIMITS, writer -> {
            writer.write("settings.json", bytes(1, 2));
            writer.write("note.md", bytes(3));
        });
        List<String> names = new ArrayList<>();
        BackupArchive.read(new ByteArrayInputStream(output.toByteArray()), LIMITS, (entry, contents) -> {
            names.add(entry.getName());
            assertArrayEquals(entry.getName().equals("settings.json") ? new byte[]{1, 2} : new byte[]{3},
                    contents.readAllBytes());
        });
        assertEquals(List.of("settings.json", "note.md"), names);
    }

    @Test
    public void checksActualSizeEvenWhenCallbackSkipsReading() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            BackupStreams.writeEntry(zip, "settings.json", entry -> {
                entry.write(new byte[]{1, 2, 3});
                return null;
            });
        }
        assertThrows(IllegalArgumentException.class, () -> BackupArchive.read(
                new ByteArrayInputStream(output.toByteArray()), LIMITS, (entry, contents) -> {}));
    }

    @Test
    public void enforcesTotalLimitsForReadAndWrite() throws IOException {
        BackupArchive.Entries entries = writer -> {
            writer.write("settings.json", bytes(1, 2));
            writer.write("note.md", bytes(3, 4));
        };
        assertThrows(IllegalArgumentException.class,
                () -> BackupArchive.write(new ByteArrayOutputStream(), LIMITS, entries));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        BackupArchive.write(output, new BackupArchive.Limits(2, 4, name -> 2), entries);
        assertThrows(IllegalArgumentException.class, () -> BackupArchive.read(
                new ByteArrayInputStream(output.toByteArray()), LIMITS, (entry, contents) -> contents.readAllBytes()));
    }

    @Test
    public void rejectsUnknownAndRepeatedNames() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupArchive.write(new ByteArrayOutputStream(), LIMITS,
                        writer -> writer.write("../note.md", bytes(1))));
        assertThrows(IllegalArgumentException.class,
                () -> BackupArchive.write(new ByteArrayOutputStream(), LIMITS, writer -> {
                    writer.write("note.md", bytes(1));
                    writer.write("note.md", bytes(1));
                }));
    }

    private static ByteArrayInputStream bytes(int... values) {
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) values[i];
        return new ByteArrayInputStream(bytes);
    }
}
