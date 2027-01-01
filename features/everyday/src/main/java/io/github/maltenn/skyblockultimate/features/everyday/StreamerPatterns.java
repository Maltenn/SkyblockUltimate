package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class StreamerPatterns {
    private StreamerPatterns() {}

    // mega is shape only (SkyHanni HypixelData.kt). No recorded example yet.
    private static final String ID = "(?<server>(?:mini|mega|[mM])\\d+[A-Z]*)";

    /**
     * Source: Recording 2026-12-14_09-51-05, SkyHanni DungeonApi.kt room, MiningApi.kt mineshaftRoomId;
     * VERIFIED without a room, OBSERVED with one
     */
    static final TextPattern SIDEBAR = TextPattern.of("streamer.sidebar_server",
            "(?<date>[0-9/]+) (?<server>[mM]\\w+)(?: +(?<room>[\\w,-]+))?",
            "12/14/26 m1A", "11/15/24 m10DH", "01/02/27 M24B", "12/14/26 m115BD",
            "12/14/26 m13DV", "12/14/26 m70CE", "12/14/26 m74K", "11/15/24 m4F 830,-420",
            "12/24/26 m12A JASP_1");
    /** Source: SkyHanni ServerRestartTitle.kt; OBSERVED */
    static final TextPattern CLOSING = TextPattern.of("streamer.sidebar_closing",
            "Server closing: (?<time>\\d+:\\d+) ?" + ID, "Server closing: 03:11 m77A");
    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern TAB = TextPattern.of("streamer.tab_server", "Server: " + ID,
            "Server: mini12A", "Server: mini12AB", "Server: mini1A", "Server: mini115BD",
            "Server: mini13DV", "Server: mini18H", "Server: mini4CH");
    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern SENDING = TextPattern.of("streamer.chat_sending", "Sending to server " + ID + "\\.\\.\\.",
            "Sending to server mini123A...", "Sending to server mini189AV...", "Sending to server mini70CE...");
    /** Source: SkyHanni ChatFilter.kt; OBSERVED. The server right after "Hub": Marc's recordings of 2026-12-30. */
    static final TextPattern REQUEST = TextPattern.of("streamer.chat_request_join",
            "Request join for (?:Dungeon )?Hub (?:#\\d+ ?)?\\(?(?:" + ID + "\\)?)?\\.\\.\\.",
            "Request join for Hub #12 (mini123A)...", "Request join for Hub mini123A...", "Request join for Dungeon Hub #1...");
    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern TOKEN = TextPattern.of("streamer.server_token", "\\b" + ID + "\\b",
            "mini123A", "mini70CE", "m115BD", "m77A", "m4F");

    private static final String NUMBER = "-?\\d+(?:\\.\\d+)?";
    private static final String GAP = "(?:,\\s+|\\s+)";
    /** Source: SkyHanni RareMobWaypointShare.kt, VanquisherWaypointShare.kt, SBO WaypointManager.kt; OBSERVED */
    static final TextPattern COORDS = TextPattern.of("streamer.coords",
            "(?i)(?<![\\w.,:/-])(?:x\\s*[:=]\\s*)?(?<x>" + NUMBER + ")" + GAP
                    + "(?:y\\s*[:=]\\s*)?(?<y>" + NUMBER + ")" + GAP
                    + "(?:z\\s*[:=]\\s*)?(?<z>" + NUMBER + ")(?![\\w/:]|[.,]\\d)",
            "x: 100 y: 90 z: 10", "x: 2.3, y: 4.5, z: -6.7", "x: 86, y: 73, z: -29",
            "x: -67, y: 75, z: 116", "12 70 -30", "120 72 -45", "12, 70, -30", "x=12 y=70 z=-30",
            "x: 12, y: 70, z: -30", "1 2 -3");

    // ProfileIcons can insert a badge. ChatLayoutPlan can shorten or omit the channel,
    // reorder the name, and strip level brackets before wrapping.
    private static final String BODY = "(?: [♲Ⓑ☀⚒ቾ])?: (?<message>.+)";
    private static final String LAYOUT = "(?!(?:Server|From stash|SB Level): )(?!(?:[^:]*\\[(?:NPC|BOSS)]))"
            + "(?:[A-Za-z0-9_]{1,16}|\\[[^:\\[\\]]+]|[^\\w\\s:])"
            + "(?: (?:[A-Za-z0-9_]{1,16}|\\[[^:\\[\\]]+]|[^\\w\\s:])){0,7}";

    /** Source: SkyHanni PlayerChatManager.kt, SkyHanni RareMobWaypointShare.kt, SkyHanni VanquisherWaypointShare.kt; OBSERVED */
    static final TextPattern CHANNEL = TextPattern.anchored("streamer.chat_channel", "> ",
            "(?<channel>Party|Guild|Officer|Co-op|[PGOC]) ?> " + LAYOUT + BODY,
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
            "Guild > [VIP] Carol [Officer]: x: 12, y: 70, z: -30", "Officer > Dan: [12 70 -30]");
    // "From stash: Pufferfish" is a stash pickup line, not a whisper (SkyHanni REGEX-FAIL).
    /** Source: SkyHanni PlayerChatManager.kt; OBSERVED */
    static final TextPattern PRIVATE = TextPattern.anchored("streamer.chat_private", ": ",
            "(?:From|To) (?!stash: )" + LAYOUT + BODY, "From nea89o: hiii", "From [MVP+] Eisengolem: Boop!",
            "From [MVP+] Alice: 12 70 -30", "From Bob: (12, 70, -30)");
    /** Source: SkyHanni PlayerChatManager.kt, SkyHanni VanquisherWaypointShare.kt, SBO WaypointManager.kt; OBSERVED */
    static final TextPattern PUBLIC = TextPattern.anchored("streamer.chat_public", ": ",
            "(?:\\[\\d+] " + LAYOUT + "|(?=[^:]+: (?:.*\\b(?:mini|mega|[mM])\\d|.*\\d,? (?:[yY][:=] ?)?-?\\d))" + LAYOUT + ")" + BODY,
            "[MVP+] Alice: x: 12, y: 70, z: -30", "Bob: [SBO] x: 12, y: 70, z: -30",
            "[MVP+] itsseth3: x: -10 y: 30 z: 22 | Vanquisher",
            "[58] nea89o: haiiiii", "[266] ♫ [MVP+] lrg89: a", "[302] ♫ [MVP+] lrg89: problematic",
            "[233] ✿ [VIP] dawnbound: thats not mine too",
            "[323] [MVP+] xatarna: can somebody get these beggars out of here",
            "[287] ♲ [MVP+] Alice: 12 70 -30", "[15] Bob: x=12 y=70 z=-30");

    static final List<TextPattern> ALL = List.of(SIDEBAR, CLOSING, TAB, SENDING, REQUEST,
            CHANNEL, PRIVATE, PUBLIC, COORDS, TOKEN);
}
