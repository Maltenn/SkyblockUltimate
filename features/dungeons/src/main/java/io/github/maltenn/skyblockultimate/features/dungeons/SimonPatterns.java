package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified fallback for joining during Goldor. */
public final class SimonPatterns {
    public static final TextPattern PROGRESS = TextPattern.of("chat.dungeon.p3_progress",
            "^(?<name>[A-Za-z0-9_]{1,16}) (?<kind>activated a terminal|activated a lever|completed a device)"
                    + "! \\((?<done>\\d+)/(?<total>\\d+)\\)$",
            "Bob activated a terminal! (3/7)", "Player1 activated a lever! (2/7)", "Alex completed a device! (1/7)");
    public static final List<TextPattern> ALL = List.of(PROGRESS);

    private SimonPatterns() {}
}
