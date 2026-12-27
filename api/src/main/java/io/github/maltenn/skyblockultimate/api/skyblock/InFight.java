package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;

/**
 * The one answer to "is the player in a dungeon run, a Kuudra run or a slayer boss fight". A run counts until its
 * end is known, not until the player leaves its island. News that can wait goes through {@link
 * io.github.maltenn.skyblockultimate.api.alert.Alerts#hold}.
 */
@Experimental
public final class InFight {
    public static final String DUNGEON = "dungeon run";
    public static final String KUUDRA = "Kuudra run";
    public static final String SLAYER = "slayer boss";
    /** One of the three, or absent. */
    public static final ValueKey<String> WHAT = ValueKey.of("player.fight", String.class);

    /** The end of a dungeon run, also of a failed one. Source: Skyblocker DungeonManager.java, Odin ExtraStats.kt; OBSERVED */
    public static final TextPattern TEAM_SCORE = TextPattern.anchored("chat.dungeon.team_score", "Team Score:",
            "^\\s*Team Score: (?<score>\\d+) \\((?<rank>S\\+|S|A|B|C|D)\\)\\s?(?:\\(NEW RECORD!\\))?\\s*$",
            "                         Team Score: 287 (S)", "Team Score: 300 (S+)", "  Team Score: 317 (S+) (NEW RECORD!)");

    private InFight() {
    }

    public static boolean now(ValueReader values) {
        return values.get(WHAT).isPresent();
    }

    /** On the island of a dungeon run, also after its end. */
    public static boolean dungeon(ValueReader values) {
        return island(values).equals("dungeon");
    }

    /** On the island of a Kuudra run, also after its end. */
    public static boolean kuudra(ValueReader values) {
        return island(values).equals("kuudras_hollow");
    }

    /** Whether a warp away would cost something: a fight, a visit to the Rift that was paid for, or a mineshaft. */
    public static boolean leavingCosts(ValueReader values) {
        String island = island(values);
        return now(values) || island.equals("the_rift") || island.equals("glacite_mineshafts");
    }

    private static String island(ValueReader values) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
    }
}
