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
    public static final List<String> ANSI_SLOTS = ThemeColors.ANSI_SLOTS;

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
        for (Variant variant : ansiVariants(root)) readAnsi(root, variant);
        return root;
    }

    public static JSONObject validateAnsi(JSONObject root) throws JSONException {
        themeName(root, null);
        for (Variant variant : ansiVariants(root)) readAnsi(root, variant);
        return root;
    }

    /** Normalizes an imported ANSI theme while retaining the caller's name fallback. */
    public static JSONObject normalizeAnsi(String text, String fallbackName) throws JSONException {
        return normalizeAnsi(new JSONObject(text), fallbackName);
    }

    public static JSONObject normalizeAnsi(JSONObject root, String fallbackName) throws JSONException {
        String name = themeName(root, fallbackName);
        JSONObject normalized = new JSONObject().put("name", name);
        List<Variant> present = ansiVariants(root);
        for (Variant variant : Arrays.asList(Variant.DARK, Variant.LIGHT)) {
            if (!present.contains(variant)) continue;
            JSONObject colors = root.getJSONObject(variant.key());
            normalized.put(variant.key(),
                    new JSONObject(ThemeColors.normalizeAnsi(colors.length(), colors::opt)));
        }
        return normalized;
    }

    private static String themeName(JSONObject root, String fallbackName) {
        Object raw = root.opt("name");
        if (raw != null && !(raw instanceof String)) {
            throw new IllegalArgumentException("Invalid theme name");
        }
        String name = raw == null ? "" : (String) raw;
        name = fallbackName == null ? name.trim() : trimWhitespace(name);
        if (name.length() > 80) throw new IllegalArgumentException("Invalid theme name");
        if (!name.isEmpty() || fallbackName == null) return name;
        String fallback = trimWhitespace(fallbackName);
        return fallback.isEmpty() ? "Custom theme" : fallback.substring(0, Math.min(80, fallback.length()));
    }

    private static String trimWhitespace(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isWhitespace(text.charAt(start))) start++;
        while (start < end && isWhitespace(text.charAt(end - 1))) end--;
        return text.substring(start, end);
    }

    private static boolean isWhitespace(char value) {
        return Character.isWhitespace(value) || Character.isSpaceChar(value);
    }

    private static List<Variant> ansiVariants(JSONObject root) throws JSONException {
        List<Variant> variants = readVariants(root);
        if (variants.isEmpty()) throw new IllegalArgumentException("An ANSI theme needs a light or dark palette");
        return variants;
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

    /** Returns the requested palette when present, leaving fallback policy to the caller. */
    public static int[] readAnsiIfPresent(JSONObject root, Variant variant) throws JSONException {
        return root.has(variant.key()) ? readAnsi(root, variant) : null;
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
