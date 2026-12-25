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

    /** The rate on the Fairy Souls task of "Ways to Level Up". Source: live recording 2026-12-14-menus; VERIFIED */
    public static final TextPattern RATE = TextPattern.of("menu.world.fairy_souls_rate",
            "^Per (?<souls>[0-9]{1,2}) Fairy Souls: \\+(?<xp>[0-9]{1,3}) XP$", "Per 5 Fairy Souls: +10 XP");
    /** Its progress, which counts the souls Tia has. Source: live recording 2026-12-14-menus; VERIFIED */
    public static final TextPattern HANDED = TextPattern.of("menu.world.fairy_souls_handed",
            "^(?<xp>[0-9]{1,3}(?:,[0-9]{3})?)/(?<all>[0-9]{1,3}(?:,[0-9]{3})?) XP$", "540/590 XP", "0/590 XP");

    public static final List<TextPattern> ALL = List.of(NEW, ALREADY, ISLAND, RATE, HANDED);
}
