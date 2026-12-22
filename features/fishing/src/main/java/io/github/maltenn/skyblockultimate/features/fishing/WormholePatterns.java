package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class WormholePatterns {
    private WormholePatterns() {}

    /** Source: Feesh WormholeGoneAlert.kt WORMHOLE_GONE_MESSAGE; OBSERVED */
    static final TextPattern CLOSED = TextPattern.anchored("fishing.wormhole.closed", "Your Wormhole",
            "^Your Wormhole closed up\\.{3}$", "Your Wormhole closed up...");
}
