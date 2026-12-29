package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

final class SalvageVerdict {
    private static final Set<String> JUNK = Set.of(
            "DEFUSE_KIT", "TRAINING_WEIGHTS", "DUNGEON_LORE_PAPER", "REVIVE_STONE");

    private SalvageVerdict() {}

    enum Kind { SAFE, KEEP }

    record Verdict(Kind kind, String reason, OptionalDouble value) {}

    record Rules(int keepQuality, long safeValue, boolean keepStarred, boolean keepShiny) {}

    static boolean junk(SkyblockItem item) {
        return JUNK.contains(item.id()) || item.id().equals("POTION")
                && SalvagePatterns.HEALING_VIII_SPLASH.compiled().matcher(item.name()).matches();
    }

    static boolean gear(SkyblockItem item) {
        return item.isDungeonItem() && !item.type().equals("DUNGEON ITEM");
    }

    /** Accessories and the Dungeonbreaker carry the dungeon line too, but nobody salvages them. */
    private static boolean salvaged(SkyblockItem item) {
        return !item.type().endsWith("ACCESSORY") && !item.type().endsWith("PICKAXE");
    }

    /** Value is for the whole stack. A keeper needs no price lookup. */
    static Optional<Verdict> judge(SkyblockItem item, OptionalDouble value, Rules rules) {
        return judge(item, value, rules, false);
    }

    /** @param museum whether the Museum still misses it, the last reason to keep a drop */
    static Optional<Verdict> judge(SkyblockItem item, OptionalDouble value, Rules rules, boolean museum) {
        if (item.pet().isPresent() || !gear(item) && !junk(item)) {
            return Optional.empty();
        }
        var keep = keepReason(item, rules);
        if (keep.isPresent()) {
            return Optional.of(new Verdict(Kind.KEEP, keep.get(), value));
        }
        if (museum && gear(item)) return Optional.of(new Verdict(Kind.KEEP, "missing in your Museum", value));
        if (value.isEmpty() || !Double.isFinite(value.getAsDouble()) || value.getAsDouble() < 0) {
            return Optional.empty();
        }
        if (junk(item)) {
            return Optional.of(new Verdict(Kind.SAFE, "sell", value));
        }
        if (value.getAsDouble() >= rules.safeValue() || !salvaged(item)) {
            return Optional.empty();
        }
        return Optional.of(new Verdict(Kind.SAFE, "~" + Format.coins(value.getAsDouble()), value));
    }

    /**
     * Enchantments the player paid for. A fresh drop has a reforge and enchantments up to level V of its own: all 25
     * drops of a live F5 run did (recording 2026-12-29), so those say nothing.
     */
    private static boolean enchanted(SkyblockItem item) {
        return item.enchantments().entrySet().stream()
                .anyMatch(e -> e.getValue() > 5 || e.getKey().startsWith("ultimate_"));
    }

    private static Optional<String> keepReason(SkyblockItem item, Rules rules) {
        if (item.recombobulated()) {
            return Optional.of("recombobulated");
        }
        var quality = DungeonQualityReading.read(item);
        if (quality.isPresent()) {
            var roll = quality.get();
            if (roll.max() || roll.percent() >= rules.keepQuality()) {
                return Optional.of("quality " + roll.percent() + "/" + DungeonQualityReading.MAX);
            }
        }
        // Some shiny drops have no quality field, so the shared reading can be absent.
        if (rules.keepShiny() && quality.map(DungeonQualityReading.Quality::shiny)
                .orElseGet(() -> item.number("is_shiny").map(Number::intValue).orElse(0) == 1)) {
            return Optional.of("shiny");
        }
        if (rules.keepStarred() && item.stars() > 0) {
            return Optional.of(item.stars() + (item.stars() == 1 ? " star" : " stars"));
        }
        if (item.hotPotatoBooks() > 0 || !item.gems().isEmpty() || item.artOfWar() || enchanted(item)) {
            return Optional.of("upgraded");
        }
        return Optional.empty();
    }
}
