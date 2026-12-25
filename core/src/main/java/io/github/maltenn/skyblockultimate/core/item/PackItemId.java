package io.github.maltenn.skyblockultimate.core.item;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The name Catharsis resource packs (FurfSky Reborn, Hypixel Plus) give a SkyBlock item, without its
 * {@code skyblock:} namespace: {@code hyperion}, {@code ink_sack.4}, {@code pets/bee}. The rules are in
 * Catharsis' pack guide, "SkyBlock Textures".
 */
public final class PackItemId {
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");
    private static final Pattern LEVEL = Pattern.compile("_\\d+$");

    private PackItemId() {
    }

    /** From one of our icon or price keys. Empty when the key names nothing a pack could texture. */
    public static Optional<String> of(String key) {
        String id = key.toLowerCase(Locale.ROOT);
        if (id.startsWith("pet:")) {
            // PET:BEE or PET:BEE:SKIN; packs know the type only.
            return path("pets/", id.substring(4).replaceFirst(":.*", ""));
        }
        if (id.startsWith("enchantment_")) {
            return path("enchantments/", LEVEL.matcher(id.substring("enchantment_".length())).replaceFirst(""));
        }
        int tier = id.indexOf(';');
        if (tier >= 0) {
            String name = id.substring(0, tier);
            if (name.startsWith("attribute_shard")) {
                return Optional.empty(); // packs name shards after the creature, which the key does not say
            }
            if (name.startsWith("potion_")) {
                return path("potions/", name.substring("potion_".length()));
            }
            return name.endsWith("_rune") ? path("runes/", name.substring(0, name.length() - "_rune".length()))
                    : path("pets/", name);
        }
        return path("", id.replace(':', '.'));
    }

    private static Optional<String> path(String folder, String name) {
        return PATH.matcher(name).matches() ? Optional.of(folder + name) : Optional.empty();
    }
}
