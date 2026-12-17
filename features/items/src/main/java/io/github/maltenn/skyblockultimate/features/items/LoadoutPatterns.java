package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class LoadoutPatterns {
    private LoadoutPatterns() {}

    private static final String NUMBER = "(?<number>[1-9][0-9]{0,8})";
    /** Source: SkyHanni AbstractWardrobeApi.kt; OBSERVED */
    static final TextPattern SELECTOR = TextPattern.anchored("menu.wardrobe.selector", "Slot ",
            "Slot " + NUMBER + ": (?<state>[A-Za-z]+)",
            "Slot 4: Equipped", "Slot 1: Equipped", "Slot 4: Ready", "Slot 9: Empty", "Slot 14: Locked");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ICON = TextPattern.anchored("menu.loadout.icon", "Loadout ",
            "Loadout " + NUMBER, "Loadout 7");
    /** Source: SBO LoadoutKeybinds.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.anchored("menu.loadout.locked", "Loadout ",
            "Loadout " + NUMBER + " Locked", "Loadout 19 Locked", "Loadout 12 Locked");
    /** Source: SkyHanni LoadoutApi.kt; OBSERVED */
    static final TextPattern EQUIP = TextPattern.anchored("menu.loadout.equip_hint", "equip",
            "Left-click to equip!", "Left-click to equip!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern EDIT = TextPattern.anchored("menu.loadout.edit_hint", "edit",
            "Right-click to edit", "Right-click to edit");
    /** Source: SkyHanni LoadoutApi.kt; OBSERVED */
    static final TextPattern UNUSED = TextPattern.anchored("menu.loadout.unused", "customiz",
            ".*(?:must|need to|have to|has to) (?:first )?(?:be )?customized?(?: this loadout| it)?(?: first)?[!.]?",
            "You must customize this loadout", "You must customize this loadout first!", "This loadout has to be customized first.",
            "You must first customize this loadout!");
    static final List<TextPattern> ALL = List.of(SELECTOR, ICON, LOCKED, EQUIP, EDIT, UNUSED);
}
