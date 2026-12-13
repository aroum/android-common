package io.github.aroum.android.common;

import java.util.regex.Pattern;

public final class ThemeColors {
    private static final Pattern RGB_HEX = Pattern.compile("#[0-9a-fA-F]{6}");

    private ThemeColors() {}

    public static boolean isRgbHex(Object value) {
        return value instanceof String && RGB_HEX.matcher((String) value).matches();
    }
}
