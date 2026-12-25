package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Whether the player is in a run or has a slayer boss up, so news that can wait does. */
final class InFight {
    private InFight() {}

    static boolean now(Values values, SkyblockState sky) {
        return dungeon(values) || kuudra(values) || slayer(sky);
    }

    static boolean dungeon(Values values) {
        return island(values).equals("dungeon");
    }

    static boolean kuudra(Values values) {
        return island(values).equals("kuudras_hollow");
    }

    static boolean slayer(SkyblockState sky) {
        var fight = sky.compiled(CityProjectPatterns.FIGHT);
        for (String line : sky.sidebar().lines()) {
            if (fight.matcher(line.strip()).matches()) return true;
        }
        return false;
    }

    private static String island(Values values) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
    }
}
