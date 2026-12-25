package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class FairySoulPatterns {
    private FairySoulPatterns() {}

    /** Source: Skyblocker FairySouls.java and SkyHanni misc.fairy-souls.new; OBSERVED */
    public static final TextPattern NEW = TextPattern.anchored("chat.world.fairy_soul_new", "SOUL! ",
            "^SOUL! You found a Fairy Soul!$", "SOUL! You found a Fairy Soul!");
    /** Source: Skyblocker FairySouls.java and SkyHanni misc.fairy-souls.duplicate; OBSERVED */
    public static final TextPattern ALREADY = TextPattern.anchored("chat.world.fairy_soul_already",
            "You have already found that Fairy", "^You have already found that Fairy Soul!$",
            "You have already found that Fairy Soul!");
    /**
     * The guide menu's lore, and the same text in the tab list under "Area:", where it counts that island alone.
     * Source: live 2026-12 recordings and SkyHanni FastFairySoulsPathfinder.kt misc.fairy-souls.lore; VERIFIED
     */
    public static final TextPattern ISLAND = TextPattern.of("menu.world.fairy_souls_island",
            "^Fairy Souls: (?<found>[0-9]+)/(?<total>[0-9]+)$",
            "Fairy Souls: 11/11", "Fairy Souls: 3/12", "Fairy Souls: 0/81");

    public static final List<TextPattern> ALL = List.of(NEW, ALREADY, ISLAND);
}
