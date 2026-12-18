package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class PadPatterns {
    /** Source: SkyHanni TeleportPadCompactName.kt; OBSERVED */
    public static final TextPattern TAG = TextPattern.of("world.pad.tag",
            "✦ Warp To (?<name>.{1,40})", "✦ Warp To Blue");
    /** Source: SkyHanni TeleportPadCompactName.kt; OBSERVED */
    public static final TextPattern TAG_EMPTY = TextPattern.of("world.pad.tag_empty",
            "✦ (?<text>No Destination)", "✦ No Destination");
    /** Source: SkyHanni TeleportPadInventoryNumber.kt; OBSERVED */
    public static final TextPattern MENU_TITLE = TextPattern.of("world.pad.menu_title",
            "Set Destination", "Set Destination");
    /** Source: SkyHanni TeleportPadInventoryNumber.kt; OBSERVED form, example built from its pattern and number table. */
    public static final TextPattern MENU_ITEM = TextPattern.of("world.pad.menu_item",
            "(?i)(?<name>.{1,40}) Teleport Pad", "One Teleport Pad");
    /** Source: Skyblocker TeleportPadFilterTest.java; OBSERVED with both articles. */
    public static final TextPattern WARPED = TextPattern.anchored("chat.world.pad_warped", "Warped from ",
            "^Warped from (?:the )?(?<from>.{1,40}) Teleport Pad to (?:the )?(?<to>.{1,40}) Teleport Pad!$",
            "Warped from the Base Teleport Pad to the Minion Teleport Pad!");
    /** Source: Skyblocker TeleportPadFilterTest.java and SkyHanni ChatFilter.kt; OBSERVED */
    public static final TextPattern UNSET = TextPattern.anchored("chat.world.pad_unset", "This Teleport Pad",
            "^This Teleport Pad does not have a destination set!$",
            "This Teleport Pad does not have a destination set!");

    public static final List<TextPattern> ALL = List.of(TAG, TAG_EMPTY, MENU_TITLE, MENU_ITEM, WARPED, UNSET);

    private PadPatterns() {}
}
