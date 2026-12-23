package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.UUID;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * An item in a menu slot, as plain text.
 *
 * @param slot slot index within the menu, not counting the player's inventory
 * @param itemId Minecraft item id, for example {@code minecraft:player_head}
 * @param skyblockId SkyBlock item id, empty for menu buttons and panes
 * @param name display name without colour codes
 * @param lore lore lines without colour codes
 * @param nameColor first legacy name colour, ignoring resets and formatting, or zero if absent
 * @param glint whether the item shows the enchantment glint (Hypixel marks done terminal items this way)
 */
@Experimental
public record MenuItem(int slot, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore,
        boolean glint, char nameColor, Optional<PetIdentity> pet) {
    /** Only the identity fields for pairing a pet with this cell. UUID and active may be absent (null). */
    @Experimental
    public record PetIdentity(UUID uuid, Rarity tier, Boolean active) {}

    public MenuItem(int slot, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore,
            boolean glint, char nameColor) {
        this(slot, itemId, skyblockId, count, name, lore, glint, nameColor, Optional.empty());
    }

    public MenuItem(int slot, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore,
            boolean glint) {
        this(slot, itemId, skyblockId, count, name, lore, glint, '\0');
    }

    public MenuItem(int slot, String itemId, Optional<String> skyblockId, int count, String name, List<String> lore) {
        this(slot, itemId, skyblockId, count, name, lore, false);
    }

    public MenuItem {
        Objects.requireNonNull(pet);
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(skyblockId, "skyblockId");
        Objects.requireNonNull(name, "name");
        lore = List.copyOf(lore);
    }

    /** The value of a {@code Key: value} lore line, for example {@code loreValue("Cost")}. */
    public Optional<String> loreValue(String key) {
        String prefix = key + ":";
        for (String line : lore) {
            String stripped = line.strip();
            if (stripped.startsWith(prefix)) {
                return Optional.of(stripped.substring(prefix.length()).strip());
            }
        }
        return Optional.empty();
    }
}
