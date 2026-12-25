package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class DianaSharePatterns {
    private DianaSharePatterns() {}

    private static final String NAME = "(?:Minos )?Inquisitor|King Minos|Manticore|Sphinx";
    private static final String TIME = "\\d+(?:\\.\\d+)?[dhms](?: \\d+(?:\\.\\d+)?[dhms])*";

    /** Source: SkyHanni RareMobWaypointShare.kt, SBO WaypointManager.kt; OBSERVED */
    public static final TextPattern NOTE = TextPattern.of("chat.diana.share_note",
            "(?i).*?\\b(?<kind>" + NAME + ")\\b.*",
            "Sphinx", "Minos Inquisitor", "Minos Inquisitor spawned at [ ⏣ Mountain ]!",
            "I dug up an inquisitor come over here!", "Minos Inquisitor Foraging Island",
            "| Minos Inquisitor", "King Minos", "Manticore");

    /** Source: SkyHanni RareMobWaypointShare.kt, SBO RareMobKillTime.kt; OBSERVED.
     *  The line without a tag is the one our own Share key sends (DianaTimes). */
    public static final TextPattern DEAD = TextPattern.of("chat.diana.share_dead",
            // Capture the name once for both word orders, then require a complete report.
            "(?i)(?:Rare Diana Mob dead!|(?=.*?\\b(?<kind>" + NAME + ")\\b)"
                    + "(?:Inquisitor dead!|\\k<kind> killed in " + TIME
                    + "|\\[SBO] (?:Took .+? to kill the \\k<kind>!.*"
                    + "|\\k<kind> died(?: ~[a-z0-9]{4,})?"
                    + "|\\k<kind> killed in " + TIME
                    + "(?: \\(cocoon hatch(?:: " + TIME + "| time unavailable)\\))?)))",
            "Inquisitor dead!", "Rare Diana Mob dead!", "Minos Inquisitor killed in 48.2s", "Sphinx killed in 1m 12s", "[SBO] Minos Inquisitor died",
            "[SBO] Minos Inquisitor died ~k3pq", "[SBO] Manticore died ~k3pqab", "[SBO] Sphinx killed in 48.2s",
            "[SBO] Minos Inquisitor killed in 1m 12s", "[SBO] Took 1m 12s to kill the Minos Inquisitor!",
            "[SBO] King Minos killed in 20s (cocoon hatch: 3s)",
            "[SBO] Took 9s to kill the Manticore! (cocoon hatch time unavailable)");

    /** Source: SBO LootshareParty.kt (lootsharedRegex), Skysoft DianaLootshareReadyMessage.kt; OBSERVED.
     *  The plain line is also the one our own Share key sends (DianaRare). */
    public static final TextPattern LOOT = TextPattern.of("chat.diana.loot_report",
            "(?i)\\[SBO] Lootshared .+!|.*\\[SBO-LS]|Loot share secured!",
            "[SBO] Lootshared Minos Inquisitor!", "[SBO] Lootshared King Minos!", "Loot share secured!",
            "Loot share secured! [SBO-LS]");

    /** Source: SBO LootshareParty.kt (spawnShareRegex), SkyHanni RareMobWaypointShare.kt; OBSERVED */
    public static final TextPattern SPAWN = TextPattern.of("chat.diana.spawn_share",
            "(?i)(?:\\[SBO] )?x: -?\\d+,? y: -?\\d+,? z: -?\\d+ (?:\\| )?(?:.*\\b)?(?<kind>" + NAME + ")\\b.*",
            "x: 1, y: 2, z: 3 | King Minos", "x: -144, y: 59, z: -119 | Sphinx",
            "x: -67, y: 75, z: 116 | Minos Inquisitor spawned at [ ⏣ Mountain ]!",
            "x: 86, y: 73, z: -29 I dug up an inquisitor come over here!");

    // SBO and SkyHanni accept any reason after the name; the verb list keeps boss and name-tag lines out.
    /** Source: SBO WaypointManager.kt (deathRegex), SkyHanni PlayerDeathManager.kt, SkyHanni DungeonDeathCounter.kt, SkyHanni MiningApi.kt; OBSERVED */
    public static final TextPattern PLAYER_DEATH = TextPattern.anchored("chat.diana.player_death", "☠",
            "\\s*☠ (?<player>[A-Za-z0-9_]{1,16}) (?:(?:was|were) (?:killed|crushed|slain)|died|fell|burnt|burned|"
                    + "froze|drowned|suffocated|disconnected)\\b.*",
            "☠ Alice was killed by Minos Inquisitor.", " ☠ Alice died.", "☠ You were killed by Minos Inquisitor.",
            " ☠ Someone fell to their death with help from Someone and became a ghost.",
            " ☠ ZeroHazel was killed by Ashfang.", " ☠ You fell into the void.", " ☠ You burned to death.",
            " ☠ You were killed by Bladesoul.", " ☠ You froze to death.", " ☠ You burnt to death and became a ghost.",
            " ☠ You died to a trap and became a ghost.", " ☠ You suffocated and became a ghost.");

    public static final List<TextPattern> ALL = List.of(NOTE, DEAD, LOOT, SPAWN, PLAYER_DEATH);

    static RareKind kind(String word) {
        return "Inquisitor".equalsIgnoreCase(word) ? RareKind.INQUISITOR : RareKind.of(word).orElse(null);
    }
}
