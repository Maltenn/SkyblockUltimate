package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GoldorPatterns {
    private static final String PAD = "[\\s\\p{Co}]*";

    /** Source: Skyblocker GoldorWaypointsManager.java, Odin TerminalsStatus.kt; OBSERVED */
    static final TextPattern GATE = TextPattern.anchored("chat.dungeon.f7.gate_destroyed",
            "The gate has been destroyed", "^\\s*The gate has been destroyed!\\s*$", "The gate has been destroyed!");
    /** Source: Odin TerminalsStatus.kt; OBSERVED */
    static final TextPattern TERMINAL = tag("terminal", "Inactive Terminal");
    /** Source: Odin TerminalsStatus.kt; OBSERVED */
    static final TextPattern DEVICE = tag("device", "Inactive");
    /** Source: Odin TerminalsStatus.kt; OBSERVED */
    static final TextPattern LEVER = tag("lever", "Not Activated");
    static final List<TextPattern> ALL = List.of(GATE, TERMINAL, DEVICE, LEVER);

    private static TextPattern tag(String kind, String text) {
        return TextPattern.of("nametag.dungeon.f7.open_" + kind, PAD + text + PAD, text);
    }

    private GoldorPatterns() {}
}
