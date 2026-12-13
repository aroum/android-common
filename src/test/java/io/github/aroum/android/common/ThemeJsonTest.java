package io.github.aroum.android.common;

import static io.github.aroum.android.common.ThemeJson.Variant.DARK;
import static io.github.aroum.android.common.ThemeJson.Variant.LIGHT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.List;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;

public class ThemeJsonTest {
    @Test
    public void readsMixedCaseAnsiColorsInSlotOrderAndFallsBackToAvailableVariant() {
        JSONObject colors = new JSONObject();
        ThemeJson.ANSI_SLOTS.forEach(slot -> colors.put(slot, "#000000"));
        colors.put("red", "#Ab12cD");
        JSONObject theme = ThemeJson.parseAnsi(new JSONObject().put("dark", colors).toString());
        assertEquals(0xab12cd, ThemeJson.readAnsi(theme, DARK)[1]);
        assertEquals(DARK, ThemeJson.selectAnsiVariant(theme, LIGHT));
        assertEquals(List.of(DARK), ThemeJson.readVariants(theme));
    }

    @Test
    public void rejectsMissingExtraAndMalformedAnsiColors() {
        JSONObject colors = new JSONObject();
        ThemeJson.ANSI_SLOTS.forEach(slot -> colors.put(slot, "#000000"));
        JSONObject theme = new JSONObject().put("light", colors);
        colors.put("extra", "#123456");
        assertThrows(IllegalArgumentException.class, () -> ThemeJson.parseAnsi(theme.toString()));
        colors.remove("extra");
        colors.remove("red");
        assertThrows(IllegalArgumentException.class, () -> ThemeJson.parseAnsi(theme.toString()));
        colors.put("red", "#AA112233");
        assertThrows(IllegalArgumentException.class, () -> ThemeJson.parseAnsi(theme.toString()));
    }

    @Test
    public void validatesRequiredAndExtraNamedRoles() {
        JSONObject colors = new JSONObject().put("background", "#010203").put("custom", "#ABCDEF");
        ThemeJson.validateRoles(colors, Set.of("background"));
        colors.put("custom", 123456);
        assertThrows(IllegalArgumentException.class,
                () -> ThemeJson.validateRoles(colors, Set.of("background")));
    }
}
