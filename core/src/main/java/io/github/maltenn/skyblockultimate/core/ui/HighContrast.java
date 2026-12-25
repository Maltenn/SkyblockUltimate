package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Our themes while the game's own High Contrast option is on (docs/accessibility.md): quiet text as bright as the
 * main text, clear borders and solid HUD cards. A HUD without cards stays without them.
 */
public final class HighContrast {
    private HighContrast() {
    }

    /** This theme in high contrast, or the theme itself while the option is off. */
    public static Theme apply(Theme theme, boolean on) {
        if (!on) {
            return theme;
        }
        Map<Id, Integer> colors = new LinkedHashMap<>();
        int text = theme.color(ThemeTokens.TEXT);
        for (String quiet : new String[] {"text_secondary", "text_muted", "hud_label"}) {
            colors.put(Id.of(quiet), text);
        }
        int secondary = theme.color(ThemeTokens.TEXT_SECONDARY);
        colors.put(Id.of("text_disabled"), theme.color(ThemeTokens.TEXT_MUTED));
        colors.put(Id.of("border"), secondary);
        colors.put(Id.of("divider"), theme.color(ThemeTokens.TEXT_MUTED));
        int card = theme.color(ThemeTokens.HUD_BACKGROUND);
        if (card >>> 24 != 0) {
            colors.put(Id.of("hud_background"), card | 0xFF000000);
            colors.put(Id.of("hud_border"), secondary);
        }
        return theme.derive(Id.of("contrast_" + theme.id().value()), colors, Map.of());
    }
}
