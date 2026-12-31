package io.github.maltenn.skyblockultimate.features.items;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;

enum ColorVerdict {
    ORIGINAL("Color"), UNKNOWN("Color"), DYED("Dyed"),
    GLITCHED("Glitched"), CRYSTAL("Crystal"), FAIRY("Fairy"), SPOOK("Spook"), EXOTIC("Exotic");

    /** Seymour's Special Armor, by slot: each piece comes in a color of its own. */
    static final List<String> SEYMOUR = List.of("VELVET_TOP_HAT", "CASHMERE_JACKET", "SATIN_TROUSERS", "OXFORD_SHOES");
    private static final List<String> WITHER = List.of("", "POWER_", "TANK_", "WISE_", "SPEED_");
    static final LocalDate BLACK_SINCE = LocalDate.of(2020, 11, 20);
    final String label;

    ColorVerdict(String label) {
        this.label = label;
    }

    /** Whether its colors are a short known list, so that a player can have them all. */
    boolean collectible() { return this == CRYSTAL || this == FAIRY || this == SPOOK; }

    Set<Integer> palette() {
        return switch (this) {
            case CRYSTAL -> ColorTables.CRYSTAL;
            case FAIRY -> ColorTables.FAIRY;
            case SPOOK -> ColorTables.SPOOK;
            default -> Set.of();
        };
    }

    boolean unusual() {
        return this != ORIGINAL && this != UNKNOWN && this != DYED;
    }

    static ColorVerdict classify(String id, int rgb, boolean dyed, OptionalInt original,
                                 Optional<LocalDate> obtained, Function<String, OptionalInt> lookup) {
        if (dyed) return DYED;
        if (original.isEmpty()) return UNKNOWN;
        if (id.startsWith("STARRED_")) id = id.substring(8);
        if (original.getAsInt() == rgb || normal(id, rgb)) return ORIGINAL;
        if (glitched(id, rgb, obtained, lookup)) return GLITCHED;
        if (ColorTables.CRYSTAL.contains(rgb)) return CRYSTAL;
        if (ColorTables.FAIRY.contains(rgb)) return FAIRY;
        if (id.startsWith("FAIRY_") && ColorTables.SPOOK.contains(rgb)) return SPOOK;
        return EXOTIC;
    }

    private static boolean normal(String id, int rgb) {
        if (SEYMOUR.contains(id) || id.equals("GHOST_BOOTS") || id.startsWith("LEATHER")) return true;
        if (id.startsWith("RANCHER")) return ColorTables.RANCHER.contains(rgb);
        if (id.startsWith("ADAPTIVE_CHESTPLATE")) return ColorTables.ADAPTIVE_CHEST.contains(rgb);
        if (id.startsWith("ADAPTIVE")) return ColorTables.ADAPTIVE.contains(rgb);
        if (id.startsWith("REAPER")) return ColorTables.REAPER.contains(rgb);
        if (id.startsWith("FAIRY")) return ColorTables.FAIRY.contains(rgb);
        if (id.startsWith("CRYSTAL")) return ColorTables.CRYSTAL.contains(rgb);
        return id.contains("SPOOK") && ColorTables.SPOOK.contains(rgb);
    }

    private static boolean glitched(String id, int rgb, Optional<LocalDate> obtained,
                                    Function<String, OptionalInt> lookup) {
        if (id.startsWith("SHARK_SCALE")) return rgb == 0xFFDC51;
        if (id.startsWith("FROZEN_BLAZE")) return rgb == 0xF7DA33;
        if (id.startsWith("BAT_PERSON")) return rgb == 0x606060;
        int index = id.indexOf("WITHER_");
        if (index < 0 || !WITHER.contains(id.substring(0, index))) return false;
        String slot = id.substring(index);
        if (!slot.equals("WITHER_BOOTS") && !slot.equals("WITHER_LEGGINGS")
                && !slot.equals("WITHER_CHESTPLATE") && !slot.equals("WITHER_HELMET")) return false;
        if (rgb == 0 && (obtained.isEmpty() || obtained.get().isBefore(BLACK_SINCE))) return false;
        for (String prefix : WITHER) {
            String other = prefix + slot;
            if (!other.equals(id) && lookup.apply(other).orElse(-1) == rgb) return true;
        }
        return false;
    }
}
