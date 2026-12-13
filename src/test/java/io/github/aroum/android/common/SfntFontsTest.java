package io.github.aroum.android.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class SfntFontsTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void classifiesSupportedSignatures() {
        assertEquals(SfntFonts.Format.TRUE_TYPE, SfntFonts.detect(header(0x00010000)));
        assertEquals(SfntFonts.Format.OPEN_TYPE_CFF, SfntFonts.detect(header(0x4f54544f)));
        assertEquals(SfntFonts.Format.APPLE_TRUE_TYPE, SfntFonts.detect(header(0x74727565)));
        assertNull(SfntFonts.detect(header(0x74746366)));
        assertNull(SfntFonts.detect(new byte[4]));
    }

    @Test
    public void readsSameNameFromFileAndBytes() throws IOException {
        byte[] bytes = namedFont();
        File file = temp.newFile();
        Files.write(file.toPath(), bytes);
        assertEquals(SfntFonts.Format.TRUE_TYPE, SfntFonts.validate(
                file, bytes.length, EnumSet.of(SfntFonts.Format.TRUE_TYPE)));

        List<String> names = new ArrayList<>();
        SfntFonts.readNames(file, 256, name -> {
            assertEquals(4, name.id());
            assertEquals(0x409, name.language());
            names.add(name.decodeStandard());
        });
        SfntFonts.readNames(bytes, 256, name -> names.add(name.decodeStandard()));
        assertEquals(List.of("Sample Font", "Sample Font"), names);
    }

    @Test
    public void rejectsOversizedAndOutOfBoundsNameTables() throws IOException {
        byte[] bytes = namedFont();
        assertThrows(IllegalArgumentException.class, () -> SfntFonts.readNames(bytes, 6, name -> {}));
        ByteBuffer.wrap(bytes).putInt(20, -1);
        assertThrows(IllegalArgumentException.class, () -> SfntFonts.readNames(bytes, 256, name -> {}));
        File file = temp.newFile();
        Files.write(file.toPath(), bytes);
        assertThrows(IllegalArgumentException.class, () -> SfntFonts.validate(
                file, bytes.length, SfntFonts.STANDARD_FORMATS));
    }

    private static byte[] header(int signature) {
        return ByteBuffer.allocate(12).putInt(signature).array();
    }

    private static byte[] namedFont() {
        byte[] name = "Sample Font".getBytes(StandardCharsets.UTF_16BE);
        ByteBuffer bytes = ByteBuffer.allocate(28 + 18 + name.length);
        bytes.putInt(0x00010000).putShort((short) 1);
        bytes.position(12);
        bytes.putInt(0x6e616d65).putInt(0).putInt(28).putInt(18 + name.length);
        bytes.putShort((short) 0).putShort((short) 1).putShort((short) 18);
        bytes.putShort((short) 3).putShort((short) 1).putShort((short) 0x409);
        bytes.putShort((short) 4).putShort((short) name.length).putShort((short) 0);
        bytes.put(name);
        return bytes.array();
    }
}
