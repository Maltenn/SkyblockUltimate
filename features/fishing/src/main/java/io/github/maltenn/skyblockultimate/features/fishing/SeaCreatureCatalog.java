package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Stable profile keys, independent of display names and chat wording. */
final class SeaCreatureCatalog {
    /**
     * @param counter the tracker's name for it. Every catch asks for all of them, so they are made once.
     * @param since the counter of catches since the last one of a rare species
     */
    record Species(String key, String name, String category, String rarity, boolean rare, List<String> messages,
            String counter, String since) {
        Species(String key, String name, String category, String rarity, boolean rare, List<String> messages) {
            this(key, name, category, rarity, rare, List.copyOf(messages), "species." + key, "since." + key);
        }

        /** Takes no damage right after it appears. */
        boolean immuneAtFirst() {
            return IMMUNE.contains(key);
        }
    }

    /** Source: Feesh SeaCreatures.kt hasSpawnImmunity, which calls its own five seconds not fully exact. */
    static final Set<String> IMMUNE = Set.of("blue_ringed_octopus", "wiki_tiki", "great_white_shark", "yeti",
            "phantom_fisher", "grim_reaper", "fiery_scuttler", "thunder", "abyssal_miner", "nessie",
            "loch_emperor", "frog_prince", "silkbreeze", "giant_isopod");
    private static final List<String> CATEGORIES = List.of("water", "crimson", "hollows", "bayou", "oasis",
            "galatea", "winter", "spooky", "festival", "hotspot", "atoll", "canyon", "other");
    static final List<String> RARITIES = List.of("common", "uncommon", "rare", "epic", "legendary", "mythic");
    private static final Map<String, Species> INDEX = load();
    private static final List<Species> ALL = List.copyOf(INDEX.values());

    private static final Map<String, String> NAMES = catchNames();

    private static Map<String, String> catchNames() {
        Map<String, String> names = new LinkedHashMap<>();
        for (Species species : ALL) {
            for (String line : species.messages()) {
                names.put(line, species.name());
                names.put("Double Hook! " + line, species.name());
            }
        }
        return Map.copyOf(names);
    }

    static String catchName(String line) {
        return NAMES.getOrDefault(line, "");
    }

    private SeaCreatureCatalog() {
    }

    static Optional<Species> byName(String name) {
        return ALL.stream().filter(species -> species.name().equalsIgnoreCase(name.strip())).findFirst();
    }

    /**
     * A corrupted creature carries its mark on both sides of the name: {@code [Lv1] <icons> aCorrupted Squida 300/300❤}.
     * Source: Feesh EntityUtils.kt (a captured tag); OBSERVED
     */
    static final TextPattern CORRUPTED = TextPattern.of("mob.fishing.corrupted",
            "\\SCorrupted (?<name>\\S(?:.*\\S)?)\\S", "aCorrupted Squida", "aCorrupted Sea Guardiana");
    private static final Map<String, Species> MOBS = ALL.stream().collect(
            Collectors.toUnmodifiableMap(species -> species.name().toLowerCase(Locale.ROOT), species -> species));

    /** A mob's name without the marks of a corrupted one. */
    static String plain(String mobName) {
        String name = mobName.strip();
        if (!name.startsWith("Corrupted ", 1)) return name;
        var corrupted = CORRUPTED.compiled().matcher(name);
        return corrupted.matches() ? corrupted.group("name") : name;
    }

    /** The creature a mob's name tag names, also when it is corrupted, or null. */
    static Species ofMob(String mobName) {
        return MOBS.get(plain(mobName).toLowerCase(Locale.ROOT));
    }

    static Optional<Species> byKey(String key) {
        return Optional.ofNullable(INDEX.get(key));
    }

    /** A creature worth telling others about, ignoring case. */
    static Optional<Species> rareByName(String name) {
        return ALL.stream().filter(s -> s.rare() && s.name().equalsIgnoreCase(name)).findFirst();
    }

    static List<Species> all() {
        return ALL;
    }

    static List<String> categories() {
        return CATEGORIES;
    }

    private static Map<String, Species> load() {
        String path = "/data/fishing/sea_creatures.csv";
        var stream = SeaCreatureCatalog.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("Missing " + path);
        Map<String, Species> index = new LinkedHashMap<>();
        Set<String> messages = new HashSet<>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            if (!"key,name,category,rarity,rare,message".equals(reader.readLine())) {
                throw new IllegalStateException("Bad header in " + path);
            }
            for (String line; (line = reader.readLine()) != null;) {
                String[] fields = line.split(",", 6);
                if (fields.length != 6 || !fields[0].matches("[a-z][a-z0-9]*(_[a-z0-9]+)*")
                        || index.containsKey(fields[0]) || fields[1].isBlank() || !CATEGORIES.contains(fields[2])
                        || !RARITIES.contains(fields[3]) || !fields[4].matches("true|false")) {
                    throw new IllegalStateException("Bad or duplicate species in " + path + ": " + line);
                }
                var species = new Species(fields[0], fields[1], fields[2], fields[3],
                        Boolean.parseBoolean(fields[4]), List.of(fields[5].split("\\|", -1)));
                for (String message : species.messages()) {
                    if (message.isBlank() || !messages.add(message)) {
                        throw new IllegalStateException("Blank or duplicate catch in " + path + ": " + line);
                    }
                }
                index.put(species.key(), species);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + path, e);
        }
        if (index.isEmpty()) throw new IllegalStateException("Empty " + path);
        return index;
    }
}
