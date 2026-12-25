package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Safari critters with their biome and shard rarity.
 * Source: NotEnoughUpdates-REPO (MIT) constants/bestiary.json and its shard items.
 */
record SafariCritter(String name, Biome biome, Rarity rarity) {
    enum Biome {
        CAVERN("Cavern", -73, 65, 24), FOREST("Forest", -27, 66, 23), HAUNTED("Haunted", -24, 66, -26),
        ICY("Icy", -74, 65, -24);

        final String display;
        /** Where its way leaves the centre. Source: SkyHanni-REPO (MIT), island graph of the Safari. */
        final Vec3 entrance;

        Biome(String display, int x, int y, int z) {
            this.display = display;
            entrance = new Vec3(x, y, z);
        }

        /** The biome this area name mentions. */
        static Optional<Biome> in(String area) {
            String lower = area.toLowerCase(Locale.ROOT);
            for (var biome : values()) if (lower.contains(biome.display.toLowerCase(Locale.ROOT))) return Optional.of(biome);
            return Optional.empty();
        }

        /** Where all visits begin. No critter lives there. */
        static final String CENTRE = "hypixel:torrhus";

        /** By the game's own biome id. Source: Skysoft SafariZoneState.kt, Skyblocker SkyBlockBiomes.java. */
        static Optional<Biome> ofGame(String id) {
            return Optional.ofNullable(switch (id) {
                case "hypixel:cavern" -> CAVERN;
                case "hypixel:forest" -> FOREST;
                case "hypixel:haunted" -> HAUNTED;
                case "hypixel:icy", "hypixel:icy_caves" -> ICY;
                default -> null;
            });
        }
    }

    private static final Map<String, SafariCritter> ALL = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    static {
        add(Biome.CAVERN, COMMON, "Cavernfish", "Flitter", "Shyworm");
        add(Biome.CAVERN, UNCOMMON, "Driftling");
        add(Biome.CAVERN, RARE, "Chuckwalla", "Rockmite", "Scrappy", "Snoozle");
        add(Biome.CAVERN, EPIC, "Gemzie");
        add(Biome.FOREST, COMMON, "Foxtrot");
        add(Biome.FOREST, UNCOMMON, "Bluebird", "Honeybug", "Treefrog", "Woodchucker");
        add(Biome.FOREST, RARE, "Fluffling", "Hideonfloor", "Parakeet");
        add(Biome.FOREST, LEGENDARY, "Macaw");
        add(Biome.HAUNTED, UNCOMMON, "Areita", "Bloodbat", "Duplico", "Gazer", "Litterbug", "Solsnatcher");
        add(Biome.HAUNTED, RARE, "Gimmiegold", "Hideonwall", "Hideyho");
        add(Biome.HAUNTED, LEGENDARY, "Doomspiral");
        add(Biome.ICY, COMMON, "Strongarm", "Tepid");
        add(Biome.ICY, UNCOMMON, "Polaris", "Shuddersquid");
        add(Biome.ICY, RARE, "Billygoat", "Mantis Shrimp", "Nozzlenose", "Troodon");
        add(Biome.ICY, LEGENDARY, "Wumpa");
    }

    private static void add(Biome biome, Rarity rarity, String... names) {
        for (String name : names) ALL.put(name, new SafariCritter(name, biome, rarity));
    }

    /** By name, with or without the sparkling prefix. */
    static Optional<SafariCritter> of(String name) {
        String plain = name.strip();
        if (plain.regionMatches(true, 0, "SPARKLING ", 0, 10)) plain = plain.substring(10).strip();
        return Optional.ofNullable(ALL.get(plain));
    }

    /** Most common first, then by name. */
    static List<SafariCritter> of(Biome biome) {
        var found = new ArrayList<SafariCritter>();
        for (var critter : ALL.values()) if (critter.biome == biome) found.add(critter);
        found.sort(java.util.Comparator.comparing(SafariCritter::rarity).thenComparing(SafariCritter::name));
        return found;
    }

    static Optional<Integer> color(String name) {
        return of(name).map(critter -> 0xFF000000 | critter.rarity.rgb());
    }
}
