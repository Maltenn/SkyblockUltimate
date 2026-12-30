package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * The shards that come with the mod: their names, attributes and the creatures known to drop them. The list is not
 * complete: a shard without a creature may come from fusion, a shop or a creature nobody wrote down.
 */
final class ShardCatalog {
    /** @param chance such as 2%, empty when it is not known */
    record Source(String who, String place, String needs, String chance) {
        /** Whether this is the island of that id. */
        boolean on(String island) {
            return switch (place) {
                case "The Catacombs" -> island.equals("dungeon");
                case "Any water" -> false;
                // The Safari's biomes follow its name.
                default -> !island.isEmpty() && island.equals(place.split(",", 2)[0].toLowerCase(Locale.ROOT)
                        .replace("'", "").replace(' ', '_'));
            };
        }

        /** What else is needed, and the chance. */
        String more() {
            var text = new StringJoiner(" · ");
            if (!needs.isEmpty()) text.add(needs);
            if (!chance.isEmpty()) text.add(chance + " chance");
            return text.toString();
        }
    }

    /** @param open can be syphoned at any Hunting level: its attribute is older than the skill */
    record Shard(String name, String id, String code, String attribute, boolean open, List<Source> sources) {
        /** The Hunting level its rarity needs before it can be syphoned. */
        int hunting() {
            return open ? 0 : ShardLevels.Rarity.fromLetter(code.substring(0, 1)).map(rarity -> rarity.ordinal() * 5).orElse(0);
        }

        /** A complete menu can omit locked attributes. Chameleon cannot be syphoned. */
        Optional<AttributeEntry> unlock() {
            if (id.equals("SHARD_CHAMELEON")) return Optional.empty();
            return Optional.of(new AttributeEntry(attribute, name, id, ShardLevels.Rarity.fromLetter(code.substring(0, 1)),
                    Integer.parseInt(code.substring(1)), Optional.empty(), 0, 1, fromNothing().orElse(-1),
                    Optional.empty(), true, -1));
        }

        /** What an attribute nobody has begun needs in all. */
        OptionalInt fromNothing() {
            return ShardLevels.Rarity.fromLetter(code.substring(0, 1)).map(rarity ->
                    ShardLevels.toMax(rarity, 0, 1)).orElse(OptionalInt.empty());
        }

        /** Those of this island first. */
        List<Source> from(String island) {
            return sources.stream().sorted(Comparator.comparing(source -> !source.on(island))).toList();
        }
    }

    private static final Map<String, Shard> BY_ID = new LinkedHashMap<>();
    private static final Map<String, Shard> BY_NAME = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private static final Map<String, Shard> BY_ATTRIBUTE = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    static {
        for (var shard : load()) {
            BY_ID.put(shard.id(), shard);
            BY_NAME.put(shard.name(), shard);
            BY_ATTRIBUTE.put(shard.attribute(), shard);
        }
    }

    private ShardCatalog() {}

    static Collection<Shard> all() { return Collections.unmodifiableCollection(BY_ID.values()); }
    static Optional<Shard> byId(String id) { return Optional.ofNullable(BY_ID.get(id)); }
    static Optional<Shard> byAttribute(String name) { return Optional.ofNullable(BY_ATTRIBUTE.get(name.strip())); }

    /** By the shard's name, with or without the word Shard. */
    static Optional<Shard> byName(String name) {
        String plain = name.strip();
        var found = BY_NAME.get(plain);
        if (found == null && plain.toLowerCase(Locale.ROOT).endsWith(" shard")) {
            found = BY_NAME.get(plain.substring(0, plain.length() - 6).strip());
        }
        return Optional.ofNullable(found);
    }

    /** Up to {@code most} rows on who drops it. Empty when no creature is known. */
    static List<Element> rows(String id, String island, int most) {
        var shard = BY_ID.get(id);
        if (shard == null || shard.sources().isEmpty()) return List.of();
        String here = Islands.id(island);
        var from = shard.from(here);
        // One hidden line needs as much room as saying so.
        int shown = from.size() <= most + 1 ? from.size() : most;
        var rows = new ArrayList<Element>();
        for (var source : from.subList(0, shown)) {
            rows.add(Ui.row(source.who(), source.place() + (source.on(here) ? " · here" : "")));
            if (!source.more().isEmpty()) rows.add(Ui.hint(source.more()));
        }
        if (from.size() > shown) rows.add(Ui.hint("+" + (from.size() - shown) + " more"));
        return rows;
    }

    private static List<Shard> load() {
        try (var stream = ShardCatalog.class.getResourceAsStream("/data/foraging/shards.tsv")) {
            if (stream != null) return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // The menus still tell the names and levels.
        }
        return List.of();
    }

    static List<Shard> parse(String tsv) {
        var shards = new ArrayList<Shard>();
        var sources = new ArrayList<Source>();
        for (String line : tsv.lines().toList()) {
            String[] row = line.split("\t", -1);
            if (row[0].equals("S") && (row.length == 4 || row.length == 5)) {
                sources = new ArrayList<>();
                // Critters of the Safari have a list of their own, with their biome.
                var critter = SafariCritter.of(row[1]);
                if (critter.isPresent()) {
                    sources.add(new Source(critter.get().name(), "Safari, " + critter.get().biome().display, "", ""));
                }
                shards.add(new Shard(row[1], ShardIds.productId(row[1]), row[2], row[3],
                        row.length == 5 && row[4].equals("open"), Collections.unmodifiableList(sources)));
            } else if (row[0].equals("D") && row.length == 5) {
                sources.add(new Source(row[1], row[2], row[3], row[4]));
            }
        }
        return shards;
    }
}
