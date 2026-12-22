package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SlayerCleanupPatterns {
    /** Source: Skyblocker EntityRenderDispatcherMixin.java (hideSvenPupNametag); OBSERVED */
    static final TextPattern PUP = TextPattern.of("mob.combat.sven_pup", "Sven Pup", "Sven Pup");
    static final List<TextPattern> ALL = List.of(PUP);

    private SlayerCleanupPatterns() {}
}
