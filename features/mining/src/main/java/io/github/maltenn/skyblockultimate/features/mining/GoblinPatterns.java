package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class GoblinPatterns {
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern EVENT_NAME = TextPattern.anchored("sidebar.mining.event_name", "Event: ",
            "Event: (?<event>[A-Z0-9][A-Z0-9 ]*[A-Z0-9])",
            "Event: RAFFLE", "Event: GOBLIN RAID", "Event: MITHRIL GOURMAND");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern EVENT_ZONE = TextPattern.anchored("sidebar.mining.event_zone", "Zone: ",
            "Zone: (?<zone>.+)",
            "Zone: Goblin Burrows");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED. Accepting commas is our extension. */
    static final TextPattern RAID_REMAINING = TextPattern.anchored("sidebar.mining.raid_remaining", "Remaining: ",
            "Remaining: (?<left>[\\d,]+) goblins?",
            "Remaining: 1 goblin", "Remaining: 2 goblins");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED. The example with a tail is ours. */
    static final TextPattern RAID_KILLS = TextPattern.anchored("sidebar.mining.raid_kills", "Your kills: ",
            "Your kills: (?<kills>[\\d,]+)(?: ☠)?(?: \\(\\+(?<gained>[\\d,]+)\\))?",
            "Your kills: 85", "Your kills: 85 ☠", "Your kills: 85 ☠ (+1)");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern RAID_HINT = TextPattern.anchored("sidebar.mining.raid_hint", "Kill goblins!",
            "Kill goblins!",
            "Kill goblins!");

    /** Source: SkyHanni MiningEventsApi.kt; OBSERVED */
    static final TextPattern EVENT_WIDGET = TextPattern.anchored("tab.mining.event_widget", "Mining Event: ",
            "Mining Event: (?<event>.+)",
            "Mining Event: Goblin Raid", "Mining Event: Mithril Gourmand", "Mining Event: 2x Powder",
            "Mining Event: Raffle", "Mining Event: Better Together", "Mining Event: Gone with the Wind");

    /** Source: SkyHanni MiningEventsApi.kt; OBSERVED */
    static final TextPattern EVENT_NONE = TextPattern.anchored("tab.mining.event_none", "Mining Event: Not announced",
            "Mining Event: Not announced",
            "Mining Event: Not announced");

    /** Source: SkyHanni MiningEventsApi.kt; OBSERVED */
    static final TextPattern EVENT_ENDS = TextPattern.anchored("tab.mining.event_ends", "Ends in: ",
            "Ends in: (?<duration>.+)",
            "Ends in: 5m 30s");

    /** Source: SkyHanni GoldenGoblinHighlight.kt; OBSERVED */
    static final TextPattern GOLDEN_GOBLIN = TextPattern.of("mob.mining.golden_goblin",
            "(?<kind>Golden|Diamond) Goblin",
            "Golden Goblin", "Diamond Goblin");

    /** Source: SkyHanni GoblinRaidFeatures.kt; OBSERVED */
    static final TextPattern SUPERPROTECTRON = TextPattern.of("mob.mining.superprotectron",
            "Superprotectron",
            "Superprotectron");

    static final List<TextPattern> ALL = List.of(EVENT_NAME, EVENT_ZONE, RAID_REMAINING, RAID_KILLS, RAID_HINT,
            EVENT_WIDGET, EVENT_NONE, EVENT_ENDS, GOLDEN_GOBLIN, SUPERPROTECTRON);

    private GoblinPatterns() {}
}
