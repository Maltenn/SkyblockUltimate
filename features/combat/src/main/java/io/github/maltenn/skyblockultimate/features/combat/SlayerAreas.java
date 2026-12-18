package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;

import java.util.Optional;
import java.util.Set;

final class SlayerAreas {
    enum Verdict { OK, WRONG_AREA, UNKNOWN, NO_SLAYER_AREA, IGNORED }

    static boolean ignored(String id) {
        return switch (id) {
            case "dungeon", "kuudras_hollow", "kuudra", "garden" -> true;
            default -> false;
        };
    }

    static Set<SlayerLevels> island(String id) {
        return switch (id) {
            case "hub" -> Set.of(ZOMBIE, WOLF);
            case "combat_1" -> Set.of(SPIDER);
            case "crimson_isle" -> Set.of(SPIDER, BLAZE);
            case "foraging_1" -> Set.of(WOLF);
            case "combat_3" -> Set.of(ENDERMAN);
            case "rift" -> Set.of(VAMPIRE);
            default -> Set.of();
        };
    }

    static Optional<SlayerLevels> area(String name) {
        return WrongPatterns.line(WrongPatterns.AREA, name);
    }

    static Set<SlayerLevels> here(String id, String name) {
        var island = island(id);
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
        return switch (id) {
            case "hub" -> "Hub";
            case "combat_1" -> "Spider's Den";
            case "crimson_isle" -> "Crimson Isle";
            case "foraging_1" -> "The Park";
            case "combat_3" -> "The End";
            case "rift" -> "The Rift";
            default -> "";
        };
    }
}
