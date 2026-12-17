package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Fallback for joining during Goldor. */
public final class SimonPatterns {
    /** Source: SkyHanni DungeonBossApi.kt; OBSERVED */
    public static final TextPattern PROGRESS = TextPattern.of("chat.dungeon.p3_progress",
            "^(?<name>[A-Za-z0-9_]{1,16}) (?<kind>activated a terminal|activated a lever|completed a device)"
                    + "! \\((?<done>\\d+)/(?<total>\\d+)\\)$",
            "martimavocado activated a lever! (7/7)", "martimavocado completed a device! (3/8)",
            "martimavocado activated a terminal! (4/7)", "Bob activated a terminal! (3/7)", "Player1 activated a lever! (2/7)", "Alex completed a device! (1/7)");
    public static final List<TextPattern> ALL = List.of(PROGRESS);

    private SimonPatterns() {}
}
