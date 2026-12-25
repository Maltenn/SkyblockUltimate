package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared declarations for the dungeon cleanup reader and domain catalogue. */
@Experimental
public final class DungeonTags {
    private DungeonTags() {}

    public static final String BLESSING_ITEM = "Blessing of (?<type>[A-Za-z]+) (?<level>[IVXLCDM]+)";

    /** Source: SkyHanni DungeonHideItems.kt (prefix); OBSERVED */
    public static final TextPattern SUPERBOOM = TextPattern.of("tag.dungeon.cleanup.superboom",
            "^Superboom TNT.*$", "Superboom TNT");
    /** Source: SkyHanni DungeonHideItems.kt (prefix); OBSERVED */
    public static final TextPattern BLESSING = TextPattern.of("tag.dungeon.cleanup.blessing",
            "^(?:" + BLESSING_ITEM + "|Blessing of .+)$", "Blessing of Power V", "Blessing of Time V");
    /** Source: SkyHanni DungeonHideItems.kt; OBSERVED */
    public static final TextPattern STONE = TextPattern.of("tag.dungeon.cleanup.revive_stone",
            "^Revive Stone$", "Revive Stone");
    /** Source: SkyHanni DungeonHideItems.kt; OBSERVED */
    public static final TextPattern FLESH = TextPattern.of("tag.dungeon.cleanup.premium_flesh",
            "^Premium Flesh$", "Premium Flesh");
    /** SkyHanni DungeonHideItems.kt supplies only prefixes; the text after them needs a recording. Source: prefixes only; UNVERIFIED */
    public static final TextPattern ORB = TextPattern.of("tag.dungeon.cleanup.healer_orb",
            "^(?:DAMAGE|ABILITY DAMAGE|DEFENSE) .*$", "DAMAGE ", "ABILITY DAMAGE ", "DEFENSE ");
}
