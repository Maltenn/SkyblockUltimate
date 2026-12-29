package io.github.maltenn.skyblockultimate.core.collection;

import io.github.maltenn.skyblockultimate.core.item.Pictures;
import java.util.Locale;

/** Which picture stands for a drop in the collection log. */
public final class LogIcons {
    private LogIcons() {
    }

    /** The item to draw: a SkyBlock id, or a {@code minecraft:} one. Levels and tiers follow a semicolon in {@code id}. */
    public static String icon(String id, String name) {
        int semi = id.indexOf(';');
        String base = semi < 0 ? id : id.substring(0, semi);
        if (base.equals("SKYBLOCK_RANDOM_SKILL_XP")) {
            return "minecraft:experience_bottle";
        }
        if (semi < 0) {
            return id;
        }
        if (name.startsWith("◆")) {
            return Pictures.has(base) ? base : "minecraft:amethyst_shard";
        }
        if (name.toLowerCase(Locale.ROOT).endsWith(" pet")) {
            return Pictures.has("PET:" + base) ? "PET:" + base : "minecraft:bone";
        }
        return base.startsWith("POTION_") ? "minecraft:potion" : "ENCHANTED_BOOK";
    }
}
