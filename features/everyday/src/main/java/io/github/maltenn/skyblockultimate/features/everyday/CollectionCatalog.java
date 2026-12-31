package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The collection log's slots: tabs of sources (a boss, a floor, a fishing area), each with the rare
 * items it can drop, its kill count and where it is fought (docs/collection-log.md). Built from
 * {@code skyblockultimate/collection_log.json}, which tools/collection/build_catalog.py writes from
 * the NotEnoughUpdates-REPO drop tables (MIT).
 */
final class CollectionCatalog {
    static final String RESOURCE = "/skyblockultimate/collection_log.json";

    /** How a source counts kills: a trigger, and optionally a field of it that must match. */
    record Count(String label, String trigger, Optional<String> field, Optional<Pattern> match) {
        boolean counts(Map<String, Object> fields) {
            if (field.isEmpty() || match.isEmpty()) return true;
            Object value = fields.get(field.get());
            return value != null && match.get().matcher(String.valueOf(value).strip()).matches();
        }
    }

    /** Where a source is fought; every part that is present must hold. */
    record Where(Optional<Pattern> slayer, Optional<Pattern> floor, Set<String> islands) {
        static final Where ANYWHERE = new Where(Optional.empty(), Optional.empty(), Set.of());

        boolean any() {
            return slayer.isPresent() || floor.isPresent() || !islands.isEmpty();
        }
    }

    /** @param chance per kill, from 0 to 1 */
    record Mob(String name, String place, double chance) {}

    /** @param mobs which drop it and how often, empty when the drop table does not say for each */
    record Item(String id, String name, OptionalDouble chance, List<Mob> mobs) {
        /** "1 in 1,000" for 0.1 %, or empty when the drop table gives no rate. */
        Optional<Long> oneIn() {
            if (chance.isEmpty() || chance.getAsDouble() <= 0) return Optional.empty();
            return Optional.of(Math.round(100 / chance.getAsDouble()));
        }
    }

    record Source(String id, String name, String tab, Optional<Count> count, Where where, List<Item> items) {
        String key(Item item) {
            return id + "/" + item.id();
        }
    }

    record Tab(String name, List<Source> sources) {
        int size() {
            return sources.stream().mapToInt(s -> s.items().size()).sum();
        }
    }

    /** One place an item can come from. */
    record Slot(Source source, Item item, String key, CollectionView.Item empty) {
        Slot(Source source, Item item) {
            this(source, item, source.key(item),
                    new CollectionView.Item(item.id(), item.name(), item.chance(), 0, 0, 0, 0, 0));
        }
    }

    private final List<Tab> tabs;
    private final Map<String, List<Slot>> bySource = new HashMap<>();
    /** By source: its items while the player has none of them, as most sources stay. */
    private final Map<String, List<CollectionView.Item>> untouched = new HashMap<>();
    private final Map<String, List<Slot>> byName = new HashMap<>();
    private final Map<String, List<Slot>> byId = new HashMap<>();
    private final Map<String, Source> sources = new HashMap<>();
    private final int size;

    private CollectionCatalog(List<Tab> tabs) {
        this.tabs = List.copyOf(tabs);
        int n = 0;
        for (Tab tab : tabs) {
            for (Source source : tab.sources()) {
                sources.put(source.id(), source);
                var slots = new ArrayList<Slot>(source.items().size());
                for (Item item : source.items()) {
                    n++;
                    Slot slot = new Slot(source, item);
                    slots.add(slot);
                    String id = item.id().toUpperCase(Locale.ROOT);
                    byId.computeIfAbsent(id, k -> new ArrayList<>()).add(slot);
                    // A book in the inventory is called "Enchanted Book" and its key is ENCHANTMENT_SMITE_6.
                    if (id.indexOf(';') > 0) {
                        byId.computeIfAbsent("ENCHANTMENT_" + id.replace(';', '_'), k -> new ArrayList<>()).add(slot);
                    }
                    for (String key : keys(item.name())) {
                        byName.computeIfAbsent(key, k -> new ArrayList<>()).add(slot);
                    }
                }
                bySource.put(source.id(), List.copyOf(slots));
                untouched.put(source.id(), slots.stream().map(Slot::empty).toList());
            }
        }
        size = n;
    }

    /** A slot by {@link Slot#key}. */
    Optional<Slot> slot(String key) {
        return bySource.getOrDefault(key.substring(0, Math.max(0, key.indexOf('/'))), List.of()).stream()
                .filter(slot -> slot.key().equals(key)).findFirst();
    }

    /** The log in the jar. It never changes, so it is read once and kept for the next island. */
    static CollectionCatalog bundled() {
        return Bundled.CATALOG;
    }

    private static final class Bundled {
        static final CollectionCatalog CATALOG = load();
    }

    private static CollectionCatalog load() {
        try (InputStream in = CollectionCatalog.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return new CollectionCatalog(List.of());
            return parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static CollectionCatalog parse(JsonObject root) {
        var tabs = new ArrayList<Tab>();
        // Most mobs drop several things at the same rate.
        var known = new HashMap<String, Mob>();
        for (JsonElement t : root.getAsJsonArray("tabs")) {
            JsonObject tab = t.getAsJsonObject();
            String tabName = tab.get("name").getAsString();
            var list = new ArrayList<Source>();
            for (JsonElement s : tab.getAsJsonArray("sources")) {
                JsonObject source = s.getAsJsonObject();
                var items = new ArrayList<Item>();
                for (JsonElement i : source.getAsJsonArray("items")) {
                    JsonObject item = i.getAsJsonObject();
                    items.add(new Item(item.get("id").getAsString(), item.get("name").getAsString(),
                            item.has("chance") ? OptionalDouble.of(item.get("chance").getAsDouble()) : OptionalDouble.empty(),
                            item.has("mobs") ? mobs(item.get("mobs").getAsString(), known) : List.of()));
                }
                list.add(new Source(source.get("id").getAsString(), source.get("name").getAsString(), tabName,
                        count(source.getAsJsonObject("kc")), where(source.getAsJsonObject("where")), List.copyOf(items)));
            }
            tabs.add(new Tab(tabName, List.copyOf(list)));
        }
        return new CollectionCatalog(tabs);
    }

    /** {@code Ghost|Dwarven Mines|0.4;...}, in percent. */
    private static List<Mob> mobs(String all, Map<String, Mob> known) {
        var mobs = new ArrayList<Mob>();
        for (String row : all.split(";")) {
            mobs.add(known.computeIfAbsent(row, text -> {
                String[] f = text.split("\\|");
                return new Mob(f[0], f[1].intern(), Double.parseDouble(f[2]) / 100);
            }));
        }
        return List.copyOf(mobs);
    }

    private static Optional<Count> count(JsonObject kc) {
        if (kc == null) return Optional.empty();
        return Optional.of(new Count(kc.has("label") ? kc.get("label").getAsString() : "Kills",
                kc.get("trigger").getAsString(),
                kc.has("field") ? Optional.of(kc.get("field").getAsString()) : Optional.empty(),
                kc.has("match") ? Optional.of(Pattern.compile(kc.get("match").getAsString(), Pattern.CASE_INSENSITIVE))
                        : Optional.empty()));
    }

    private static Where where(JsonObject where) {
        if (where == null) return Where.ANYWHERE;
        var islands = new LinkedHashSet<String>();
        if (where.has("island")) {
            for (String island : where.get("island").getAsString().split("\\|")) islands.add(island.strip());
        }
        return new Where(
                where.has("slayer") ? Optional.of(Pattern.compile(where.get("slayer").getAsString(), Pattern.CASE_INSENSITIVE))
                        : Optional.empty(),
                where.has("floor") ? Optional.of(Pattern.compile(where.get("floor").getAsString(), Pattern.CASE_INSENSITIVE))
                        : Optional.empty(),
                Set.copyOf(islands));
    }

    List<Tab> tabs() {
        return tabs;
    }

    List<Slot> slots(Source source) {
        return bySource.get(source.id());
    }

    List<CollectionView.Item> untouched(Source source) {
        return untouched.get(source.id());
    }

    int size() {
        return size;
    }

    Optional<Source> source(String id) {
        return Optional.ofNullable(sources.get(id));
    }

    /** Every slot an item of this name or id can fill. */
    List<Slot> find(String name, String id) {
        var slots = findById(id);
        return !slots.isEmpty() || name == null ? slots : findByName(keys(name));
    }

    List<Slot> findById(String id) {
        return id == null || id.isBlank() ? List.of() : byId.getOrDefault(id.toUpperCase(Locale.ROOT), List.of());
    }

    List<Slot> findByName(List<String> keys) {
        for (String key : keys) {
            var slots = byName.get(key);
            if (slots != null) return slots;
        }
        return List.of();
    }

    private static final Pattern COLOUR = Pattern.compile("§.");
    private static final Pattern MARKS = Pattern.compile("[\\p{Co}◆✪✦]");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern SIGNS = Pattern.compile("[^\\p{L}\\p{N} ]");
    private static final Set<String> RARITIES = Set.of("common", "uncommon", "rare", "epic", "legendary", "mythic");

    /**
     * The spellings one item goes by, most exact first: the plain name, without an "Enchanted Book
     * (...)" wrapper, the {@code ◆} rune mark, a pet's level or rarity and the word "Pet".
     */
    static List<String> keys(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFKC);
        plain = MARKS.matcher(COLOUR.matcher(plain).replaceAll("")).replaceAll("").toLowerCase(Locale.ROOT);
        plain = SPACES.matcher(plain).replaceAll(" ").strip();
        if (plain.startsWith("enchanted book (") && plain.endsWith(")")) {
            plain = plain.substring("enchanted book (".length(), plain.length() - 1).strip();
        }
        if (plain.startsWith("[lvl ") && plain.indexOf(']') > 0) plain = plain.substring(plain.indexOf(']') + 1).strip();
        var keys = new LinkedHashSet<String>();
        keys.add(squash(plain));
        String pet = plain.endsWith(" pet") ? plain.substring(0, plain.length() - 4) : plain;
        if (!pet.equals(plain)) keys.add(squash(pet));
        int space = pet.indexOf(' ');
        if (space > 0 && RARITIES.contains(pet.substring(0, space))) keys.add(squash(pet.substring(space + 1)));
        keys.remove("");
        return List.copyOf(keys);
    }

    private static String squash(String text) {
        return SPACES.matcher(SIGNS.matcher(text).replaceAll("")).replaceAll(" ").strip();
    }
}
