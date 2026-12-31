package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;

/**
 * The color of a remembered leather piece in one number: 0xRRGGBB, and above it what else decides whether that color is
 * unusual. Only the item itself knows these, and a wardrobe or a chest keeps no more than a name.
 */
final class PieceColor {
    static final int NONE = -1;
    /** Where the reader of items puts the color of the stack. */
    static final String FIELD = "dyed_color";
    private static final int DYED = 1 << 24;
    /** Black, and obtained after black became a color of its own for Wither armor. */
    private static final int LATE = 1 << 25;
    private static final LocalDate ANY_DAY = LocalDate.of(9999, 1, 1);

    private PieceColor() {}

    static int of(SkyblockItem item) {
        var rgb = item.number(FIELD);
        if (rgb.isEmpty()) return NONE;
        int color = rgb.get().intValue() & 0xFFFFFF;
        if (dyed(item)) color |= DYED;
        if (color == 0 && item.id().contains("WITHER_") && ObtainedDate.read(item, ANY_DAY, ZoneOffset.UTC)
                .filter(when -> !when.date().isBefore(ColorVerdict.BLACK_SINCE)).isPresent()) color |= LATE;
        return color;
    }

    static boolean dyed(SkyblockItem item) {
        return item.attribute("dye_item").filter(dye -> !dye.toString().isBlank()).isPresent();
    }

    static int rgb(int color) { return color & 0xFFFFFF; }
    static boolean dyed(int color) { return (color & DYED) != 0; }
    static boolean late(int color) { return (color & LATE) != 0; }

    /** {@code #1F0030} */
    static String hex(int rgb) {
        return "#" + HexFormat.of().withUpperCase().toHexDigits(rgb & 0xFFFFFF, 6);
    }
}
