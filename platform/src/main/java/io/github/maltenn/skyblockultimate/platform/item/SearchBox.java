package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;

/** The one look of the search boxes over chest menus. */
public final class SearchBox {
    public static final int HEIGHT = 16;
    /** Where the text begins, after the search glass. */
    private static final int TEXT = 15;
    /** The painter's own font, so the caret stands right behind the text. */
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private SearchBox() {}

    /**
     * @param hint the key that focuses it, at the right while the box is empty and has room; may be empty
     * @param count shown on the right while there is text, may be empty
     */
    public static void draw(MinecraftPainter painter, Theme theme, int x, int y, int width, String text,
                            boolean focused, String placeholder, String hint, String count) {
        int border = focused ? theme.color(ThemeTokens.ACCENT) : theme.color(ThemeTokens.BORDER);
        if (Surfaces.blocky(theme)) {
            Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, x, y, width, HEIGHT, 0,
                    theme.color(ThemeTokens.SURFACE_SUNKEN) | 0xFF000000);
            painter.strokeRect(x - 1, y - 1, width + 2, HEIGHT + 2, 1, 0,
                    focused ? border : theme.color(ThemeTokens.PIXEL_OUTLINE));
        } else {
            painter.fillRect(x, y, width, HEIGHT, 4, theme.color(ThemeTokens.SURFACE));
            painter.strokeRect(x, y, width, HEIGHT, 1, 4, border);
        }
        float textY = y + 4;
        int left = x + TEXT;
        Marks.glass(painter, x + 5, y + 4.5f, theme.color(focused ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT_MUTED));
        if (text.isEmpty()) {
            if (!focused) {
                painter.text(placeholder, left, textY, 1, theme.color(ThemeTokens.TEXT_MUTED), false, TextShadow.NONE);
                float hintX = x + width - 5 - MEASURE.width(hint, TextStyle.BODY);
                if (!hint.isEmpty() && hintX >= left + MEASURE.width(placeholder, TextStyle.BODY) + 6) {
                    painter.text(hint, hintX, textY, 1, theme.color(ThemeTokens.TEXT_DISABLED), false, TextShadow.NONE);
                }
            }
        } else {
            painter.text(text, left, textY, 1, theme.color(ThemeTokens.TEXT), false, TextShadow.NONE);
            painter.text(count, x + width - 5 - MEASURE.width(count, TextStyle.BODY), textY, 1, theme.color(ThemeTokens.ACCENT_TEXT),
                    false, TextShadow.NONE);
        }
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            painter.fillRect(left + MEASURE.width(text, TextStyle.BODY) + 1, y + 4, 1, 8, 0, theme.color(ThemeTokens.ACCENT));
        }
    }
}
