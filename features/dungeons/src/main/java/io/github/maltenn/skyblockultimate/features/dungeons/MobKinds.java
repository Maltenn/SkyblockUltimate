package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified until a Catacombs recording confirms the prefix and names. */
public final class MobKinds {
    public static final TextPattern STARRED = TextPattern.of("mob.dungeon.starred",
            "(?:\\[Lv\\d+]\\s*)?[\\p{So} ]{0,16}✯[\\p{So} ]{0,16}(?:\\[Lv\\d+]\\s*)?"
                    + "\\p{L}[\\p{L}\\p{N} '’.-]*"
                    + "(?: [\\d.,]+[kMB]?(?:/[\\d.,]+[kMB]?)?[❤\\uE000-\\uF8FF])?",
            "[Lv90] ✯ Zombie Soldier 450k/500k❤", "✯ Skeleton Master", "✯ Lost Adventurer 1.2M❤");
    public static final TextPattern MINIBOSS = TextPattern.of("mob.dungeon.miniboss",
            "(?<name>Lost Adventurer|Angry Archaeologist|Redstone Warrior|Shadow Assassin|King Midas|Frozen Adventurer)",
            "Shadow Assassin", "King Midas");
    public static final TextPattern FEL = TextPattern.of("mob.dungeon.fel", "(?i)Fel", "Fel", "FEL");
    public static final List<TextPattern> ALL = List.of(STARRED, MINIBOSS, FEL);

    private MobKinds() {}
}
