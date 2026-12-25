package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;

final class FightPatterns {
    /**
     * Packmaster Soul puts its state and Bloodfrenzy stacks in front of the time ({@link PackmasterPatterns#STATE}
     * reads those). Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED. Icons around the stacks UNVERIFIED.
     */
    static final TextPattern TIMER = TextPattern.of("name.combat.slayer_fight_timer",
            "(?:(?:Vulnerable|Protected) \\([0-9]{1,3}[s%]\\) )*"
                    + "(?:[^\\p{L}\\p{N}(]*[0-9]{1,3}[^\\p{L}\\p{N}(]* )?(?<time>[0-9]{1,2}:[0-5][0-9])",
            "02:41", "0:09", "10:00", "03:58", "Vulnerable (2s) 1 03:18", "Vulnerable (5s) Protected (80%) 03:49");

    /** Source: live recording 2026-12-17, SkyHanni SlayerApi.kt; VERIFIED */
    static final TextPattern SLAY = TextPattern.of("sidebar.combat.slayer_fight", SlayerTracker.SLAY, SlayerTracker.SLAY);
    /** Source: recording 2026-12-14; VERIFIED */
    static final TextPattern QUEST = TextPattern.anchored("sidebar.combat.slayer_quest", "Slayer Quest",
            "Slayer Quest", "Slayer Quest");
    /** Source: live recordings 2026-12-14 and 2026-12-17, SkyHanni SlayerType.kt, Skyblocker SlayerType.java; VERIFIED */
    static final TextPattern BOSS_LINE = TextPattern.of("sidebar.combat.slayer_boss",
            "(?<boss>[A-Za-z' ]+?) (?<tier>[IVX]+)", "Revenant Horror V", "Voidgloom Seraph II",
            "Atoned Horror V", "Conjoined Brood V", "Packmaster Soul V", "Sven Packmaster V", "Bloodfiend IV", "Riftstalker Bloodfiend V",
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
    /**
     * A line that marks a slayer boss or miniboss. Live tags have no skull, but a line of their own under the name.
     * Source: SkyHanni MobFilter.kt, live recordings 2026-12-14 and 2026-12-17; OBSERVED
     */
    static final TextPattern SKULL = TextPattern.of("mob.combat.slayer_skull",
            ".*☠.*|\\w{1,16}'s? SLAYER BOSS|SLAYER MINIBOSS", "☠ Revenant Champion", "Player1's SLAYER BOSS",
            "Players' SLAYER BOSS", "SLAYER MINIBOSS");

    private FightPatterns() {}

    static Optional<String> timer(List<String> lines) {
        for (String line : lines) {
            var match = TIMER.compiled().matcher(line.strip());
            if (match.matches()) return Optional.of(match.group("time"));
        }
        return Optional.empty();
    }
}
