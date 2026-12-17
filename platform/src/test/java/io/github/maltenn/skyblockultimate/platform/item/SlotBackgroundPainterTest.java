package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import org.junit.jupiter.api.Test;

class SlotBackgroundPainterTest {
    @Test
    void cachedTokenFollowsThemeAndFallsBackToGameColor() {
        var token = ColorRef.token("rarity_legendary");
        var empty = Theme.builder("empty").build();
        var custom = Theme.builder("custom").color("rarity_legendary", 0x80123456).build();
        assertEquals(0xFFAA00, SlotBackgroundPainter.rgb(empty, token));
        assertEquals(0x123456, SlotBackgroundPainter.rgb(custom, token));
        assertEquals(0xFFAA00, SlotBackgroundPainter.rgb(custom, ColorRef.rgb(0xFFAA00)));
    }

    @Test
    void eachShapeDrawsOncePlusAnOptionalMark() {
        var list = new DrawList();
        var theme = Theme.builder("empty").build();
        for (var shape : SlotBackground.Shape.values()) {
            for (boolean mark : new boolean[]{false, true}) {
                list.clear();
                var background = new SlotBackground(ColorRef.rgb(0xFFAA00), 115, shape, mark);
                SlotBackgroundPainter.draw(list, theme, 4, 5, background);
                assertEquals(mark ? 2 : 1, list.size());
            }
        }
    }
}
