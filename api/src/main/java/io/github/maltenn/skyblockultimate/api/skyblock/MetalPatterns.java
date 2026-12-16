package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared by the evidence catalog and the Crystal Hollows chat listener. */
@Experimental
public final class MetalPatterns {
    public static final TextPattern FOUND = TextPattern.anchored("chat.mining.metal_found", "Metal Detector",
            "You found .+ with your Metal Detector!", "You found Gemstone Powder with your Metal Detector!");

    private MetalPatterns() {}
}
