package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import java.util.Optional;

/**
 * What the player wants to carry for one thing they do.
 *
 * @param items in the order they were saved, also those the player leaves out
 */
record Kit(String name, long savedMillis, List<Item> items) {
    static final String PET = "PET";

    Kit {
        items = List.copyOf(items);
    }

    /**
     * @param id SkyBlock id; {@code PET} for the summoned pet, whose key is its name and rarity
     * @param key what prices know it by, which tells apart things that share an id
     * @param print of the very item, empty for stacks and for pieces whose own id was not known
     * @param count how many there were
     * @param out left out: known, but not asked for
     * @param any one is enough, whatever the count was
     */
    record Item(String id, String key, String name, String icon, Optional<String> print, long count, boolean out, boolean any) {
        /** A stack gets used up: half of it is still enough. */
        long need() {
            return any || count < 2 ? 1 : (count + 1) / 2;
        }

        boolean pet() {
            return id.equals(PET);
        }

        Item leaveOut(boolean out) {
            return new Item(id, key, name, icon, print, count, out, any);
        }

        Item anyAmount(boolean any) {
            return new Item(id, key, name, icon, print, count, out, any);
        }

        /** The very same item after an upgrade, a new reforge or a new name. */
        Item called(String id, String key, String name) {
            if (id.equals(this.id) && name.equals(this.name)) return this;
            return new Item(id, key, name, id.equals(this.id) ? icon : id, print, count, out, any);
        }

        /** The same thing in two readings: the very item, else one of its kind. */
        boolean sameAs(Item other) {
            return print.isPresent() && other.print.isPresent() ? print.equals(other.print) : kind(id, key, name, other.id, other.key, other.name);
        }
    }

    /** One id for many things: the id alone does not say that two are the same. */
    private static boolean shared(String id) {
        return switch (id) {
            case PET, "POTION", "ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "ATTRIBUTE_SHARD" -> true;
            default -> false;
        };
    }

    static boolean kind(String id, String key, String name, String otherId, String otherKey, String otherName) {
        if (!id.equals(otherId)) return false;
        // An island chest remembers no price key, so there the name decides.
        return !shared(id) || name.equals(otherName) || key.equals(otherKey) && !key.equals(id);
    }

    List<Item> wanted() {
        return items.stream().filter(item -> !item.out).toList();
    }

    Kit with(List<Item> items) {
        return new Kit(name, savedMillis, items);
    }
}
