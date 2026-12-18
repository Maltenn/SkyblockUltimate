package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class RevenantPatterns {
    /** Source: SkyHanni DamageIndicatorManager.kt; OBSERVED */
    static final TextPattern BOOM = TextPattern.of("mob.combat.atoned_boom", "Boom!", "Boom!");
    static final List<TextPattern> ALL = List.of(BOOM);
}
