package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until recorded on the Crimson Isle. */
final class GoldenFishPatterns {
    private GoldenFishPatterns() {}

    static final TextPattern SPAWN = TextPattern.anchored("chat.fishing.golden_spawn", "Golden Fish",
            "^You spot a Golden Fish surface from beneath the lava! ?$",
            "You spot a Golden Fish surface from beneath the lava!",
            "You spot a Golden Fish surface from beneath the lava! ");
    static final TextPattern HOOKED = TextPattern.anchored("chat.fishing.golden_hooked", "Golden Fish",
            "^The Golden Fish escapes your hook but looks weakened\\.$",
            "The Golden Fish escapes your hook but looks weakened.");
    static final TextPattern WEAK = TextPattern.anchored("chat.fishing.golden_weak", "Golden Fish",
            "^The Golden Fish is weak!$", "The Golden Fish is weak!");
    static final TextPattern GONE = TextPattern.anchored("chat.fishing.golden_gone", "Golden Fish",
            "^The Golden Fish swims back beneath the lava\\.{1,3}$",
            "The Golden Fish swims back beneath the lava...", "The Golden Fish swims back beneath the lava.");

    static final List<TextPattern> ALL = List.of(SPAWN, HOOKED, WEAK, GONE);
}
