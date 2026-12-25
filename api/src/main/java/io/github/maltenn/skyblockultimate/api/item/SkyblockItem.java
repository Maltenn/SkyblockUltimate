package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A SkyBlock item, read from the stack's custom data, name and lore. The reader is lenient: a
 * field the item does not carry is empty or zero, never an error.
 *
 * @param id SkyBlock id, for example {@code HYPERION} or {@code ENCHANTED_BOOK}; empty for an item
 *     that somebody shows in chat, of which only the name and lore are known
 * @param uuid the item's unique id, for items that have one
 * @param name display name without colour codes
 * @param lore lore lines without colour codes
 * @param count stack size
 * @param rarity from the last lore line ({@code LEGENDARY SWORD}), after any recombobulation
 * @param type item type from the same lore line ({@code SWORD}, {@code DUNGEON HELMET}), empty if none
 * @param recombobulated whether a Recombobulator 3000 was applied
 * @param reforge reforge id ({@code fabled}), lower case as the game stores it
 * @param stars dungeon or upgrade stars, 0 to 10 (above 5 are master stars)
 * @param hotPotatoBooks Hot Potato and Fuming Potato Books applied, 0 to 15
 * @param artOfWar whether The Art of War was applied
 * @param enchantments enchantment id ({@code ultimate_wise}) to level
 * @param gems gem slot ({@code JADE_0}) to the quality applied ({@code PERFECT}); unlocked empty slots are absent
 * @param unlockedGemSlots slots unlocked on items whose slots need unlocking
 * @param pet pet data, for pets
 * @param attributes every other custom-data field, as plain Java values (String, Number, Map, List)
 */
@Experimental
public record SkyblockItem(String id, Optional<String> uuid, String name, List<String> lore, int count,
                           Optional<Rarity> rarity, String type, boolean recombobulated, Optional<String> reforge,
                           int stars, int hotPotatoBooks, boolean artOfWar, Map<String, Integer> enchantments,
                           Map<String, String> gems, List<String> unlockedGemSlots, Optional<PetInfo> pet,
                           Map<String, Object> attributes) {
    public SkyblockItem {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(uuid, "uuid");
        Objects.requireNonNull(name, "name");
        lore = List.copyOf(lore);
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(reforge, "reforge");
        enchantments = Map.copyOf(enchantments);
        gems = Map.copyOf(gems);
        unlockedGemSlots = List.copyOf(unlockedGemSlots);
        Objects.requireNonNull(pet, "pet");
        attributes = Map.copyOf(attributes);
    }

    /** A custom-data field the record has no slot for, such as {@code new_years_cake}. */
    public Optional<Object> attribute(String key) {
        return Optional.ofNullable(attributes.get(key));
    }

    /** A numeric custom-data field. */
    public Optional<Number> number(String key) {
        return attribute(key).filter(Number.class::isInstance).map(Number.class::cast);
    }

    /**
     * The id to draw the item with ({@code Ui.itemRow}, {@code Element.ItemIcon}). Every pet shares the id
     * {@code PET}, so a pet's is its type and applied skin: {@code PET:GUARDIAN} or {@code PET:GUARDIAN:WATCHER}.
     */
    public String iconId() {
        return pet.map(p -> "PET:" + p.type() + p.skin().map(s -> ":" + s).orElse("")).orElse(id);
    }

    /** Whether the item is a dungeon item (its lore type line says {@code DUNGEON}). */
    public boolean isDungeonItem() {
        return type.startsWith("DUNGEON");
    }
}
