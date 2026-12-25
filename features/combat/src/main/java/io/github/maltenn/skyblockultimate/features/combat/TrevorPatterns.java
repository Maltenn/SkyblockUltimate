package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class TrevorPatterns {
    private TrevorPatterns() {}

    /** Source: SkyHanni TrevorFeatures.kt misc.trevor.trapper and TrevorTracker.kt; OBSERVED */
    static final TextPattern START = TextPattern.anchored("chat.combat.trevor_start", "[NPC] Trevor: You can find your",
            "\\[NPC] Trevor: You can find your (?<rarity>TRACKABLE|UNTRACKABLE|UNDETECTED|ENDANGERED|ELUSIVE)"
                    + " animal near the (?<zone>.+?)\\.",
            "[NPC] Trevor: You can find your TRACKABLE animal near the Desert Mountain.",
            "[NPC] Trevor: You can find your ELUSIVE animal near the Overgrown Mushroom Cave.");

    /** Source: SkyHanni misc.trevor.mob.died.colorless and Skyblocker CallTrevor.java; OBSERVED */
    static final TextPattern RETURN = literal("trevor_returned",
            "Return to the Trapper soon to get a new animal to hunt!");

    /** Source: SkyHanni misc.trevor.outoftime; OBSERVED */
    static final TextPattern TIMEOUT = literal("trevor_timeout", "You ran out of time and the animal disappeared!");

    /** Source: SkyHanni TrevorTracker.kt misc.trevor.kill; OBSERVED */
    static final TextPattern KILL = reward("trevor_kill", "Killing the animal rewarded you ");

    /** Source: SkyHanni TrevorTracker.kt misc.trevor.selfkill; OBSERVED */
    static final TextPattern DIED = reward("trevor_self_kill", "Your mob died randomly, you are rewarded ");

    /** Source: SkyHanni misc.trevor.above; OBSERVED */
    static final TextPattern ABOVE = angle("above", "The target is around 40 blocks above, at a 45 degrees angle!");

    /** Source: SkyHanni misc.trevor.below; OBSERVED */
    static final TextPattern BELOW = angle("below", "The target is around 15 blocks below, at a 30 degrees angle!");

    /** Source: SkyHanni misc.trevor.at; OBSERVED */
    static final TextPattern LEVEL = literal("theodolite_level", "You are at the exact height!");

    /** Source: SkyHanni TrevorFeatures.kt misc.trevor.zone and TrapperMobArea.kt; OBSERVED */
    static final TextPattern ZONE = TextPattern.of("tab.combat.trevor_zone",
            "(?:Location: )?(?<zone>" + String.join("|", TrevorZones.NAMES) + ")",
            "Location: Mushroom Gorge", "Oasis", "Desert Settlement");

    /** Source: SkyHanni TrevorFeatures.kt prefix only, no reference example; UNVERIFIED */
    static final TextPattern TIME = TextPattern.of("tab.combat.trevor_time_left",
            "Time Left: (?<time>.+)", "Time Left: 4m 12s");

    /** Source: SkyHanni CurrencyApi.kt pelts.scoreboard; OBSERVED */
    static final TextPattern PELTS = TextPattern.of("sidebar.combat.trevor_pelts",
            "Pelts: (?<pelts>[\\d,]+)(?: .*)?", "Pelts: 160", "Pelts: 1,711");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt moblocation and ScoreboardEventTrapper.kt (zone on the next line); OBSERVED */
    static final TextPattern LOCATION = TextPattern.of("sidebar.combat.trevor_location",
            "Tracker Mob Location:", "Tracker Mob Location:");

    /** Source: Skyblocker MushroomDesertGlowAdder.java and SkyHanni TrevorSolver.kt; OBSERVED */
    static final TextPattern ANIMAL = TextPattern.of("mob.combat.trevor_animal",
            "(?<rarity>Trackable|Untrackable|Undetected|Endangered|Elusive) (?<animal>[A-Z][a-z]+)",
            "Trackable Cow", "Untrackable Pig", "Undetected Sheep", "Endangered Rabbit", "Elusive Chicken", "Elusive Horse");

    static final List<TextPattern> ALL = List.of(START, RETURN, TIMEOUT, KILL, DIED, ABOVE, BELOW, LEVEL,
            ZONE, TIME, PELTS, LOCATION, ANIMAL);

    private static TextPattern literal(String key, String line) {
        return TextPattern.anchored("chat.combat." + key, line, line, line);
    }

    private static TextPattern reward(String key, String prefix) {
        return TextPattern.anchored("chat.combat." + key, prefix, prefix + "(?<pelts>\\d+) pelts?\\.", prefix + "3 pelts.");
    }

    private static TextPattern angle(String direction, String example) {
        return TextPattern.anchored("chat.combat.theodolite_" + direction, "The target is around",
                "The target is around (?<height>\\d+) blocks " + direction + ", at a (?<angle>\\d+) degrees angle!", example);
    }
}
