package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Optional;
import java.util.Set;

/** Island ids go through {@link Islands#id}, so a Hypixel mode ({@code combat_1}) and our id both work. */
final class SlayerAreas {
    enum Verdict { OK, WRONG_AREA, UNKNOWN, NO_SLAYER_AREA, IGNORED }

    static boolean ignored(String id) {
        return switch (Islands.id(id)) {
            case "dungeon", "kuudras_hollow", "garden" -> true;
            default -> false;
        };
    }

    static Set<SlayerLevels> island(String id) {
        return switch (Islands.id(id)) {
            case "hub" -> Set.of(ZOMBIE, WOLF);
            case "spiders_den" -> Set.of(SPIDER);
            case "crimson_isle" -> Set.of(SPIDER, BLAZE);
            case "the_park" -> Set.of(WOLF);
            case "the_end" -> Set.of(ENDERMAN);
            case "the_rift" -> Set.of(VAMPIRE);
            default -> Set.of();
        };
    }

    /** The line of the quest in the sidebar, or null without one that belongs to this island. */
    static SlayerLevels quest(String boss, String island) {
        var tier = SlayerLevels.Tier.parse(boss);
        return tier != null && !ignored(island) && island(island).contains(tier.line()) ? tier.line() : null;
    }

    static Optional<SlayerLevels> area(String name) {
        return WrongPatterns.line(WrongPatterns.AREA, name);
    }

    static Set<SlayerLevels> here(String id, String name) {
        var island = island(id);
        // Galatea has one wolf cave and no other slayer mobs (SkyHanni SlayerApi.kt), so only the cave counts.
        if (Islands.id(id).equals("galatea")) return area(name).filter(WOLF::equals).map(Set::of).orElse(island);
        return area(name).filter(island::contains).map(Set::of).orElse(island);
    }

    static Verdict check(SlayerLevels quest, String id, String name) {
        if (ignored(id)) return Verdict.IGNORED;
        var local = here(id, name);
        if (local.isEmpty()) return Verdict.NO_SLAYER_AREA;
        if (!local.contains(quest)) return Verdict.WRONG_AREA;
        return local.size() == 1 ? Verdict.OK : Verdict.UNKNOWN;
    }

    static String where(SlayerLevels line) {
        return switch (line) {
            case ZOMBIE -> "Hub · Graveyard, Crypts";
            case SPIDER -> "Spider's Den · Burning Desert";
            case WOLF -> "Hub Ruins · The Park";
            case ENDERMAN -> "The End";
            case BLAZE -> "Crimson Isle · Stronghold";
            case VAMPIRE -> "The Rift";
        };
    }

    static String islandName(String id) {
        return switch (Islands.id(id)) {
            case "hub" -> "Hub";
            case "spiders_den" -> "Spider's Den";
            case "crimson_isle" -> "Crimson Isle";
            case "the_park" -> "The Park";
            case "the_end" -> "The End";
            case "the_rift" -> "The Rift";
            default -> "";
        };
    }
}
