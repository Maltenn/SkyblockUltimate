package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.skyblock.RiftRacePatterns;
import java.util.List;

final class RacePatterns {
    /** Source: SkyHanni DeepCavernsGuide.kt (features.mining.deepcavernsguide.notunlocked); OBSERVED, on the map before 0.28 */
    static final TextPattern LOCKED = TextPattern.anchored("chat.world.lift_operator_locked", "Lift Operator",
            "^\\[NPC] Lift Operator: Venture down into the Lapis Quarry to unlock my Lift Menu! *$",
            "[NPC] Lift Operator: Venture down into the Lapis Quarry to unlock my Lift Menu!");
    static final List<TextPattern> ALL = List.of(LOCKED, RiftRacePatterns.START, RiftRacePatterns.FINISH,
            RiftRacePatterns.CANCEL, RiftRacePatterns.AREA);

    private RacePatterns() {}
}
