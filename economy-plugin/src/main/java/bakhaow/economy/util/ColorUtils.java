package bakhaow.economy.util;

import java.awt.Color;

public final class ColorUtils {
    private ColorUtils() {}

    public static String toHex(Color c) {
        if (c == null) return "#FFFFFF";
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }
}

