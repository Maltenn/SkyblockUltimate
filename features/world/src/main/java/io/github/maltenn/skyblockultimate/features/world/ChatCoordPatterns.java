package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Player envelopes only. The coordinate syntax belongs to the player, not the server. */
public final class ChatCoordPatterns {
    private static final String PLAYER = "(?!\\[(?:NPC|BOSS)])(?:\\[[^\\[\\]]+] )?(?<sender>[A-Za-z0-9_]{1,16})";
    private static final String BODY = ": (?<message>.+)";

    public static final TextPattern CHANNEL = TextPattern.anchored("chat.world.channel_message", " > ",
            "(?<channel>Party|Guild|Officer|Co-op) > " + PLAYER + "(?: \\[[^\\[\\]]+])?" + BODY,
            "Party > [MVP+] Alice: 12 70 -30", "Co-op > Bob: boss at 120 72 -45",
            "Guild > [VIP] Carol [Officer]: x: 12, y: 70, z: -30", "Officer > Dan: [12 70 -30]");
    public static final TextPattern PRIVATE = TextPattern.anchored("chat.world.private_message", "From ",
            "From " + PLAYER + BODY, "From [MVP+] Alice: 12 70 -30", "From Bob: (12, 70, -30)");
    public static final TextPattern PUBLIC = TextPattern.anchored("chat.world.public_message", "] ",
            "\\[\\d+] (?:[^\\s\\[\\]] )?" + PLAYER + BODY,
            "[287] ♲ [MVP+] Alice: 12 70 -30", "[15] Bob: x=12 y=70 z=-30");
    public static final List<TextPattern> ALL = List.of(CHANNEL, PRIVATE, PUBLIC);

    private ChatCoordPatterns() {}
}
