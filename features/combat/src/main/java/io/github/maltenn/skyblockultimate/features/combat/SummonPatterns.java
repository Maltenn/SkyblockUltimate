package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SummonPatterns {
    /** Source: SkyHanni SummoningMobManager.kt summoning.mobs.spawn; OBSERVED. Commas are an extra variant. */
    static final TextPattern SPAWNED = TextPattern.anchored("chat.combat.summon_spawned", "You have spawned",
            "You have spawned your (?<name>.+) soul! \\((?<mana>\\d[\\d,]{0,17}) Mana\\)",
            "You have spawned your Tank Zombie soul! (249 Mana)");

    /** Source: SkyHanni SummoningMobManager.kt summoning.mobs.despawn; OBSERVED */
    static final TextPattern DESPAWNED = TextPattern.anchored("chat.combat.summon_despawned", "You have despawned",
            "You have despawned your monsters?!",
            "You have despawned your monster!", "You have despawned your monsters!");

    /** Source: SkyHanni SummoningMobManager.kt summoning.mobs.seraphrecall; OBSERVED */
    static final TextPattern RECALLED = TextPattern.anchored("chat.combat.summon_recalled", "The Seraph recalled",
            "The Seraph recalled your (?<count>\\d+) summoned allies!",
            "The Seraph recalled your 3 summoned allies!", "The Seraph recalled your 10 summoned allies!");

    private static final String HP = "[\\d.,]+[kKmMbB]?";

    /**
     * Source: no reference example; shape follows SkyHanni MobFilter.kt filter.summon; UNVERIFIED. Synthetic
     * examples. Every mob tag in the live run of 2026-12-29 has icons before the name, so they may stand here too. The heart is optional because the reference accepts any text after the health number.
     */
    static final TextPattern TAG = TextPattern.of("mob.combat.summon_tag",
            "(?:\\[Lv\\d+] )?(?:[^\\p{L}\\p{N}\\s\\[]+ +)*(?<owner>\\w{1,16})'s (?<name>.+?) (?<health>" + HP
                    + ")(?:/(?<max>" + HP + "))?[❤\\p{Co}]?",
            "Player's Tank Zombie 2.1M❤", "Player's Tank Zombie 980k/2.1M❤", "Player's Tank Zombie 980k/2.1M\uE010",
            "\uE084 Player's Tank Zombie 2.1M❤", "[Lv70] \uE084 Player's Tank Zombie 980k/2.1M❤",
            "_Some_Name12's Master Necromancer 4.5M❤", "Player1's Super Tank Zombie 12,000❤");

    static final List<TextPattern> ALL = List.of(SPAWNED, DESPAWNED, RECALLED, TAG);

    private SummonPatterns() {}
}
