package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Player envelopes only. The coordinate syntax belongs to the player, not the server. */
public final class ChatCoordPatterns {
    private static final String PREFIX = "(?:[^\\w\\s\\[\\]] )?(?:(?!\\[(?:NPC|BOSS)])\\[[^\\[\\]]+] ){0,3}";
    private static final String USER = "[A-Za-z0-9_]{1,16}";
    private static final String PLAYER = PREFIX + "(?<sender>" + USER + ")";
    /** After the name: profile type (SkyHanni PlayerChatManager.kt) or Crimson Isle faction (Odin TemporaryWaypoints.kt). */
    private static final String BADGE = "(?: [\\p{S}ቾ])?";
    private static final String BODY = ": (?<message>.+)";

    /** Source: SkyHanni PlayerChatManager.kt, SkyHanni RareMobWaypointShare.kt, SkyHanni VanquisherWaypointShare.kt; OBSERVED */
    public static final TextPattern CHANNEL = TextPattern.anchored("chat.world.channel_message", " > ",
            "(?<channel>Party|Guild|Officer|Co-op) > " + PREFIX
                    + "(?<sender>" + USER + "(?: " + USER + ")?)" + BADGE + "(?: \\[[^\\[\\]]+])?" + BODY,
            "Party > [MVP+] itsseth3: x: 100 y: 90 z: 10 | Vanquisher",
            "Party > User Name: x: 2.3, y: 4.5, z: -6.7",
            "Party > [MVP+] lrg89: peee", "Party > nea89o: peee", "Co-op > nea89o: hallooooo",
            "Guild > [MVP+] infave [Em]: CEMENT DRINKERS INCORPORATED",
            "Guild > ⚔ [MVP++] RealBacklight: !warp", "Guild > [MVP+] lrg89 [Iron]: h",
            "Guild > [MVP+] B2Square1 [IRON]: 700 to go", "Guild > [MVP++] Throwpo [IRON]: bat pet clueless",
            "Party > [MVP+] _088: x: 86, y: 73, z: -29 I dug up an inquisitor come over here!",
            "Party > [MVP++] scaryron: x: -67, y: 75, z: 116 | Minos Inquisitor spawned at [ ⏣ Mountain ]!",
            "Party > [MVP+] Throwpo: x: -144, y: 59, z: -119 | Sphinx",
            "Party > UserName: A MINOS INQUISITOR has spawned near [Foraging Island ] at Coords 1 2 -3",
            "Party > [MVP+] Alice: 12 70 -30", "Co-op > Bob: boss at 120 72 -45",
            "Guild > [VIP] Carol [Officer]: x: 12, y: 70, z: -30", "Officer > Dan: [12 70 -30]",
            "Party > [MVP+] Player1 ቾ: x: 100 y: 90 z: 10 | Vanquisher");
    // "From stash: Pufferfish" is a stash pickup line, not a whisper (SkyHanni REGEX-FAIL).
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    public static final TextPattern PRIVATE = TextPattern.anchored("chat.world.private_message", "From ",
            "From (?!stash: )" + PLAYER + BODY, "From nea89o: hiii", "From [MVP+] Eisengolem: Boop!",
            "From [MVP+] Alice: 12 70 -30", "From Bob: (12, 70, -30)");
    /** Source: SkyHanni PlayerChatManager.kt, SkyHanni VanquisherWaypointShare.kt, SBO WaypointManager.kt; OBSERVED */
    public static final TextPattern PUBLIC = TextPattern.anchored("chat.world.public_message", ": ",
            "(?:\\[\\d+] |(?!Server:)(?=[^:]+: (?:(?:\\[SBO] )?[xX]\\s*[:=]|A MINOS INQUISITOR )))" + PLAYER + BADGE + BODY,
            "[MVP+] Alice: x: 12, y: 70, z: -30", "Bob: [SBO] x: 12, y: 70, z: -30",
            "[MVP+] itsseth3: x: -10 y: 30 z: 22 | Vanquisher",
            "[58] nea89o: haiiiii", "[266] ♫ [MVP+] lrg89: a", "[302] ♫ [MVP+] lrg89: problematic",
            "[233] ✿ [VIP] dawnbound: thats not mine too",
            "[323] [MVP+] xatarna: can somebody get these beggars out of here",
            "[287] ♲ [MVP+] Alice: 12 70 -30", "[15] Bob: x=12 y=70 z=-30",
            "[MVP+] Player1 ⚒: x: -10 y: 30 z: 22 | Vanquisher", "[179] [MVP+] Player1 ♲: 12 70 -30");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern FORMAT = TextPattern.of("chat.world.coord_format", "§.?", "§a", "§");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern SPACE = TextPattern.of("chat.world.coord_space", "\\s+", " ", "  ");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern EDGE = TextPattern.of("chat.world.coord_edge",
            "(?i)^(?:[ |:,@-]|at\\b)+|(?:[ |:,@-]|\\bat)+$", " at ", " | ");
    /** Source: SkyHanni RareMobWaypointShare.kt; OBSERVED */
    static final TextPattern INQUISITOR = TextPattern.of("chat.world.inquisitor_coords",
            "A MINOS INQUISITOR has spawned near \\[(?<area>[^]]*)] at Coords "
                    + "(?<x>-?\\d+(?:\\.\\d+)?) (?<y>-?\\d+(?:\\.\\d+)?) (?<z>-?\\d+(?:\\.\\d+)?)",
            "A MINOS INQUISITOR has spawned near [Foraging Island ] at Coords 1 2 -3");
    /** Source: SBO WaypointManager.kt; OBSERVED */
    static final TextPattern SBO = TextPattern.of("chat.world.sbo_coords",
            "\\[SBO] (?<body>x: .+)", "[SBO] x: 12, y: 70, z: -30 | Hub");
    public static final List<TextPattern> ALL = List.of(CHANNEL, PRIVATE, PUBLIC);

    private ChatCoordPatterns() {}
}
