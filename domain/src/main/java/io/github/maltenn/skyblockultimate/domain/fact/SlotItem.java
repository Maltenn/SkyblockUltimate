package io.github.maltenn.skyblockultimate.domain.fact;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import java.util.List;
import java.util.Objects;

/**
 * One item in a menu slot, reduced to what SkyBlock parsers need.
 *
 * @param slot slot index within the container part of the menu
 * @param itemId Minecraft item id, for example {@code minecraft:player_head}
 * @param skyblockId the SkyBlock item id from the item's custom data, or null for items without one
 *     (menu buttons, glass panes)
 * @param count stack size
 * @param name display name
 * @param lore lore lines, top to bottom
 * @param auctionItem live bid slot only, omitted from recordings to keep custom data private
 * @param glint whether the item shows the enchantment glint (Hypixel marks done terminal items this way)
 */
public record SlotItem(int slot, String itemId, String skyblockId, int count, GameText name, List<GameText> lore,
        boolean glint, PetIdentity pet, SkyblockItem auctionItem) {
    public SlotItem(int slot, String itemId, String skyblockId, int count, GameText name, List<GameText> lore,
            boolean glint, PetIdentity pet) {
        this(slot, itemId, skyblockId, count, name, lore, glint, pet, null);
    }

    public SlotItem(int slot, String itemId, String skyblockId, int count, GameText name, List<GameText> lore,
            boolean glint) {
        this(slot, itemId, skyblockId, count, name, lore, glint, null);
    }

    public SlotItem(int slot, String itemId, String skyblockId, int count, GameText name, List<GameText> lore) {
        this(slot, itemId, skyblockId, count, name, lore, false);
    }

    public SlotItem {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(name, "name");
        lore = List.copyOf(lore);
    }
}
