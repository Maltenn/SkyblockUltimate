package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class CreatureCatalog {
    record Species(String key, String name, boolean rare, String minGriffin) {
        boolean eligible(Optional<String> griffin) {
            if (minGriffin.isEmpty()) return true; // reading no rarity throws inside, once a second per species
            return griffin.flatMap(Rarity::parse)
                    .map(rank -> Rarity.parse(minGriffin).map(min -> rank.compareTo(min) >= 0).orElse(true))
                    .orElse(true);
        }

        RareKind kind() {
            return RareKind.of(name).orElse(RareKind.OTHER_RARE);
        }
    }

    /** A bundled species with its other names in lower case and their keys. */
    private record Row(Species species, List<String> aliases, List<String> aliasKeys) {}

    private static final Pattern OTHER = Pattern.compile("[^a-z0-9]+");
    private static final Pattern EDGE = Pattern.compile("^_|_$");
    private static final Pattern SPACE = Pattern.compile("\\s+");
    private static final List<Row> ROWS = load().stream().filter(row -> !row.isBlank() && !row.startsWith("#"))
            .map(CreatureCatalog::row).toList();
    private final Map<String, Species> names = new HashMap<>();
    private final Map<String, Species> cache = new HashMap<>();
    private final Map<String, Species> species = new LinkedHashMap<>();
    private final Map<String, Set<String>> aliases = new HashMap<>();
    private final Set<String> extras;
    private final Set<String> bundled;
    private final List<Species> rares;
    /** The first word of every name that counts: a tag without one of them is of another mob. */
    private final String[] words;

    CreatureCatalog(Set<String> extras) {
        this.extras = extras;
        for (Row row : ROWS) {
            register(row.species);
            for (String alias : row.aliases) names.put(alias, row.species);
            aliases.get(row.species.key).addAll(row.aliasKeys);
        }
        bundled = Set.copyOf(species.keySet());
        for (String name : new TreeSet<>(extras)) {
            Species known = names.get(name);
            if (known != null && !known.rare) register(new Species(known.key, known.name, true, known.minGriffin));
            else if (known == null && !species.containsKey(key(name)))
                register(new Species(key(name), name, true, ""));
        }
        rares = species.values().stream().filter(Species::rare).toList();
        words = Stream.concat(names.keySet().stream(), extras.stream())
                .map(name -> name.split(" ", 2)[0]).distinct().toArray(String[]::new);
    }

    private static Row row(String text) {
        String[] fields = text.split(",", -1);
        var others = Arrays.stream(fields[4].split("\\|")).filter(alias -> !alias.isBlank()).toList();
        return new Row(new Species(fields[0], fields[1], Boolean.parseBoolean(fields[2]), fields[3]),
                others.stream().map(alias -> alias.toLowerCase(Locale.ROOT)).toList(),
                others.stream().map(CreatureCatalog::key).toList());
    }

    private static List<String> load() {
        try (var in = CreatureCatalog.class.getResourceAsStream("/data/world/diana_creatures.csv")) {
            return new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8)
                    .lines().skip(1).toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void register(Species entry) {
        species.put(entry.key, entry);
        names.put(entry.name.toLowerCase(Locale.ROOT), entry);
        aliases.put(entry.key, new LinkedHashSet<>(List.of(entry.key)));
    }

    /**
     * Whether a name tag could be of a Diana mob: a known name, a type icon or a hit counter. Every
     * other mob in the Hub is ruled out here, because a pattern match per change of health is dear.
     */
    boolean possible(String tag) {
        for (int i = 0; i < tag.length(); i++) {
            char at = tag.charAt(i);
            if (at == '✿' || at == '❀' || at == '❁' || at == '\uE07E' || tag.regionMatches(true, i, "hit", 0, 3)) return true;
            for (String word : words) {
                if (tag.regionMatches(true, i, word, 0, word.length())) return true;
            }
        }
        return false;
    }

    Collection<Species> all() { return species.values(); }
    boolean bundled(Species entry) { return bundled.contains(entry.key); }
    List<Species> rares() { return rares; }
    Set<String> keys(Species entry) { return aliases.getOrDefault(entry.key, Set.of(entry.key)); }

    private static String key(String name) {
        String slug = EDGE.matcher(OTHER.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("_")).replaceAll("");
        return slug.isEmpty() ? "unknown" : slug.equals("all") ? "creature_all" : slug;
    }

    Species resolve(String raw) {
        return cache.computeIfAbsent(Objects.requireNonNullElse(raw, ""), this::identify);
    }

    private Species identify(String raw) {
        String name = SPACE.matcher(raw.strip()).replaceAll(" ");
        String candidate = name;
        for (int i = 0; i <= 2; i++) {
            Species known = names.get(candidate.toLowerCase(Locale.ROOT));
            if (known != null) {
                if (i == 0 || !known.rare) return known;
                // Delegate tiered rare names to #417, retaining catalogue aliases as a fallback.
                return classified(name).orElse(known);
            }
            int space = candidate.indexOf(' ');
            if (space < 1 || !Character.isUpperCase(candidate.charAt(0))) break;
            candidate = candidate.substring(space + 1);
        }
        var rare = classified(name);
        if (rare.isPresent()) return rare.get();
        String id = key(name);
        // Never strip a possible tier from an unrecognised multi-word name.
        return species.computeIfAbsent(id, k -> new Species(k, name, false, ""));
    }

    private Optional<Species> classified(String name) {
        return RareKind.match(name, extras).filter(kind -> kind != RareKind.OTHER_RARE)
                .map(kind -> species.get(kind.value));
    }
}
