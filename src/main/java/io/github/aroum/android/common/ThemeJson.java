package io.github.aroum.android.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

/** Reads color objects from ANSI palettes and application-specific theme schemas. */
public final class ThemeJson {
    public static final List<String> ANSI_SLOTS = Collections.unmodifiableList(Arrays.asList(
            "black", "red", "green", "yellow", "blue", "magenta", "cyan", "white",
            "bright_black", "bright_red", "bright_green", "bright_yellow",
            "bright_blue", "bright_magenta", "bright_cyan", "bright_white"));

    private ThemeJson() {}

    public enum Variant {
        LIGHT("light"), DARK("dark");

        private final String key;

        Variant(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }
    }

    /** Reads an ANSI JSON object. Callers apply their own name and file-size rules. */
    public static JSONObject parseAnsi(String text) throws JSONException {
        JSONObject root = new JSONObject(text);
        if (!root.has("light") && !root.has("dark")) {
            throw new IllegalArgumentException("An ANSI theme needs a light or dark palette");
        }
        for (Variant variant : Variant.values()) {
            if (root.has(variant.key())) readAnsi(root, variant);
        }
        return root;
    }

    /** Returns RGB values in ANSI slot order. The upper byte is zero. */
    public static int[] readAnsi(JSONObject root, Variant variant) throws JSONException {
        JSONObject palette = root.getJSONObject(variant.key());
        if (palette.length() != ANSI_SLOTS.size()) {
            throw new IllegalArgumentException("Expected exactly 16 ANSI colors");
        }
        int[] rgb = new int[ANSI_SLOTS.size()];
        for (int i = 0; i < rgb.length; i++) {
            rgb[i] = readRgb(palette, ANSI_SLOTS.get(i));
        }
        return rgb;
    }

    public static Variant selectAnsiVariant(JSONObject root, Variant preferred) {
        if (root.has(preferred.key())) return preferred;
        Variant fallback = preferred == Variant.LIGHT ? Variant.DARK : Variant.LIGHT;
        if (root.has(fallback.key())) return fallback;
        throw new IllegalArgumentException("An ANSI theme needs a light or dark palette");
    }

    /** Validates required roles and all additional color values. */
    public static void validateRoles(JSONObject colors, Set<String> requiredRoles) throws JSONException {
        for (String role : requiredRoles) readRgb(colors, role);
        for (Iterator<String> keys = colors.keys(); keys.hasNext();) {
            String key = keys.next();
            if (!requiredRoles.contains(key)) readRgb(colors, key);
        }
    }

    /** Reads the present light and dark objects in that order. */
    public static List<Variant> readVariants(JSONObject root) throws JSONException {
        List<Variant> variants = new ArrayList<>(2);
        for (Variant variant : Variant.values()) {
            if (root.has(variant.key())) {
                root.getJSONObject(variant.key());
                variants.add(variant);
            }
        }
        return Collections.unmodifiableList(variants);
    }

    private static int readRgb(JSONObject colors, String key) throws JSONException {
        Object value = colors.get(key);
        if (!ThemeColors.isRgbHex(value)) {
            throw new IllegalArgumentException("Invalid RGB color: " + key);
        }
        return Integer.parseInt(((String) value).substring(1), 16);
    }
}
