package io.github.aroum.android.common;

import static io.github.aroum.android.common.ThemeJson.Variant.DARK;
import static io.github.aroum.android.common.ThemeJson.Variant.LIGHT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;

public class ThemeJsonTest {
    @Test
    public void normalizesLegacyNamesAndKeepsOnlySuppliedModes() {
        JSONObject dark = new JSONObject();
        ThemeJson.ANSI_SLOTS.forEach(slot -> dark.put(slot, "#ABCDEF"));
        JSONObject source = new JSONObject().put("name", "\u00a0").put("dark", dark);
        JSONObject normalized = ThemeJson.normalizeAnsi(source.toString(), " Filename ");
        assertEquals("Filename", normalized.getString("name"));
        assertEquals("#abcdef", normalized.getJSONObject("dark").getString("black"));
        assertEquals(List.of(DARK), ThemeJson.readVariants(normalized));
        assertNull(ThemeJson.readAnsiIfPresent(normalized, LIGHT));
        assertEquals(0xabcdef, ThemeJson.readAnsiIfPresent(normalized, DARK)[0]);
    }

    @Test
    public void normalizesAnsiAndChoosesFirstCandidateOnContrastTie() {
        Map<String, String> normalized = ThemeColors.normalizeAnsi(16, name -> "#Ab12cD");
        assertEquals(ThemeColors.ANSI_SLOTS, new ArrayList<>(normalized.keySet()));
        assertEquals("#ab12cd", normalized.get("bright_white"));
        assertEquals(2, ThemeColors.mostContrasting(color -> color % 2, 2, 4));
        assertEquals(3, ThemeColors.mostContrasting(color -> color % 2, 2, 3, 5));
    }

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
