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
 * ({@code platform/studio-names.gradle}); the name of the feature is the group, {@link NameWords} makes a name
 * of the rest, and {@code names.tsv} has the names that need a person. The common ones stand below.
 */
public final class Names {
    public enum Kind { NUMBER, TIME, TEXT, YESNO }

    /**
     * One value or event.
     *
     * @param area the part of the mod its group belongs to, such as "Dungeons", or empty
     * @param inner a fact about how the mod shows or reads something: only a search finds it
     */
    public record Entry(String id, String name, String area, String group, Kind kind, List<String> fields, boolean inner) {
        /** The name with its group, for where the group does not stand above it. */
        public String full() {
            return group.isEmpty() || group.equals(COMMON) || group.equals(THIS_EVENT) || PLAIN.containsKey(id) || PLAIN_EVENTS.containsKey(id)
                    || name.toLowerCase(Locale.ROOT).contains(group.toLowerCase(Locale.ROOT)) ? name : name + " (" + group + ")";
        }

        /** What stands above its group in a list. */
        public String heading() {
            return area.isEmpty() || area.equals(group) ? group : area + " \u00b7 " + group;
        }
    }

    private static final String BY_HAND = "/skyblockultimate/studio/names.tsv";
    public static final String COMMON = "Common";
    public static final String THIS_EVENT = "From this event";

    /** What most players want first, in the order they are listed. */
    private static final Map<String, String> PLAIN = plain(
            "skyblock.purse", "Purse", "skyblock.bank", "Bank", "coins.per_hour", "Coins per hour",
            "coins.session", "Coins this session", "skyblock.bits", "Bits", "skyblock.gems", "Gems",
            "cookie.seconds_left", "Booster Cookie time left",
            "skyblock.area", "Place", "skyblock.tab.area", "Island", "skyblock.island", "Island code", "skyblock.server", "Server",
            "skyblock.profile", "Profile", "skyblock.level", "SkyBlock level", "skyblock.objective", "Objective",
            "clock.date", "SkyBlock date", "clock.time", "SkyBlock time", "clock.local", "Real time", "clock.local_hour", "Real hour (0 to 23)",
            "skyblock.health", "Health", "skyblock.max_health", "Max health", "skyblock.mana", "Mana",
            "skyblock.max_mana", "Max mana", "skyblock.overflow_mana", "Overflow mana", "skyblock.defense", "Defense",
            "pet.name", "Pet", "pet.level", "Pet level", "pet.rarity", "Pet rarity", "pet.xp_percent", "Pet progress in %",
            "skill.last", "Last skill", "skill.xp_per_hour", "Skill XP per hour", "skill.session_xp", "Skill XP this session",
            "skill.next_level_seconds", "Time to next skill level",
            "drop.last_item", "Last rare drop", "drop.session_count", "Rare drops this session",
            "slayer.boss", "Slayer boss", "slayer.kills_left", "Kills to the slayer boss", "slayer.bosses_session", "Slayer bosses this session",
            "dungeon.score", "Dungeon score", "dungeon.secrets_found", "Secrets found",
            "garden.pests", "Pests", "garden.visitors", "Garden visitors", "skyblock.brass", "Brass", "skyblock.sowdust", "Sowdust",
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

    /** The names by hand: a value by its id, an event by "!" and its id. */
    private static final Map<String, String> NAMED = named();
    /** What players say, and the words the names have for it. */
    private static final Map<String, List<String>> SYNONYMS = synonyms("money=coins purse bank profit", "cash=coins purse",
            "gold=coins purse", "coins=purse bank profit", "hp=health", "life=health hearts", "bz=bazaar", "ah=auction", 
            "cd=cooldown ready", "cooldown=ready", "timer=time", "countdown=time", "duration=time", "exp=xp", "experience=xp", "mf=magic", "mp=magical", "magical=accessory", "ap=accessory", "km=blocks", "metres=blocks", "meters=blocks", "colour=color", "color=colour",
            "cata=catacombs dungeon", "f7=goldor storm dungeon", "m7=dragon relic dungeon", "p3=goldor", "dung=dungeon", "sc=sea",
            "lag=tps ping", "latency=ping", "ms=milliseconds ping", "fps=performance", "closest=nearest", "nearest=closest", "near=nearby nearest", "close=near",
            "rng=drop meter rare", "loot=drop profit value", "drops=drop loot", "price=cost value", "worth=value", "cost=price",
            "max=most full", "rate=hour", "ph=hour", "hr=hour", "percent=%", "percentage=%", "remaining=left", "left=time",
            "mob=creature mobs", "creature=mob", "fish=catch fishing", "farm=garden crop", "farming=garden crop", "event=events",
            "where=area place island", "location=place area distance", "place=area", "coords=coordinates x", "position=x coordinates",
            "burrow=diana", "mytho=diana", "griffin=diana", "egg=hoppity", "rabbit=hoppity", "choc=chocolate", "cf=chocolate",
            "ee=experiment", "experiments=experiment", "nw=networth", "networth=worth", "comm=commission", "comms=commission",
            "mineshaft=shaft", "worm=scatha", "ch=hollows", "hotm=mountain",
            "potion=effect", "buff=effect bonus", "level=lvl", "lvl=level", "lbin=bin lowest", "teammate=party", "team=party", "friend=player",
            "alarm=ready", "calc=calculator", "eman=voidgloom", "enderman=voidgloom", "zombie=revenant", "spider=tarantula",
            "blaze=inferno", "vampire=bloodfiend riftstalker", "vamp=bloodfiend riftstalker", "wolf=sven", "gdrag=dragon", "drag=dragon",
            "bestiary=kills", "arrows=arrow quiver", "ammo=arrow", "inv=inventory", "cookie=booster", "god=potion");
    private static final Set<String> NUMBERS = Set.of("Long", "Integer", "Double", "Float", "Short");
    private static final Set<String> TEXTS = Set.of("String", "SkyblockDate");

    private final List<Entry> values = new ArrayList<>();
    private final List<Entry> events = new ArrayList<>();
    private final Map<String, Entry> byId = new HashMap<>();
    private final Map<String, Entry> eventById = new HashMap<>();
    /** Values that a line of text cannot show, such as a whole card. */
    private final Set<String> unusable = new java.util.HashSet<>();
    private final Set<String> dates = new java.util.HashSet<>();
    private final Set<String> taken = new java.util.HashSet<>();
    private final Set<String> ids = new java.util.HashSet<>();

    /**
     * @param lines what the build wrote; see {@code studio-names.gradle}
     * @param featureName the name a player knows a feature by, or empty
     */
    public Names(Collection<String> lines, Function<String, String> featureName) {
        for (String line : lines) if (line.startsWith("v\t")) ids.add(line.split("\t", 3)[1]);
        for (String line : lines) {
            String[] part = line.split("\t", -1);
            if (part.length < 3 || part[1].startsWith("hud.")) continue;
            boolean event = part[0].equals("e");
            String feature = part[event ? 2 : 3];
            String known = feature.isEmpty() ? "" : Objects.requireNonNullElse(featureName.apply(feature), "");
            String group = known.isBlank() ? group(part[1]) : known;
            String area = known.isBlank() ? group : group(feature);
            if (event) {
                String name = PLAIN_EVENTS.getOrDefault(part[1], NAMED.getOrDefault("!" + part[1], NameWords.event(part[1], feature, group)));
                name = free(area, group, name, NameWords.whole(part[1], Kind.TEXT), "!");
                var fields = part.length < 4 || part[3].isEmpty() ? List.<String>of() : List.of(part[3].split(","));
                var entry = new Entry(part[1], name, area, group, Kind.TEXT, fields, false);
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
            add(part[1], area, group, feature, kind);
        }
    }

    private void add(String id, String area, String group, String feature, Kind kind) {
        String name = PLAIN.getOrDefault(id, NAMED.getOrDefault(id, derived(id, feature, group, kind)));
        // "~" before a name by hand: it says how the mod works, not what the game does.
        boolean inner = name.startsWith("~");
        name = free(area, group, inner ? name.substring(1) : name, NameWords.whole(id, kind), "");
        var entry = new Entry(id, name, area, group, kind, List.of(), inner || !PLAIN.containsKey(id) && NameWords.internal(id, kind, ids));
        values.add(entry);
        byId.put(id, entry);
    }

    /** The name, or a longer one when something else of the group has it. */
    private String free(String area, String group, String name, String whole, String mark) {
        for (String next : List.of(name, whole)) if (taken.add(mark + area + "/" + group + "/" + next.toLowerCase(Locale.ROOT))) return next;
        for (int i = 2; ; i++) if (taken.add(mark + area + "/" + group + "/" + (whole + " " + i).toLowerCase(Locale.ROOT))) return whole + " " + i;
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
            else add(key, group(key), group(key), "", kind);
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
        return all.stream().sorted(java.util.Comparator.comparing(Entry::area, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Entry::group, String.CASE_INSENSITIVE_ORDER)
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
        String name = derived(id, "", "", Kind.TEXT);
        return name.isEmpty() ? id : name;
    }

    /** A field of an event. */
    public static Entry field(String key) {
        String name = switch (key) {
            case "message" -> "The whole line";
            case "name" -> "Name";
            default -> key.chars().allMatch(Character::isDigit) ? "Part " + key : words(key);
        };
        return new Entry(key, name, "", THIS_EVENT, Samples.fieldKind(key), List.of(), false);
    }

    static Kind kind(String id, String type) {
        if (type.equals("Boolean")) return Kind.YESNO;
        if (TEXTS.contains(type)) return Kind.TEXT;
        if (!NUMBERS.contains(type)) return null;
        // This one counts tenths, whatever its id says.
        if (id.equals("garden.lane_seconds_left")) return Kind.NUMBER;
        String last = id.substring(id.lastIndexOf('.') + 1);
        // Points in time are seconds too, but not a length.
        return last.matches("(.*_)?(seconds|eta|seconds_left|time_left)") ? Kind.TIME : Kind.NUMBER;
    }

    private static String group(String id) {
        String first = id.substring(0, id.indexOf('.') < 0 ? id.length() : id.indexOf('.'));
        String area = NameWords.AREAS.get(first);
        return area != null ? area : words(first);
    }

    /** {@code combat.kuudra_build_piles_left} of the feature {@code combat.kuudra_build} is "Piles left". */
    static String derived(String id, String feature, String group, Kind kind) {
        for (SkyblockEvent event : SkyblockEvent.values()) {
            if (id.equals("event." + event.id() + ".seconds")) return "Time to " + event.displayName();
            if (id.equals("event." + event.id() + ".active")) return event.displayName() + " is on";
        }
        if (id.startsWith("mayor.perk.") && id.endsWith(".active")) {
            return java.util.Arrays.stream(id.substring(11, id.length() - 7).split("_")).map(w -> w.equals("xp") ? "XP"
                    : Character.toUpperCase(w.charAt(0)) + w.substring(1)).collect(java.util.stream.Collectors.joining(" ")) + " is active";
        }
        return NameWords.value(id, feature, group, kind);
    }

    static String words(String key) {
        return NameWords.sentence(NameWords.split(key));
    }

    /** What stands in {@code names.tsv}; see its first lines. */
    private static Map<String, String> named() {
        try (var in = Names.class.getResourceAsStream(BY_HAND)) {
            if (in == null) return Map.of();
            var out = new LinkedHashMap<String, String>();
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList()) {
                int tab = line.indexOf('\t');
                if (tab > 0 && !line.startsWith("#")) out.put(line.substring(0, tab), line.substring(tab + 1).strip());
            }
            return Map.copyOf(out);
        } catch (java.io.IOException e) {
            // Then every name is a made one.
            return Map.of();
        }
    }

    /** The ids that have a name by hand; an event starts with "!". */
    public static Set<String> byHand() {
        return NAMED.keySet();
    }

    private static Map<String, List<String>> synonyms(String... lines) {
        var out = new HashMap<String, List<String>>();
        for (String line : lines) out.put(line.substring(0, line.indexOf('=')), List.of(line.substring(line.indexOf('=') + 1).split(" ")));
        return out;
    }

    private static Map<String, String> plain(String... pairs) {
        var out = new LinkedHashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) out.put(pairs[i], pairs[i + 1]);
        return out;
    }

    /** The values that these words find, the best first, as the picker lists them. */
    public List<Entry> search(String query) {
        return values.stream().filter(e -> rank(e, query) >= 0).sorted(java.util.Comparator.comparingInt(e -> rank(e, query))).toList();
    }

    /** As {@link #match}, with what most players look for before the many of one feature. */
    static int rank(Entry entry, String query) {
        int match = match(entry, query);
        if (match < 0) return -1;
        if (entry.inner()) return match + 10;
        return PLAIN.containsKey(entry.id()) || PLAIN_EVENTS.containsKey(entry.id()) ? match : match + 3;
    }

    /**
     * Whether each word stands somewhere in the name, the group or the id: 0 for the best match, -1 for none.
     * Last come other words for the same thing: "money" finds the purse.
     */
    static int match(Entry entry, String query) {
        String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
        String name = entry.name().toLowerCase(Locale.ROOT);
        if (name.startsWith(query.toLowerCase(Locale.ROOT).strip())) return 0;
        if (Arrays.stream(words).allMatch(w -> has(name, w))) return 1;
        String more = name + " " + entry.group().toLowerCase(Locale.ROOT) + " " + entry.area().toLowerCase(Locale.ROOT);
        if (Arrays.stream(words).allMatch(w -> has(more, w))) return 2;
        String all = more + " " + entry.id() + " " + entry.id().replace('_', ' ').replace('.', ' ');
        if (Arrays.stream(words).allMatch(w -> has(all, w))) return 3;
        return Arrays.stream(words).allMatch(w -> has(all, w) || w.length() > 3 && w.endsWith("s") && has(all, w.substring(0, w.length() - 1))
                || SYNONYMS.getOrDefault(w, List.of()).stream().anyMatch(s -> has(all, s))) ? 4 : -1;
    }

    /** Two letters stand in too many words, so they count at the start of one. */
    private static boolean has(String text, String word) {
        return word.length() > 2 ? text.contains(word) : text.startsWith(word) || text.contains(" " + word);
    }
}
