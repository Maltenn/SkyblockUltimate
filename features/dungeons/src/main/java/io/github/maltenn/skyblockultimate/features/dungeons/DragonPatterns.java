package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class DragonPatterns {
    private DragonPatterns() {}

    /** A dragon died at its statue. Source: OdinLegacy WitherDragons.kt; OBSERVED */
    static final TextPattern ADMITTED = TextPattern.anchored("chat.dungeon.m7.dragon_counted", "[BOSS] Wither King:",
            "^\\[BOSS] Wither King: (?:Oh, this one hurts!|I have more of those\\.|My soul is disposable\\.)$",
            "[BOSS] Wither King: Oh, this one hurts!", "[BOSS] Wither King: I have more of those.",
            "[BOSS] Wither King: My soul is disposable.");
}
