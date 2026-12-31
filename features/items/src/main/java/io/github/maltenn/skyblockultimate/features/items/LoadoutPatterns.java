package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class LoadoutPatterns {
    private LoadoutPatterns() {}

    private static final String NUMBER = "(?<number>[1-9][0-9]{0,8})";
    /** Source: SkyHanni AbstractWardrobeApi.kt, Odin WardrobeKeybinds.kt ("Slot N: Equipped"); VERIFIED
     * Ready and Equipped in 2026-12-17_15-08-49.jsonl and 2026-12-17_15-46-38.jsonl.
     * Empty and Locked remain UNVERIFIED (no reference). Keep the dye fallback. */
    static final TextPattern SELECTOR = TextPattern.anchored("menu.wardrobe.selector", "Slot ",
            "Slot " + NUMBER + ": (?<state>[A-Za-z][A-Za-z ]*)",
            "Slot 4: Equipped", "Slot 10: Ready", "Slot 3: Equipped", "Slot 1: Equipped", "Slot 4: Ready", "Slot 9: Empty", "Slot 14: Locked");
    /** Source: 2026-12-14-menus.jsonl.gz (tick 12364, "Loadout 1" to "Loadout 12"); VERIFIED. Renamed loadouts
     * fall back to the icon slot in SetBook. */
    static final TextPattern ICON = TextPattern.anchored("menu.loadout.icon", "Loadout ",
            "Loadout " + NUMBER, "Loadout 7");
    /** Source: SkyHanni LoadoutApi.kt, SBO LoadoutKeybinds.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.anchored("menu.loadout.locked", "Loadout ",
            "Loadout " + NUMBER + " Locked", "Loadout 19 Locked", "Loadout 12 Locked");
    /** Source: silent recordings 2026-12-30; VERIFIED even on the last equipped icon (patch 0.28). */
    static final TextPattern EQUIP = TextPattern.anchored("menu.loadout.equip_hint", "equip",
            "Left-click to equip!", "Left-click to equip!");
    /** Source: 2026-12-14-menus.jsonl.gz (tick 12364, every loadout icon); VERIFIED */
    static final TextPattern EDIT = TextPattern.anchored("menu.loadout.edit_hint", "edit",
            "Right-click to edit", "Right-click to edit");
    /** Source: SkyHanni LoadoutApi.kt and SBO LoadoutKeybinds.kt ("You must customize this loadout", read with find);
     * OBSERVED */
    static final TextPattern UNUSED = TextPattern.anchored("menu.loadout.unused", "customiz",
            ".*(?:must|need to|have to|has to) (?:first )?(?:be )?customized?(?: this loadout| it)?(?:[!.]| .*)?",
            "You must customize this loadout", "You must customize this loadout first!", "This loadout has to be customized first.",
            "You must first customize this loadout!");
    static final List<TextPattern> ALL = List.of(SELECTOR, ICON, LOCKED, EQUIP, EDIT, UNUSED);
}
