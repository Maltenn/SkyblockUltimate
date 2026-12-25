package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class WarpPatterns {
    /** Source: live 2026-12 recordings and Skyblocker FastTravelMenu.java; VERIFIED */
    public static final TextPattern MENU_TITLE = TextPattern.of("world.warp.menu_title",
            "(?i)(?:Fast Travel|(?<island>.+) Warps)", "Fast Travel", "The End Warps", "Hub Warps", "Dwarven Mines Warps");
    /** Source: live 2026-12 recordings, the first lore line of every warp; VERIFIED */
    public static final TextPattern MENU_COMMAND = TextPattern.of("world.warp.menu_command",
            "(?i)(?:.*\\s)?/warp\\s+(?<id>[a-z_]+)\\b.*", "/warp castle", "/warp dungeon_hub", "Command: /warp wizard_tower");
    /**
     * Source: live 2026-12 recordings ("Warp not unlocked!", "Scroll bought in", "Scroll bought from"); VERIFIED.
     * The crafted, drops, found and winter lines have no reference.
     */
    public static final TextPattern MENU_LOCKED = TextPattern.of("world.warp.menu_locked",
            "(?i)(?:(?:Warp )?(?:not unlocked|locked)|Scrolls? (?:bought (?:in|from)|crafted from|drops? from|found on) .+"
                    + "|Island is closed until Winter)[!.]?",
            "Warp not unlocked!", "Scroll bought in Dark Auction!", "Scroll bought from NPC!", "Scroll crafted from recipe!",
            "Scrolls drops from boss!", "Scroll found on Crimson Isle!");
    /** Source: SkyHanni BurrowWarpHelper.kt; OBSERVED */
    public static final TextPattern LOCKED = TextPattern.anchored("world.warp.locked", "ock",
            "(?i)(?:You (?:don't|do not) have (?:this |that )?(?:fast travel destination|warp) unlocked"
                    + "|You (?:have not|haven't|must|need to) (?:yet )?unlock(?:ed)? (?:this |the |that )?"
                    + "(?:fast travel destination|warp)|(?:This |That |The )?(?:fast travel destination|warp)"
                    + " (?:is |has )?(?:not (?:been )?unlocked|locked))[^:]*",
            "You haven't unlocked this fast travel destination!", "This warp is not unlocked yet!",
            "You don't have this fast travel destination unlocked!");
    public static final List<TextPattern> ALL = List.of(MENU_TITLE, MENU_COMMAND, MENU_LOCKED, LOCKED);

    private WarpPatterns() {}
}
