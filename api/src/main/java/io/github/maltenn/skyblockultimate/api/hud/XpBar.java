package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;

/**
 * What the game's own experience bar shows in place of vanilla experience. While {@link #VALUE} is
 * published the platform draws this level and fill with the game's sprites; cleared, or where the
 * hook is not available, the bar shows vanilla experience.
 *
 * @param level the number over the bar, 1 or more
 * @param progress how full the bar is, 0 to 1
 */
@Experimental
public record XpBar(int level, float progress) {
    public static final ValueKey<XpBar> VALUE = ValueKey.of("hud.xp_bar", XpBar.class);

    public XpBar {
        if (level < 1) throw new IllegalArgumentException("level must be positive");
        progress = Float.isNaN(progress) ? 0 : Math.clamp(progress, 0, 1);
    }
}
