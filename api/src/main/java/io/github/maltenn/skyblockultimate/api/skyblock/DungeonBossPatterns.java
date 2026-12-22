package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared by the chat catalogue and dungeon cleanup. */
@Experimental
public final class DungeonBossPatterns {
    private DungeonBossPatterns() {}

    /** Source: SkyHanni damageindicator/MobFinder.kt (handleChat); OBSERVED */
    public static final TextPattern DEATH = TextPattern.anchored("chat.dungeon.boss_death", "[BOSS] ",
            "^\\[BOSS] (?=(?<boss>[^:]+): )(?:Bonzo: Alright, maybe I'm just weak after all\\.\\."
                    + "|Scarf: Whatever\\.\\.\\.|The Professor: What\\?! My Guardian power is unbeatable!"
                    + "|Sadan: NO+!+ THIS IS IMPOSSIBLE!+)$",
            "[BOSS] Bonzo: Alright, maybe I'm just weak after all..",
            "[BOSS] Scarf: Whatever...",
            "[BOSS] The Professor: What?! My Guardian power is unbeatable!",
            "[BOSS] Sadan: NOOOOOOOOO!!! THIS IS IMPOSSIBLE!!");
}
