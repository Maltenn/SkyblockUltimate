package io.github.maltenn.skyblockultimate.features.fishing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class TrophyCatalog {
    record Fish(String key, String name, String idBase, String rarity, double baseChance,
                List<Integer> fillet, String how) {
        String legacyKey() {
            return name.toLowerCase(Locale.ROOT).replace(' ', '_');
        }
    }

    private static final List<Fish> ALL = load();
    private static final Map<String, Fish> KEYS = ALL.stream()
            .collect(Collectors.toUnmodifiableMap(Fish::key, Function.identity()));
    private static final Map<String, Fish> NAMES = ALL.stream()
            .collect(Collectors.toUnmodifiableMap(f -> f.key().replace("_", ""), Function.identity()));

    private TrophyCatalog() {}

    static List<Fish> all() {
        return ALL;
    }

    static Optional<Fish> byKey(String key) {
        return Optional.ofNullable(KEYS.get(key));
    }

    /** Source: SkyHanni TrophyFishApi.kt, Skyblocker TrophySpecialEffects.java; OBSERVED */
    static Optional<Fish> byName(String name) {
        String compact = name.strip().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "").replace("_", "");
        return Optional.ofNullable(NAMES.get(compact));
    }

    private static List<Fish> load() {
        var stream = TrophyCatalog.class.getResourceAsStream("/data/fishing/trophy_fish.csv");
        if (stream == null) throw new IllegalStateException("Missing trophy fish catalogue");
        var fish = new ArrayList<Fish>();
        var keys = new HashSet<String>();
        var names = new HashSet<String>();
        var ids = new HashSet<String>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String line; (line = reader.readLine()) != null;) {
                // Only the final hint may contain commas.
                String[] c = line.split(",", 10);
                if (c.length != 10) throw new IllegalArgumentException(line);
                String how = c[9];
                if (how.startsWith("\"") && how.endsWith("\"") && how.length() >= 2) {
                    how = how.substring(1, how.length() - 1);
                }
                double chance = Double.parseDouble(c[4]);
                if (!keys.add(c[0]) || !names.add(c[1].toLowerCase(Locale.ROOT)) || !ids.add(c[2])
                        || !c[0].matches("[a-z]+(?:_[a-z0-9]+)*")
                        || !c[0].equals(c[1].toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_'))
                        || !c[2].matches("[A-Z0-9_]+") || how.isBlank() || how.contains("\"")
                        || !Set.of("common", "uncommon", "rare", "epic", "legendary").contains(c[3])
                        || !(chance == -1 || chance > 0 && chance <= 100)) {
                    throw new IllegalArgumentException(line);
                }
                List<Integer> fillet = new ArrayList<>();
                for (int i = 5; i <= 8; i++) {
                    int value = Integer.parseInt(c[i]);
                    if (value <= 0 || (!fillet.isEmpty() && value <= fillet.getLast())) {
                        throw new IllegalArgumentException(line);
                    }
                    fillet.add(value);
                }
                fish.add(new Fish(c[0], c[1], c[2], c[3], chance, List.copyOf(fillet), how));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read trophy fish catalogue", e);
        }
        if (fish.size() != 18) throw new IllegalStateException("Expected 18 trophy fish");
        return List.copyOf(fish);
    }
}
