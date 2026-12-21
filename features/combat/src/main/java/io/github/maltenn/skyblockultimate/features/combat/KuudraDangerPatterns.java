package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraDangerPatterns {
    private KuudraDangerPatterns() {}

    // The skysoft bestiary data names a "Dropship" mob family, but no reference reads its name tag.
    /** Source: no reference; UNVERIFIED */
    static final TextPattern DROPSHIP = TextPattern.of("mob.combat.kuudra_dropship",
            "(?i)^(?:Kuudra )?Dropship$", "Dropship", "Kuudra Dropship");
}
