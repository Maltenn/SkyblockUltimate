package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Bow lore lines. The domain catalogue owns registration. */
@Experimental
public final class BowPatterns {
    private BowPatterns() {}

    /** The whole line, after removing colour codes. Source: Skysoft ShortbowCooldownHider.kt, live recording 2026-12-14; VERIFIED */
    public static final TextPattern INSTANT = TextPattern.of("item.lore.shortbow",
            "Shortbow: Instantly shoots!", "Shortbow: Instantly shoots!");
}
