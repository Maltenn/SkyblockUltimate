package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.AbilityLore;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Set;
import java.util.regex.Pattern;

/** Which of the things a player happens to carry belong to a kit, and which were only picked up. */
final class KitSort {
    /** Used up while playing, though nothing in their lore says so. */
    private static final Set<String> USED = Set.of("ENDER_PEARL", "SUPERBOOM_TNT", "SPIRIT_LEAP", "DUNGEON_DECOY", "POTION", "BOOSTER_COOKIE");
    /** The type is not known of what lies in a sack or a chest, only the id. */
    private static final Pattern USED_IDS = Pattern.compile("(?!BOX_OF_).+_(?:BAIT|ARROW_POISON)");
    private static final Set<String> USED_TYPES = Set.of("BAIT", "ARROW", "ARROW POISON", "DUNGEON ITEM");
    /** Nobody uses these from the inventory: they are loot, or go on something else. */
    private static final Set<String> LOOT = Set.of("PET", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD");
    private static final Set<String> LOOT_TYPES = Set.of("PET ITEM", "REFORGE STONE", "COSMETIC", "DYE", "TRAVEL SCROLL", "POWER STONE");

    private KitSort() {}

    /** Never part of any kit, not even as something left out. */
    static boolean button(SkyblockItem item) {
        return item.id().isBlank() || item.id().equals("SKYBLOCK_MENU");
    }

    /** @param item from the inventory: what is worn always belongs */
    static boolean belongs(SkyblockItem item) {
        if (item.pet().isPresent() || LOOT.contains(item.id()) || LOOT_TYPES.contains(item.type())) return false;
        // Only tools, weapons, armor and the like have an id of their own.
        if (item.uuid().filter(id -> !id.isBlank()).isPresent()) return !freshDrop(item);
        return USED.contains(item.id()) || USED_IDS.matcher(item.id()).matches() || USED_TYPES.contains(item.type()) || ConsumeHints.consumable(item)
                || !AbilityLore.read(item).isEmpty();
    }

    /** Armor from a dungeon mob, for salvage. It comes with a reforge and enchantments, so those say nothing. */
    private static boolean freshDrop(SkyblockItem item) {
        boolean armor = item.type().endsWith("HELMET") || item.type().endsWith("CHESTPLATE")
                || item.type().endsWith("LEGGINGS") || item.type().endsWith("BOOTS");
        return armor && item.attribute("baseStatBoostPercentage").isPresent() && item.stars() == 0 && item.hotPotatoBooks() == 0
                && !item.recombobulated() && !item.artOfWar() && item.gems().isEmpty();
    }
}
