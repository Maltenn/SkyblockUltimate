package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * How a feature stands with Hypixel's modification rules (docs/research/hypixel-rules.md).
 * There is no rating for automation: such features are not built at all.
 */
@Experimental
public enum RulesRating {
    /** Shows or organises information the player already has. */
    SAFE,
    /** Tolerated in other mods but closer to the line. Off by default and labelled in settings. */
    GREY
}
