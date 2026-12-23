package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Plain names for values and events. The build lists every id with its type and its feature
 * ({@code platform/studio-names.gradle}); the name of the feature is the group, and the rest of the id is
 * the name, except for the common ones below.
 */
public final class Names {
    public enum Kind { NUMBER, TIME, TEXT, YESNO }

    /** One value or event. */
    public record Entry(String id, String name, String group, Kind kind, List<String> fields) {
        /** The name with its group where it says too little alone, such as "Level". */
        public String full() {
            return name.contains(" ") || PLAIN.containsKey(id) || PLAIN_EVENTS.containsKey(id) || group.isEmpty() || group.equals(COMMON) || group.equals(THIS_EVENT) || name.equalsIgnoreCase(group)
                    ? name : group + ": " + name;
        }
    }

    public static final String COMMON = "Common";
    public static final String THIS_EVENT = "From this event";

    /** What most players want first, in the order they are listed. */
    private static final Map<String, String> PLAIN = plain(
            "skyblock.purse", "Purse", "skyblock.bank", "Bank", "coins.per_hour", "Coins per hour",
            "coins.session", "Coins this session", "skyblock.bits", "Bits", "skyblock.gems", "Gems",
            "cookie.seconds_left", "Booster Cookie time left",
            "skyblock.area", "Place", "skyblock.tab.area", "Island", "skyblock.island", "Island id", "skyblock.server", "Server",
            "skyblock.profile", "Profile", "skyblock.level", "SkyBlock level", "skyblock.objective", "Objective",
            "clock.date", "SkyBlock date", "clock.time", "SkyBlock time", "clock.local", "Real time", "clock.local_hour", "Real hour (0 to 23)",
            "skyblock.health", "Health", "skyblock.max_health", "Most health", "skyblock.mana", "Mana",
            "skyblock.max_mana", "Most mana", "skyblock.overflow_mana", "Overflow mana", "skyblock.defense", "Defense",
            "pet.name", "Pet", "pet.level", "Pet level", "pet.rarity", "Pet rarity", "pet.xp_percent", "Pet progress in %",
            "skill.last", "Last skill", "skill.xp_per_hour", "Skill XP per hour", "skill.session_xp", "Skill XP this session",
            "skill.next_level_seconds", "Time to next skill level",
            "drop.last_item", "Last rare drop", "drop.session_count", "Rare drops this session",
            "slayer.boss", "Slayer boss", "slayer.kills_left", "Kills to the slayer boss", "slayer.bosses_session", "Slayer bosses this session",
            "dungeon.score", "Dungeon score", "dungeon.secrets_found", "Secrets found",
            "garden.pests", "Pests", "garden.visitors", "Garden visitors", "skyblock.brass", "Brass",
            "mining.commissions_done", "Commissions done", "mining.forge_ready", "Forge items ready",
            "quiver.arrows", "Arrows", "inventory.empty_slots", "Free inventory slots", "party.size", "Party size",
            "mayor.name", "Mayor", "connection.ping", "Ping", "connection.tps", "Server TPS");

    /** The same for events. */
    private static final Map<String, String> PLAIN_EVENTS = plain(
            "event.starting_soon", "A SkyBlock event starts soon", "event.started", "A SkyBlock event starts",
            "drop.rare", "A rare drop", "auction.sold", "An auction is sold", "auction.outbid", "Someone outbids you",
            "slayer.boss_spawned", "The slayer boss appears", "slayer.boss_slain", "The slayer boss is slain",
            "garden.visitor_arrived", "A Garden visitor arrives", "garden.pests", "Pests appear",
            "dungeon.run_finished", "A dungeon run ends", "mining.forge_ready", "A Forge item is ready",
            "inventory.full", "Your inventory is full", "pet.changed", "Your pet changes", "server.joined", "You join a server");

    private static final Map<String, String> SHORT = Map.ofEntries(Map.entry("xp", "XP"), Map.entry("hp", "HP"),
            Map.entry("npc", "NPC"), Map.entry("dps", "DPS"), Map.entry("fps", "FPS"), Map.entry("tps", "TPS"),
            Map.entry("bps", "blocks per second"), Map.entry("rng", "RNG"), Map.entry("hotm", "HotM"),
            Map.entry("hotf", "HotF"), Map.entry("id", "ID"), Map.entry("eta", "time left"), Map.entry("ms", "milliseconds"),
            Map.entry("mf", "Magic Find"), Map.entry("ah", "AH"), Map.entry("pv", "PV"), Map.entry("hud", "HUD"));
    private static final Map<String, String> GROUPS = Map.of("skyblock", "SkyBlock", "clock", "Clock", "event", "SkyBlock events",
            "sbu", "Mod", "world", "World", "items", "Items", "fishing", "Fishing", "dungeon", "Dungeons", "foraging", "Foraging");
    private static final Set<String> NUMBERS = Set.of("Long", "Integer", "Double", "Float", "Short");
    private static final Set<String> TEXTS = Set.of("String", "SkyblockDate");

    private final List<Entry> values = new ArrayList<>();
    private final List<Entry> events = new ArrayList<>();
    private final Map<String, Entry> byId = new HashMap<>();
    private final Map<String, Entry> eventById = new HashMap<>();
    /** Values that a line of text cannot show, such as a whole card. */
    private final Set<String> unusable = new java.util.HashSet<>();
    private final Set<String> dates = new java.util.HashSet<>();

    /**
     * @param lines what the build wrote; see {@code studio-names.gradle}
     * @param featureName the name a player knows a feature by, or empty
     */
    public Names(Collection<String> lines, Function<String, String> featureName) {
        for (String line : lines) {
            String[] part = line.split("\t", -1);
            if (part.length < 3 || part[1].startsWith("hud.")) continue;
            boolean event = part[0].equals("e");
            String feature = part[event ? 2 : 3];
            String known = feature.isEmpty() ? "" : Objects.requireNonNullElse(featureName.apply(feature), "");
            String group = known.isBlank() ? group(part[1]) : known;
            if (event) {
                String name = PLAIN_EVENTS.getOrDefault(part[1], derived(part[1], feature, Kind.TEXT));
                var fields = part.length < 4 || part[3].isEmpty() ? List.<String>of() : List.of(part[3].split(","));
                var entry = new Entry(part[1], name, group, Kind.TEXT, fields);
                events.add(entry);
                eventById.put(entry.id(), entry);
                continue;
            }
            Kind kind = kind(part[1], part[2]);
            if (kind == null) {
                unusable.add(part[1]);
                continue;
            }
            if (part[2].equals("SkyblockDate")) dates.add(part[1]);
            add(part[1], group, feature, kind);
        }
    }

    private void add(String id, String group, String feature, Kind kind) {
        var entry = new Entry(id, PLAIN.getOrDefault(id, derived(id, feature, kind)), group, kind, List.of());
        values.add(entry);
        byId.put(id, entry);
    }

    /** Adds the values that are there now and that the build could not see, such as one per timer. */
    public void learn(Set<Id> published, Function<Id, Object> now) {
        for (Id id : published) {
            String key = id.value();
            if (byId.containsKey(key) || unusable.contains(key) || key.startsWith("hud.")) continue;
            Object value = now.apply(id);
            // Without a value its type is not known, and it may be a card. It is asked again next time.
            if (value == null) continue;
            Kind kind = kind(key, value instanceof SkyblockDate ? "SkyblockDate" : value.getClass().getSimpleName());
            if (value instanceof SkyblockDate) dates.add(key);
            if (kind == null) unusable.add(key);
            else add(key, group(key), "", kind);
        }
    }

    /** Whether a condition can compare it with what a player writes. A date is compared by its inner text. */
    boolean comparable(Entry entry) {
        return !dates.contains(entry.id());
    }

    /** All values, the ones of one group together. */
    public List<Entry> values() {
        return sorted(values);
    }

    public List<Entry> events() {
        return sorted(events);
    }

    /** The common ones first, in the order above, then every group. */
    private static List<Entry> sorted(List<Entry> all) {
        return all.stream().sorted(java.util.Comparator.comparing(Entry::group, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public List<Entry> commonValues() {
        return PLAIN.keySet().stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    public List<Entry> commonEvents() {
        return PLAIN_EVENTS.keySet().stream().map(eventById::get).filter(Objects::nonNull).toList();
    }

    /** The ids with a name of their own that the list does not have, so none stays behind after a rename. */
    public List<String> unknown() {
        return java.util.stream.Stream.concat(PLAIN.keySet().stream().filter(id -> !byId.containsKey(id)),
                PLAIN_EVENTS.keySet().stream().filter(id -> !eventById.containsKey(id))).toList();
    }

    public Optional<Entry> value(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<Entry> event(String id) {
        return Optional.ofNullable(eventById.get(id));
    }

    /** The name of a value, also for one nobody lists. */
    public String name(String id) {
        var entry = byId.get(id);
        if (entry != null) return entry.full();
        String name = derived(id, "", Kind.TEXT);
        return name.isEmpty() ? id : name;
    }

    /** A field of an event. */
    public static Entry field(String key) {
        String name = switch (key) {
            case "message" -> "The whole line";
            case "name" -> "Name";
            default -> key.chars().allMatch(Character::isDigit) ? "Part " + key : sentence(List.of(key.split("_")));
        };
        return new Entry(key, name, THIS_EVENT, Samples.fieldKind(key), List.of());
    }

    static Kind kind(String id, String type) {
        if (type.equals("Boolean")) return Kind.YESNO;
        if (TEXTS.contains(type)) return Kind.TEXT;
        if (!NUMBERS.contains(type)) return null;
        String last = id.substring(id.lastIndexOf('.') + 1);
        // Points in time are seconds too, but not a length.
        return last.matches("(.*_)?(seconds|eta|seconds_left|time_left)") ? Kind.TIME : Kind.NUMBER;
    }

    private static String group(String id) {
        String first = id.substring(0, id.indexOf('.') < 0 ? id.length() : id.indexOf('.'));
        return GROUPS.getOrDefault(first, sentence(List.of(first.split("_"))));
    }

    /** {@code combat.kuudra_build_piles_left} of the feature {@code combat.kuudra_build} is "Piles left". */
    static String derived(String id, String feature, Kind kind) {
        for (SkyblockEvent event : SkyblockEvent.values()) {
            if (id.equals("event." + event.id() + ".seconds")) return "Time to " + event.displayName();
            if (id.equals("event." + event.id() + ".active")) return event.displayName() + " is on";
        }
        List<String> parts = List.of(id.split("\\."));
        var words = new ArrayList<String>();
        for (String part : parts.size() < 2 ? parts : parts.subList(1, parts.size())) words.addAll(List.of(part.split("_")));
        List<String> own = feature.isEmpty() ? List.of() : List.of(feature.substring(feature.lastIndexOf('.') + 1).split("_"));
        if (words.size() > own.size() && words.subList(0, own.size()).equals(own)) words.subList(0, own.size()).clear();
        if (kind == Kind.TIME) {
            int at = words.lastIndexOf("seconds");
            if (at >= 0) words.set(at, "time");
        }
        return sentence(words);
    }

    static String words(String key) {
        return sentence(List.of(key.split("_")));
    }

    private static String sentence(List<String> words) {
        String text = String.join(" ", words.stream().filter(w -> !w.isEmpty()).map(w -> SHORT.getOrDefault(w, w)).toList());
        return text.isEmpty() ? "" : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }

    private static Map<String, String> plain(String... pairs) {
        var out = new LinkedHashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) out.put(pairs[i], pairs[i + 1]);
        return out;
    }

    /** As {@link #match}, with what most players look for before the many of one feature. */
    static int rank(Entry entry, String query) {
        int match = match(entry, query);
        boolean common = PLAIN.containsKey(entry.id()) || PLAIN_EVENTS.containsKey(entry.id());
        return match < 0 ? -1 : common && match < 3 ? match : match + 3;
    }

    /** Whether each word stands somewhere in the name, the group or the id: 0 for the best match, -1 for none. */
    static int match(Entry entry, String query) {
        String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        String name = entry.name().toLowerCase(Locale.ROOT);
        if (name.startsWith(query.toLowerCase(Locale.ROOT).strip())) return 0;
        if (Arrays.stream(words).allMatch(name::contains)) return 1;
        String more = name + " " + entry.group().toLowerCase(Locale.ROOT);
        if (Arrays.stream(words).allMatch(more::contains)) return 2;
        String all = more + " " + entry.id() + " " + entry.id().replace('_', ' ').replace('.', ' ');
        return Arrays.stream(words).allMatch(all::contains) ? 3 : -1;
    }
}
