package io.github.aroum.android.common;

import java.util.function.Function;
import java.util.function.Supplier;

/** Selects a stored theme for an automatic day or night mode. */
public final class ThemeSelection {
    private ThemeSelection() {}

    /**
     * Resolves the assignment for the requested mode, then its legacy assignment, then
     * its built-in theme. A missing or mismatched assignment never selects the opposite mode.
     */
    public static <T> T resolveAutomatic(ThemeJson.Variant requested, Supplier<T> assigned,
                                         Supplier<T> legacy, Function<T, ThemeJson.Variant> variantOf,
                                         Function<ThemeJson.Variant, T> builtIn) {
        T choice = assigned.get();
        if (choice != null && variantOf.apply(choice) == requested) return choice;

        T legacyChoice = legacy.get();
        if (legacyChoice != null && variantOf.apply(legacyChoice) == requested) return legacyChoice;

        return builtIn.apply(requested);
    }
}
