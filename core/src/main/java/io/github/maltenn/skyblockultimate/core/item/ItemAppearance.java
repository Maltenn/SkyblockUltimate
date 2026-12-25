package io.github.maltenn.skyblockultimate.core.item;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * How one SkyBlock item is drawn.
 *
 * @param item the modern vanilla item id, such as {@code minecraft:player_head}
 * @param skin the base64 {@code textures} property of a player head, if the item is one
 * @param dyeColor the RGB colour of dyed leather armour, if any
 * @param glint whether the item shows the enchantment glint
 * @param model the item's model in Hypixel's own resource pack, such as
 *     {@code hypixel_skyblock:item/slayer/enderman/weapons/terminator}; only that pack has it
 */
public record ItemAppearance(String item, Optional<String> skin, OptionalInt dyeColor, boolean glint,
                             Optional<String> model) {
    public ItemAppearance {
        Objects.requireNonNull(item);
        Objects.requireNonNull(skin);
        Objects.requireNonNull(dyeColor);
        Objects.requireNonNull(model);
    }

    public ItemAppearance(String item, Optional<String> skin, OptionalInt dyeColor, boolean glint) {
        this(item, skin, dyeColor, glint, Optional.empty());
    }

    public static ItemAppearance of(String item) {
        return new ItemAppearance(item, Optional.empty(), OptionalInt.empty(), false);
    }
}
