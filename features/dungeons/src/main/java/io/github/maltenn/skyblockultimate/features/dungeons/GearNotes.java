package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Collection;

/**
 * What the player carries that a guide takes off before a boss: Spiritual on a bow for M4, Thorns and Reflection on
 * armor for M5 (Master Mode Guide on the Minecraft Wiki, 884998). Empty when there is nothing.
 */
record GearNotes(String m4, String m5) {
    static final ValueKey<GearNotes> KEY = ValueKey.of("dungeon.gear_notes", GearNotes.class);

    static GearNotes of(Collection<SkyblockItem> carried, Collection<SkyblockItem> worn) {
        boolean spiritual = carried.stream().anyMatch(item -> item.type().endsWith("BOW")
                && item.reforge().filter("spiritual"::equals).isPresent());
        boolean thorns = has(worn, "thorns");
        boolean reflection = has(worn, "reflection");
        return new GearNotes(spiritual ? "Spiritual on your bow" : "", !thorns && !reflection ? ""
                : (thorns && reflection ? "Thorns and Reflection" : thorns ? "Thorns" : "Reflection") + " on your armor");
    }

    private static boolean has(Collection<SkyblockItem> worn, String enchantment) {
        return worn.stream().anyMatch(item -> item.enchantments().containsKey(enchantment));
    }

    String of(String floor) {
        return switch (floor == null ? "" : floor) {
            case "M4" -> m4;
            case "M5" -> m5;
            default -> "";
        };
    }
}
