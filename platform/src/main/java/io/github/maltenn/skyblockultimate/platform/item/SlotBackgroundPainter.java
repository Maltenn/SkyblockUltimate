package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Resolve colours at draw time so cached backgrounds follow theme changes immediately. */
final class SlotBackgroundPainter {
    private static final Map<Id, Integer> GAME_COLORS = new HashMap<>();

    static {
        for (Rarity rarity : Rarity.values()) {
            GAME_COLORS.put(Id.of("rarity_" + rarity.name().toLowerCase(Locale.ROOT)), rarity.rgb());
        }
    }

    private SlotBackgroundPainter() {
    }

    static int rgb(Theme theme, ColorRef color) {
        if (color instanceof ColorRef.Token token && !theme.defines(token.token())) {
            Integer fallback = GAME_COLORS.get(token.token());
            if (fallback != null) {
                return fallback;
            }
        }
        return theme.color(color) & 0xFFFFFF;
    }

    static void draw(Painter painter, Theme theme, int x, int y, SlotBackground background) {
        int rgb = rgb(theme, background.color());
        int tint = (background.alpha() << 24) | rgb;
        switch (background.shape()) {
            case SQUARE -> painter.fillRect(x, y, 16, 16, Surfaces.round(theme, 2), tint);
            case CIRCLE -> painter.fillRect(x, y, 16, 16, 8, tint);
            case OUTLINE -> painter.strokeRect(x, y, 16, 16, 1, Surfaces.round(theme, 2), tint);
            case FLOOR -> painter.fillGradient(x, y, 16, 16, 0, rgb, rgb, 0.4f, tint);
        }
        if (background.mark()) {
            painter.fillRect(x + 13, y, 3, 3, Surfaces.round(theme, 1.5f), 0xFF000000 | rgb);
        }
    }
}
