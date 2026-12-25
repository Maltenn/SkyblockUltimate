package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;

final class FightPatterns {
    /**
     * The countdown under your boss. Since patch 0.28 a wolf boss puts its state on the same tag.
     * Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED (short and long forms UNVERIFIED)
     */
    static final TextPattern TIMER = TextPattern.of("name.combat.slayer_fight_timer",
            "(?:(?<state>(?=Vulnerable|Protected|[^\\p{L}]).*[^\\p{L}\\s]) )?"
                    + "(?<timer>[0-9]{1,2}:[0-5][0-9])", "03:58", "02:41", "0:09", "10:00",
            "Vulnerable (2s) 1 03:18", "Vulnerable (5s) Protected (80%) 03:49");

    /** Source: SkyHanni SlayerApi.kt; OBSERVED */
    static final TextPattern SLAY = TextPattern.of("sidebar.combat.slayer_fight", SlayerTracker.SLAY, SlayerTracker.SLAY);
    /** Source: SkyHanni SlayerApi.kt; OBSERVED */
    static final TextPattern QUEST = TextPattern.anchored("sidebar.combat.slayer_quest", "Slayer Quest",
            "Slayer Quest", "Slayer Quest");
    /** Source: SkyHanni SlayerType.kt, Skyblocker SlayerType.java; OBSERVED */
    static final TextPattern BOSS_LINE = TextPattern.of("sidebar.combat.slayer_boss",
            "(?<boss>[A-Za-z' ]+?) (?<tier>[IVX]+)", "Revenant Horror V", "Voidgloom Seraph II",
            "Atoned Horror V", "Conjoined Brood V", "Packmaster Soul V", "Bloodfiend IV", "Riftstalker Bloodfiend V",
            "Tarantula Broodfather IV", "Inferno Demonlord IV");
    /** Source: SkyHanni DamageIndicatorManager.kt; OBSERVED */
    static final TextPattern HITS = TextPattern.of("mob.combat.slayer_hits",
            "^(?:.* )?(\\d+) Hits?\\b", "1 Hit", "100 Hits",
            "[Lv655]  Voidgloom Seraph IV 94 Hits", "[Lv655]  Voidgloom Seraph IV 33 Hits",
            "☠ Voidgloom Seraph IV 1 Hit");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PLAYER = TextPattern.of("mob.combat.player_candidate",
            "[a-zA-Z0-9]{1,16}|\\[.*|.*_.*", "Alex42", "[VIP] Alex", "Some_Name");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern SINGLE_MOB = TextPattern.of("mob.combat.single_word",
            "[A-Z][a-z]+", "Revenant", "Zealot");
    /** Source: SkyHanni MobFilter.kt; OBSERVED */
    static final TextPattern SKULL = TextPattern.of("mob.combat.slayer_skull", ".*☠.*", "☠ Revenant Champion");

    private FightPatterns() {}

    static Optional<String> timer(List<String> lines) {
        for (String line : lines) {
            String tag = line.strip();
            var match = TIMER.compiled().matcher(tag);
            if (match.matches()) return Optional.of(match.group("timer"));
        }
        return Optional.empty();
    }
}
