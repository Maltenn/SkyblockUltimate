package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A player's own choice of creatures. Plain names replace the rarity rule, "-Name" leaves one out of it. */
record CreaturePick(Set<String> only, Set<String> skip) {
    static final CreaturePick NONE = new CreaturePick(Set.of(), Set.of());

    static CreaturePick of(String names) {
        if (names.isBlank()) return NONE;
        Set<String> only = new HashSet<>(), skip = new HashSet<>();
        for (String part : names.split(",")) {
            String name = part.strip().toLowerCase(Locale.ROOT);
            boolean without = name.startsWith("-");
            if (without) name = name.substring(1).strip();
            if (!name.isEmpty()) (without ? skip : only).add(name);
        }
        return new CreaturePick(Set.copyOf(only), Set.copyOf(skip));
    }

    /** "jawbus" is enough for Lord Jawbus. */
    private static boolean matches(Set<String> names, Species species) {
        String full = species.name().toLowerCase(Locale.ROOT);
        for (String name : names) {
            if (full.equals(name) || species.key().equals(name) || (" " + full + " ").contains(" " + name + " ")) return true;
        }
        return false;
    }

    boolean listed() {
        return !only.isEmpty();
    }

    boolean wants(Species species) {
        return matches(only, species) && !skips(species);
    }

    boolean skips(Species species) {
        return matches(skip, species);
    }
}
