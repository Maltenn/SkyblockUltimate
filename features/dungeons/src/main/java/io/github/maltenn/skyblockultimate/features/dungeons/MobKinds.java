package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class MobKinds {
    /**
     * The icons of a mob's types stand before the star. Source: Marc's F5 run of 2026-12-29, Skyblocker
     * DungeonGlowAdder.java, Odin Highlight.kt (✯), SBO DianaMobDetect.kt (\uE01A); OBSERVED
     */
    public static final TextPattern STARRED = TextPattern.of("mob.dungeon.starred",
            "(?:\\[Lv\\d+]\\s*)?[\\p{So}\\p{Co} ]{0,16}[✯\uE01A][\\p{So}\\p{Co} ]{0,16}(?:\\[Lv\\d+]\\s*)?"
                    + "\\p{L}[\\p{L}\\p{N} '’.-]*"
                    + "(?: [\\d.,]+[kKmMbBtT]?(?:/[\\d.,]+[kKmMbBtT]?)?[❤\\uE000-\\uF8FF])?",
            "\uE084 ✯ Zombie Soldier 302.5k❤", "\uE084\uE085\uE083 ✯ Crypt Dreadlord 1.2M❤",
            "[Lv90] ✯ Zombie Soldier 450k/500k❤", "✯ Skeleton Master", "\uE01A Skeleton Master", "✯ Lost Adventurer 1.2M❤");
    /**
     * Source: Skyblocker MobBoundingBoxes.java (Lost Adventurer, Shadow Assassin, Diamond Guy), Odin Highlight.kt
     * (Angry Archaeologist, Frozen Adventurer); OBSERVED. Redstone Warrior and King Midas: no reference.
     */
    public static final TextPattern MINIBOSS = TextPattern.of("mob.dungeon.miniboss",
            "(?<name>Diamond Guy|Lost Adventurer|Angry Archaeologist|Redstone Warrior|Shadow Assassin|King Midas|Frozen Adventurer)",
            "Shadow Assassin", "King Midas", "Diamond Guy");
    /** Source: SkyHanni DungeonMobManager.kt, Odin Highlight.kt, Marc's F5 run of 2026-12-29 (Healthy Fels); OBSERVED */
    public static final TextPattern FEL = TextPattern.of("mob.dungeon.fel",
            "(?i)(?:(?:Flaming|Fortified|Healing|Healthy|Speedy|Stormy) )?Fels?", "Fel", "FEL", "Fels", "Healthy Fels");
    public static final List<TextPattern> ALL = List.of(STARRED, MINIBOSS, FEL);

    private MobKinds() {}
}
