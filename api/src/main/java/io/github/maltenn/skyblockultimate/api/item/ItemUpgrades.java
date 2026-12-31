package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** Costs in star order, starting at one. Unknown items have no entries. */
@Experimental
public interface ItemUpgrades {
    /** Base salvage returns from the item list. Empty when unavailable. */
    @Experimental
    default List<UpgradeCost> salvages(String id) {
        return List.of();
    }

    /**
     * Whether the item list names a way to salvage it, also when {@link #salvages} cannot say what that gives.
     * False means the list says nothing, not that it cannot be salvaged.
     */
    @Experimental
    default boolean salvageable(String id) {
        return !salvages(id).isEmpty();
    }

    /**
     * Whether the item list lets it be auctioned. Empty when the list does not say, which is no yes. One id can
     * stand for many things: the list refuses every {@code ENCHANTED_BOOK} and {@code ATTRIBUTE_SHARD} at once.
     */
    @Experimental
    default Optional<Boolean> auctionable(String id) {
        return Optional.empty();
    }

    /** Whether the item list lets players trade it. Empty when the list does not say, which is no yes. */
    @Experimental
    default Optional<Boolean> tradeable(String id) {
        return Optional.empty();
    }

    /** How the item list binds it. Empty when the list does not say: an item can still become soulbound in use. */
    @Experimental
    default Optional<Binding> soulbound(String id) {
        return Optional.empty();
    }

    @Experimental
    enum Binding {
        /** To the player. */
        SOLO,
        /** To the co-op. */
        COOP
    }

    /**
     * The Catacombs level the item list asks for once this is a dungeon item. Items that can still be converted
     * have one too. Empty when the list names none.
     */
    @Experimental
    default OptionalInt catacombsLevel(String id) {
        return OptionalInt.empty();
    }

    /** What a player must have reached to use it. Empty when the list names nothing, or nothing readable. */
    @Experimental
    default List<ItemNeed> needs(String id) {
        return List.of();
    }

    /** How the game says one gets it, a sentence. The list has it for accessories; empty when it says nothing. */
    @Experimental
    default Optional<String> source(String id) {
        return Optional.empty();
    }

    /**
     * Whether the item list gives this ordinary item a price to become a dungeon item. Such an item takes no stars
     * before that. Not every one of them has a Catacombs level, and some items with one take stars as they are.
     */
    @Experimental
    default boolean dungeonConvertible(String id) {
        return false;
    }

    /** Catalogue dye colour (0xRRGGBB), even for items without a category. */
    @Experimental
    default OptionalInt defaultColor(String id) {
        return OptionalInt.empty();
    }

    /** The {@link #defaultColor} of every leather piece, by id. Empty until the item list is there. */
    @Experimental
    default Map<String, Integer> defaultColors() {
        return Map.of();
    }

    List<List<UpgradeCost>> starCosts(String id);

    Optional<Prestige> prestige(String id);

    Optional<String> previousTier(String id);

    /**
     * What unlocking each gem slot costs, by the slot name item data uses ({@code SAPPHIRE_1} is the
     * second Sapphire slot). A slot that is open from the start has an empty list, one with unreadable costs is
     * absent, and an item without slots or an unknown item has no entries.
     */
    @Experimental
    default Map<String, List<UpgradeCost>> gemSlotCosts(String id) {
        return Map.of();
    }

    @Experimental
    default Optional<CatalogFacts> facts(String id) {
        return Optional.empty();
    }

    /** A weapon or a piece of armor with its plain stats. Empty for everything else and for gear of the Rift. */
    @Experimental
    default Optional<GearFacts> gear(String id) {
        return Optional.empty();
    }

    /** Every weapon and piece of armor the list has stats for, in no order. */
    @Experimental
    default Collection<GearFacts> allGear() {
        return List.of();
    }

    default Optional<MuseumEntry> museum(String id) {
        return Optional.empty();
    }

    /** Immutable snapshot, including all memberships for shared pieces. */
    default List<MuseumEntry> museumEntries() {
        return List.of();
    }
}
