package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MirrorPatterns {
    private MirrorPatterns() {}

    /** Source: SkyHanni RiftLavaMazeParkour.kt (chat reset); OBSERVED */
    static final TextPattern LAVA = TextPattern.anchored("chat.rift.lava_maze_fail", "OOFED",
            "\\s*EEK!\\s+THE\\s+LAVA\\s+OOFED\\s+YOU[!.]?\\s*", "EEK! THE LAVA OOFED YOU!");

    /** Source: SkyHanni RiftUpsideDownParkour.kt (chat reset), Fandom Mirrorverse; OBSERVED */
    static final TextPattern UPSIDE = TextPattern.anchored("chat.rift.upside_down_fail", "OOFED",
            "\\s*OH\\s+NO!\\s+THE\\s+LAVA\\s+OOFED\\s+YOU\\s+BACK\\s+TO\\s+THE\\s+START[!.]?\\s*",
            "OH NO! THE LAVA OOFED YOU BACK TO THE START!");

    static final List<TextPattern> ALL = List.of(LAVA, UPSIDE);
}
