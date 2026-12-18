package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FlowstatePatterns {
    private FlowstatePatterns() {}

    /** Source: SkyHanni data/MiningApi.kt; OBSERVED. Singular is our extension. */
    static final TextPattern RESULT = TextPattern.anchored("chat.mining.pickobulus_result",
            "Your Pickobulus destroyed ", "Your Pickobulus destroyed (?<count>[0-9]+(?:[,.][0-9]{3})*) blocks?!",
            "Your Pickobulus destroyed 140 blocks!");
}
