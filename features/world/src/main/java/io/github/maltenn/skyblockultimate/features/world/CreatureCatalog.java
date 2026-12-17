package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class CreatureCatalog {
    record Species(String key, String name, boolean rare, String minGriffin) {
        boolean eligible(Optional<String> griffin) {
            return griffin.flatMap(Rarity::parse)
                    .map(rank -> Rarity.parse(minGriffin).map(min -> rank.compareTo(min) >= 0).orElse(true))
                    .orElse(true);
        }

        RareKind kind() {
            return RareKind.of(name).orElse(RareKind.OTHER_RARE);
        }
    }

    private static final List<String> ROWS = load();
    private final Map<String, Species> names = new HashMap<>();
    private final Map<String, Species> cache = new HashMap<>();
    private final Map<String, Species> species = new LinkedHashMap<>();
    private final Map<String, Set<String>> aliases = new HashMap<>();
    private final Set<String> extras;
    private final Set<String> bundled;
    private final List<Species> rares;

    CreatureCatalog(Set<String> extras) {
        this.extras = extras;
        for (String row : ROWS) {
            if (row.isBlank() || row.startsWith("#")) continue;
            String[] fields = row.split(",", -1);
            var entry = new Species(fields[0], fields[1], Boolean.parseBoolean(fields[2]), fields[3]);
            register(entry);
            for (String alias : fields[4].split("\\|")) {
                if (alias.isBlank()) continue;
                names.put(alias.toLowerCase(Locale.ROOT), entry);
                aliases.get(entry.key).add(key(alias));
            }
        }
        bundled = Set.copyOf(species.keySet());
        for (String name : new TreeSet<>(extras)) {
            if (!names.containsKey(name) && !species.containsKey(key(name)))
                register(new Species(key(name), name, true, ""));
        }
        rares = species.values().stream().filter(Species::rare).toList();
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

    Collection<Species> all() { return species.values(); }
    boolean bundled(Species entry) { return bundled.contains(entry.key); }
    List<Species> rares() { return rares; }
    Set<String> keys(Species entry) { return aliases.getOrDefault(entry.key, Set.of(entry.key)); }

    private static String key(String name) {
        String slug = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        return slug.isEmpty() ? "unknown" : slug.equals("all") ? "creature_all" : slug;
    }

    Species resolve(String raw) {
        return cache.computeIfAbsent(Objects.requireNonNullElse(raw, ""), this::identify);
    }

    private Species identify(String raw) {
        String name = raw.strip().replaceAll("\\s+", " ");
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
