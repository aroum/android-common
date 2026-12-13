package io.github.aroum.android.common;

import static io.github.aroum.android.common.ThemeJson.Variant.DARK;
import static io.github.aroum.android.common.ThemeJson.Variant.LIGHT;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ThemeSelectionTest {
    private record Theme(String name, ThemeJson.Variant variant) {}

    @Test
    public void picksExplicitThemeForRequestedMode() {
        Theme light = new Theme("Day", LIGHT);
        Theme dark = new Theme("Night", DARK);
        assertEquals(light, ThemeSelection.resolveAutomatic(LIGHT, () -> light,
                () -> { throw new AssertionError("Legacy lookup should be lazy"); },
                Theme::variant, ThemeSelectionTest::builtIn));
        assertEquals(dark, ThemeSelection.resolveAutomatic(DARK, () -> dark,
                () -> null, Theme::variant, ThemeSelectionTest::builtIn));
    }

    @Test
    public void usesMatchingLegacyThemeWhenAssignmentIsUnavailable() {
        Theme legacy = new Theme("Legacy night", DARK);
        assertEquals(legacy, ThemeSelection.resolveAutomatic(DARK, () -> null,
                () -> legacy, Theme::variant, ThemeSelectionTest::builtIn));
    }

    @Test
    public void usesBuiltInNightForAbsentOrLightAssignments() {
        Theme light = new Theme("Day", LIGHT);
        assertEquals(builtIn(DARK), ThemeSelection.resolveAutomatic(DARK, () -> null,
                () -> null, Theme::variant, ThemeSelectionTest::builtIn));
        assertEquals(builtIn(DARK), ThemeSelection.resolveAutomatic(DARK, () -> light,
                () -> light, Theme::variant, ThemeSelectionTest::builtIn));
    }

    private static Theme builtIn(ThemeJson.Variant variant) {
        return new Theme("Gruvbox", variant);
    }
}
