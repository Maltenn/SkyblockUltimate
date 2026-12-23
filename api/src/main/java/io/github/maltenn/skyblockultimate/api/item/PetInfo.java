package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * What a pet item carries.
 *
 * @param type pet type, for example {@code ENDER_DRAGON}
 * @param tier the pet's rarity
 * @param level the level from the item name ({@code [Lvl 100] Ender Dragon}), when shown
 * @param exp total pet XP
 * @param heldItem the pet item it holds, as a SkyBlock id
 * @param skin the applied skin id
 * @param uuid owned pet identity (uniqueId before uuid), independent of the stack UUID
 * @param active equipped flag, empty when the server omitted it
 * @param candyUsed number of candies fed to this pet
 */
@Experimental
public record PetInfo(String type, Rarity tier, OptionalInt level, double exp, Optional<String> heldItem,
                      Optional<String> skin, int candyUsed, Optional<UUID> uuid, Optional<Boolean> active) {
    public PetInfo(String type, Rarity tier, OptionalInt level, double exp, Optional<String> heldItem,
                   Optional<String> skin, int candyUsed) {
        this(type, tier, level, exp, heldItem, skin, candyUsed, Optional.empty(), Optional.empty());
    }

    public PetInfo(String type, Rarity tier, OptionalInt level, double exp, Optional<String> heldItem,
                   Optional<String> skin) {
        this(type, tier, level, exp, heldItem, skin, 0);
    }

    public PetInfo {
        Objects.requireNonNull(uuid);
        Objects.requireNonNull(active);
        candyUsed = Math.max(0, candyUsed);
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(heldItem, "heldItem");
        Objects.requireNonNull(skin, "skin");
    }
}
