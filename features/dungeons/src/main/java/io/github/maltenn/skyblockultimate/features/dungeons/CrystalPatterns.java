package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Maxor's Energy Crystals. One mod reads these texts and none of our recordings has them: a wrong one means silence. */
final class CrystalPatterns {
    /** Source: NoammAddons MaxorsCrystals.kt; OBSERVED */
    static final TextPattern PICKED = TextPattern.anchored("chat.dungeon.f7.crystal_picked", "picked up an Energy Crystal!",
            "^(?<player>\\w{1,16}) picked up an Energy Crystal!.*$", "Alex picked up an Energy Crystal!");
    /** A subtitle, not a chat line. Source: NoammAddons F7Titles.kt; OBSERVED */
    static final TextPattern ACTIVE = TextPattern.anchored("title.dungeon.f7.crystals_active", "Energy Crystals are now active!",
            "^(?<done>\\d)/(?<total>\\d) Energy Crystals are now active!$", "1/2 Energy Crystals are now active!",
            "2/2 Energy Crystals are now active!");
    /** Source: NoammAddons MaxorsCrystals.kt, F7Titles.kt; OBSERVED */
    static final TextPattern STUNNED = TextPattern.anchored("chat.dungeon.f7.maxor_stunned", "[BOSS] Maxor:",
            "^\\[BOSS] Maxor: (?:THAT BEAM! IT HURTS! IT HURTS!!|YOU TRICKED ME!)$",
            "[BOSS] Maxor: THAT BEAM! IT HURTS! IT HURTS!!", "[BOSS] Maxor: YOU TRICKED ME!");
    /** The item in the hotbar. Source: NoammAddons MaxorsCrystals.kt; OBSERVED */
    static final TextPattern ITEM = TextPattern.of("item.dungeon.energy_crystal", "(?i)Energy Crystal", "Energy Crystal");
    static final List<TextPattern> ALL = List.of(PICKED, ACTIVE, STUNNED, ITEM);

    private CrystalPatterns() {}
}
