package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import org.junit.jupiter.api.Test;

class ServerColorsTest {
    private final Theme theme = Themes.MODERN;

    @Test
    void namedColoursKeepTheirMeaningInTunedValues() {
        assertEquals(theme.color(ThemeTokens.RARITY_LEGENDARY) & 0xFFFFFF,
                ServerColors.map(0xFFAA00, theme, ServerColors.Where.TOOLTIP));
        assertEquals(theme.color(ThemeTokens.RARITY_RARE) & 0xFFFFFF,
                ServerColors.map(0x5555FF, theme, ServerColors.Where.CHAT));
        assertEquals(theme.color(ThemeTokens.MC_YELLOW) & 0xFFFFFF,
                ServerColors.map(0xFFFF55, theme, ServerColors.Where.TOOLTIP));
        assertEquals(theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF,
                ServerColors.map(0x000000, theme, ServerColors.Where.TOOLTIP));
    }

    @Test
    void darkGrayDependsOnTheSurface() {
        assertEquals(theme.color(ThemeTokens.TEXT_MUTED) & 0xFFFFFF,
                ServerColors.map(0x555555, theme, ServerColors.Where.TOOLTIP));
        assertEquals(theme.color(ThemeTokens.HUD_LABEL) & 0xFFFFFF,
                ServerColors.map(0x555555, theme, ServerColors.Where.HUD));
        assertEquals(theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF,
                ServerColors.map(0x555555, theme, ServerColors.Where.CHAT));
    }

    @Test
    void otherColoursAreLeftAlone() {
        assertEquals(0x123456, ServerColors.map(0x123456, theme, ServerColors.Where.TOOLTIP));
        assertEquals(-1, ServerColors.code(0x123456));
    }

    @Test
    void everyCodeIsReadableOnTheTooltip() {
        int background = theme.color(ThemeTokens.TOOLTIP_BACKGROUND) | 0xFF000000;
        for (int code = 0; code < 16; code++) {
            int mapped = ServerColors.map(ServerColors.vanilla(code), theme, ServerColors.Where.TOOLTIP);
            double ratio = Contrast.ratio(0xFF000000 | mapped, background);
            assertTrue(ratio >= 4.5, "code " + Integer.toHexString(code) + " measures " + ratio);
        }
    }
}
