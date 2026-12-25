package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Boss lines that the splits do not need. */
final class BossGuidePatterns {
    /** Source: SkyHanni damageindicator/MobFinder.kt; OBSERVED */
    static final TextPattern SCARF_RISE = TextPattern.anchored("chat.dungeon.boss_scarf_rise", "[BOSS] Scarf:",
            "^\\[BOSS] Scarf: ARISE, MY CREATIONS!$", "[BOSS] Scarf: ARISE, MY CREATIONS!");
    /** Source: SkyHanni damageindicator/MobFinder.kt; OBSERVED */
    static final TextPattern SCARF_JOINS = TextPattern.anchored("chat.dungeon.boss_scarf_joins", "[BOSS] Scarf:",
            "^\\[BOSS] Scarf: Don't get too excited though\\.$", "[BOSS] Scarf: Don't get too excited though.");
    /** A phase is over and nothing can be hit. Source: SkyHanni damageindicator/MobFinder.kt; OBSERVED */
    static final TextPattern OVER = TextPattern.anchored("chat.dungeon.boss_phase_over", "[BOSS] ",
            "^\\[BOSS] (?:Bonzo: (?:Oh noes, you got me\\.\\. what ever will I do\\?!|Alright, maybe I'm just weak after all\\.\\.)"
                    + "|Scarf: (?:Those toys are not strong enough I see\\.|Whatever\\.\\.\\.)"
                    + "|The Professor: What\\?! My Guardian power is unbeatable!"
                    + "|Sadan: NOOOOOOOOO!!! THIS IS IMPOSSIBLE!!)$",
            "[BOSS] Bonzo: Oh noes, you got me.. what ever will I do?!", "[BOSS] Bonzo: Alright, maybe I'm just weak after all..",
            "[BOSS] Scarf: Those toys are not strong enough I see.", "[BOSS] Scarf: Whatever...",
            "[BOSS] The Professor: What?! My Guardian power is unbeatable!", "[BOSS] Sadan: NOOOOOOOOO!!! THIS IS IMPOSSIBLE!!");
    /**
     * Source: SkyHanni DungeonChatFilter.kt (abilityMessages); OBSERVED. The Dungeoneering menu calls the Archer's
     * Machine Gun Bow (live recording 2026-12-14), so that name counts here too; UNVERIFIED in chat.
     */
    static final TextPattern ULTIMATE_READY = TextPattern.anchored("chat.dungeon.ultimate_ready", "is ready to use!",
            "^(?<ability>Rapid Fire|Machine Gun Bow|Castle of Stone|Ragnarok|Thunderstorm) is ready to use! Press DROP to activate it!$",
            "Rapid Fire is ready to use! Press DROP to activate it!", "Castle of Stone is ready to use! Press DROP to activate it!",
            "Ragnarok is ready to use! Press DROP to activate it!", "Thunderstorm is ready to use! Press DROP to activate it!");
    /** Source: no reference; UNVERIFIED. The Healer's line, assumed to read like the other four. */
    static final TextPattern WISH_READY = TextPattern.anchored("chat.dungeon.wish_ready", "is ready to use!",
            "^(?<ability>Wish) is ready to use!(?: .*)?$", "Wish is ready to use! Press DROP to activate it!");
    static final List<TextPattern> ALL = List.of(SCARF_RISE, SCARF_JOINS, OVER, ULTIMATE_READY, WISH_READY);

    private BossGuidePatterns() {}
}
