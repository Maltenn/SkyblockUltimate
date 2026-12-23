package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain, whole Abiphone lines. Only Hoppity's header has reference evidence. */
@Experimental
public final class AbiphonePatterns {
    private AbiphonePatterns() {}

    public static final TextPattern HOPPITY = TextPattern.anchored("chat.abiphone.hoppity", "✆ Hoppity ✆",
            "✆ (?<caller>Hoppity) ✆.*", "✆ Hoppity ✆ ");
    public static final TextPattern OTHER = TextPattern.anchored("chat.abiphone.other", "✆",
            "✆ (?!Hoppity ✆)(?<caller>[\\p{L}0-9][\\p{L}0-9'. -]{0,47}) ✆.*", "✆ Maddox ✆ ");
    public static final TextPattern PICKUP = TextPattern.anchored("chat.abiphone.hoppity_pickup", "[NPC] Hoppity:",
            "\\[NPC] Hoppity: ✆ What's up, .*\\?\\s*", "[NPC] Hoppity: ✆ What's up, oBlazin?");
}
