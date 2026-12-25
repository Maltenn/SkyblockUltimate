package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TarantulaPatterns {
    private static final String BLOCKED =
            "You need to kill the Broodfather's hatchlings before it can be damaged again!";

    /** Source: SkyHanni SlayerSpiderFeatures.kt; OBSERVED */
    static final TextPattern HATCHLINGS = TextPattern.anchored("chat.combat.tarantula_hatchlings",
            "You need to kill", BLOCKED, BLOCKED);

    /** Source: recording 2026-12-17 (not committed), SkyHanni SpiderEggSacHighlighter.kt; VERIFIED */
    static final TextPattern SHOOT = TextPattern.of("mob.combat.tarantula_sac_shoot",
            "(?i)SHOOT ME!", "SHOOT ME!", "Shoot me!");

    /** Source: recording 2026-12-17 (not committed), SkyHanni SpiderEggSacHighlighter.kt (slayer.spider.eggsac.timer); VERIFIED */
    static final TextPattern TIMER = TextPattern.of("mob.combat.tarantula_sac_timer",
            "(?<seconds>[0-9]+)s (?<count>[0-9]+)/(?<of>[0-9]+)", "15s 6/6", "5s 1/3", "12s 3/4");

    static final List<TextPattern> ALL = List.of(HATCHLINGS, SHOOT, TIMER);

    private TarantulaPatterns() {}
}
