package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class EndFightPatterns {
    private EndFightPatterns() {}

    /** Source: SkyHanni DragonFeatures.kt (chat.end.position) and ArachneKillTimer.kt; OBSERVED */
    static final TextPattern YOUR_DAMAGE = TextPattern.anchored("chat.combat.end_your_damage", "Your Damage",
            "\\s*Your Damage: (?<damage>[\\d,]+(?:\\.\\d+)?) (?:\\(NEW RECORD!\\) )?\\(Position #(?<position>\\d{1,3})\\)\\s*",
            "                   Your Damage: 88,966 (Position #5)",
            "                 Your Damage: 3,198,068 (Position #1)",
            "                 Your Damage: 1,155,000 (Position #1)",
            "Your Damage: 3,198,068 (NEW RECORD!) (Position #1)");

    /** Source: SkyHanni DragonFeatures.kt (chat.end.place); OBSERVED */
    static final TextPattern DAMAGER = TextPattern.anchored("chat.combat.end_damager", "Damager",
            "\\s*(?<position>\\d{1,2})(?:st|nd|rd|th) Damager - (?:\\[[^\\]]{1,16}] )?(?<player>\\w{1,16}) - (?<damage>[\\d,]+(?:\\.\\d+)?)\\s*",
            "1st Damager - [VIP] Jarre07 - 9,659,033",
            "          2nd Damager - [MVP+] FlamingZoom - 1,459,691",
            "3rd Damager - Alex - 1,091,163",
            "          3rd Damager - [MVP+] Dustbringer - 1,091,163",
            "              1st Damager - [VIP] filip_zd - 3,965,533");

    // The Protector example is ours, based on the reference's boss alternation. The heart is either
    // the old glyph or Hypixel's private-use health icon (SkyHanni SkyblockStat.HEALTH, U+E010).
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (bosshp) and DragonFeatures.kt (scoreboard dragon); OBSERVED */
    static final TextPattern BOSS_HP = TextPattern.of("sidebar.combat.end_boss_hp",
            "(?<boss>Protector|Dragon) HP: (?<hp>[\\d,]+(?:\\.\\d+)?) ?[❤\\x{e000}-\\x{f8ff}]?",
            "Protector HP: 4,600,000 ❤",
            "Dragon HP: 14,659,354 ❤",
            "Dragon HP: 2,317,156 \uE010",
            "Protector HP: 4,600,000 \uE010",
            "Dragon HP: 2,317,156",
            "Dragon HP: 8,612,684");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt (bossdamage); OBSERVED */
    static final TextPattern DAMAGE = TextPattern.of("sidebar.combat.end_damage",
            "Your Damage: (?<damage>[\\d,]+(?:\\.\\d+)?)",
            "Your Damage: 0",
            "Your Damage: 439,753.6");

    /** Source: SkyHanni DragonFeatures.kt (tablist-nocolor.fight.player); OBSERVED. The rank is an extra variant. */
    static final TextPattern TAB_DAMAGE = TextPattern.of("tab.combat.dragon_damage",
            "\\s*(?:\\[[^\\]]{1,16}] )?(?<player>\\w{1,22}): (?<damage>[\\d,]+(?:\\.\\d+)?)(?<unit>[kKmMbB]?) ?[❤\\x{e000}-\\x{f8ff}]?\\s*",
            " JamBeastie: 7.4M❤", " 42069HzMonitor: 3M❤", " ItsJxxxxx2001: 457k\uE010", "Thunderblade73: 12.3k");

    static final List<TextPattern> ALL = List.of(YOUR_DAMAGE, DAMAGER, BOSS_HP, DAMAGE, TAB_DAMAGE);
}
