package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Set;

/**
 * How a feature stands with Hypixel's modification rules (docs/research/hypixel-rules.md).
 * There is no rating for automation: such features are not built at all.
 */
@Experimental
public enum RulesRating {
    /** Shows or organises information the player already has. */
    SAFE,
    /** Tolerated in other mods but closer to the line. Off by default and labelled in settings. */
    GREY;

    /**
     * The only {@link #GREY} features that may be on by default, each by name and by Marc's own word
     * (docs/research/hypixel-rules.md, section 5). Most used pets: 2026-12-30, for this one feature.
     */
    private static final Set<String> ON_BY_DEFAULT = Set.of("items.frequent_pets");

    /** Whether a feature with this rating and id may be on for a new user. */
    public boolean mayStartOn(String featureId) {
        return this != GREY || ON_BY_DEFAULT.contains(featureId);
    }
}
