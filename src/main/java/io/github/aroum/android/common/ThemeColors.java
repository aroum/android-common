package io.github.aroum.android.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntToDoubleFunction;
import java.util.regex.Pattern;

public final class ThemeColors {
    private static final Pattern RGB_HEX = Pattern.compile("#[0-9a-fA-F]{6}");

    public static final List<String> ANSI_SLOTS = Collections.unmodifiableList(Arrays.asList(
            "black", "red", "green", "yellow", "blue", "magenta", "cyan", "white",
            "bright_black", "bright_red", "bright_green", "bright_yellow",
            "bright_blue", "bright_magenta", "bright_cyan", "bright_white"));

    private ThemeColors() {}

    /** Returns a normalized RGB palette in ANSI slot order. */
    public static Map<String, String> normalizeAnsi(int size, Function<String, ?> lookup) {
        if (size != ANSI_SLOTS.size()) {
            throw new IllegalArgumentException("Expected exactly 16 ANSI colors");
        }
        Map<String, String> normalized = new LinkedHashMap<>();
        for (String slot : ANSI_SLOTS) {
            Object value = lookup.apply(slot);
            if (!isRgbHex(value)) {
                throw new IllegalArgumentException("Invalid ANSI color: " + slot);
            }
            normalized.put(slot, ((String) value).toLowerCase(Locale.ROOT));
        }
        return normalized;
    }

    /** Selects the highest-scoring color, with ties resolved in candidate order. */
    public static int mostContrasting(IntToDoubleFunction contrast, int first, int... others) {
        int best = first;
        double bestScore = contrast.applyAsDouble(first);
        for (int color : others) {
            double score = contrast.applyAsDouble(color);
            if (score > bestScore) {
                best = color;
                bestScore = score;
            }
        }
        return best;
    }

    /** Adjusts RGB channels relative to the contrast between two palette colors. */
    public static int shiftByContrast(int base, int black, int white, int[] offsets, int[] span) {
        int color = 0xff000000;
        for (int channel = 0; channel < 3; channel++) {
            int shift = (2 - channel) * 8;
            int contrast = ((white >>> shift) & 255) - ((black >>> shift) & 255);
            int value = ((base >>> shift) & 255)
                    + Math.round(contrast * (offsets[channel] / (float) span[channel]));
            color |= Math.max(0, Math.min(255, value)) << shift;
        }
        return color;
    }

    public static boolean isRgbHex(Object value) {
        return value instanceof String && RGB_HEX.matcher((String) value).matches();
    }
}
