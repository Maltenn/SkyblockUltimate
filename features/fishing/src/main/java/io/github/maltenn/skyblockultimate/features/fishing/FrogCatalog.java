package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Rarity and how to catch from the item texts, Lotus per tier from Feesh. Sources: trophy_frogs.LICENSE.txt. */
final class FrogCatalog {
    record Frog(String key, String name, String idBase, Rarity rarity, String how, List<Integer> lotus) {}
    record Variant(Frog frog, TrophyTier tier) {}

    private static final Map<String, Frog> KEYS = new HashMap<>();
    private static final Map<String, Frog> NAMES = new HashMap<>();
    private static final Map<String, Variant> ITEMS = new HashMap<>();
    private static final List<Frog> ALL = load();

    private FrogCatalog() {}

    static List<Frog> all() {
        return ALL;
    }

    static Optional<Frog> byKey(String key) {
        return Optional.ofNullable(KEYS.get(key));
    }

    private static String compact(String name) {
        return name.strip().toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "").replace("_", "");
    }

    static Optional<Frog> byName(String name) {
        return Optional.ofNullable(NAMES.get(compact(name)));
    }

    static Optional<Variant> byItemId(String id) {
        return Optional.ofNullable(ITEMS.get(id));
    }

    private static List<Frog> load() {
        var stream = FrogCatalog.class.getResourceAsStream("/data/fishing/trophy_frogs.csv");
        if (stream == null) throw new IllegalStateException("Missing trophy frogs");
        var frogs = new ArrayList<Frog>();
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            if (!"key,name,id_base,rarity,how,lotus".equals(reader.readLine())) throw new IllegalArgumentException("Frog header");
            for (String line; (line = reader.readLine()) != null;) {
                String[] c = line.split(",", -1);
                if (c.length != 6 || c[1].isBlank() || !c[0].equals(c[1].toLowerCase(Locale.ROOT).replace(' ', '_'))
                        || c[2].isEmpty() || !c[2].chars().allMatch(ch -> ch == '_' || ch >= 'A' && ch <= 'Z')) {
                    throw new IllegalArgumentException(line);
                }
                Frog frog = new Frog(c[0], c[1], c[2], Rarity.valueOf(c[3].toUpperCase(Locale.ROOT)), c[4],
                        Arrays.stream(c[5].split("/")).map(Integer::valueOf).toList());
                if (frog.how().isBlank() || frog.lotus().size() != TrophyTier.values().length) {
                    throw new IllegalArgumentException(line);
                }
                if (KEYS.put(c[0], frog) != null || NAMES.put(compact(c[1]), frog) != null) {
                    throw new IllegalArgumentException(line);
                }
                for (var tier : TrophyTier.values()) {
                    if (ITEMS.put(c[2] + "_" + tier, new Variant(frog, tier)) != null) {
                        throw new IllegalArgumentException(line);
                    }
                }
                frogs.add(frog);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        if (frogs.size() != 12) throw new IllegalStateException("Expected twelve trophy frogs");
        return List.copyOf(frogs);
    }
}
