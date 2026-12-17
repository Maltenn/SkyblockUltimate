package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class KuudraDangerPatterns {
    private KuudraDangerPatterns() {}

    // Unverified until a Dropship tag is recorded.
    static final TextPattern DROPSHIP = TextPattern.of("mob.combat.kuudra_dropship",
            "(?i)^(?:Kuudra )?Dropship$", "Dropship", "Kuudra Dropship");
}
