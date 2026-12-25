package io.github.maltenn.skyblockultimate.core.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.core.item.MenuLayout;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.PackCode;
import io.github.maltenn.skyblockultimate.core.update.SemVer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Turns the data repository's files into {@link GameData}, one data set at a time.
 *
 * <p>Files are named {@code datasets/<name>/v<schema>/<anything>.json}. For each data set the
 * parser takes the highest schema version this mod reads. If that version is missing or any of
 * its files is invalid, the data set is taken unchanged from the previous copy, so one bad file
 * never costs the kill switch or the other data sets. Unknown fields are ignored: within one
 * schema version the repository may only add optional fields.
 */
public final class GameDataParser {
    /** Schema versions of each data set that this mod understands. */
    public static final Map<String, Set<Integer>> SUPPORTED = Map.of(
            "islands", Set.of(1),
            "patterns", Set.of(1),
            "killswitch", Set.of(1),
            "notices", Set.of(1),
            "menus", Set.of(1),
            "releases", Set.of(1),
            "ways", Set.of(1),
            "packs", Set.of(1));

    /** Entries of one data set, all files together: the limits of the data repository's schemas. */
    private static final Map<String, Integer> MOST = Map.of("islands", 500, "patterns", 5000, "killswitch", 2000,
            "notices", 50, "menus", 500, "releases", 100, "ways", 200,
            "packs", 40);
    /** The most text one featured pack may hold: 40 of them have to fit into a release. */
    static final int MAX_PACK = 64 * 1024;
    private static final Pattern PACK_ID = Pattern.compile("[a-z][a-z0-9_]{1,31}");

    private static final Pattern MINECRAFT = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){1,2}");
    private static final Pattern URL = Pattern.compile("(?i)://|\\bwww\\.|\\b[a-z0-9-]+\\.[a-z]{2,}\\b");

    /** A double chest has 54 slots; no menu has more. */
    private static final int MAX_MENU_SLOT = 53;

    private static final Pattern PATH = Pattern.compile("datasets/([a-z]+)/v([1-9][0-9]{0,3})/[A-Za-z0-9_.-]+\\.json");
    private static final Pattern NO_CONTROL = Pattern.compile("[^\\u0000-\\u001f\\u00a7]+");
    private static final Pattern MODE = Pattern.compile("[a-z0-9_]{1,64}");
    private static final Pattern TARGET = Pattern.compile("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*(\\.\\*)?");

    private GameDataParser() {
    }

    /**
     * @param files path to parsed JSON, as in the bundle
     * @param previous the copy in use now; its data sets fill in for any that fail here
     */
    public static GameData parse(Map<String, JsonElement> files, long sequence, GameData.Origin origin,
            GameData previous) {
        Map<String, TreeMap<Integer, List<Map.Entry<String, JsonElement>>>> byDataset = new HashMap<>();
        Map<String, String> problems = new TreeMap<>();
        for (Map.Entry<String, JsonElement> file : new TreeMap<>(files).entrySet()) {
            Matcher m = PATH.matcher(file.getKey());
            if (!m.matches()) {
                continue; // not a data file (for example a README); ignored
            }
            byDataset.computeIfAbsent(m.group(1), k -> new TreeMap<>())
                    .computeIfAbsent(Integer.parseInt(m.group(2)), k -> new ArrayList<>())
                    .add(file);
        }

        List<IslandInfo> islands = read("islands", "islands", byDataset, problems, GameDataParser::island,
                previous.islands());
        List<PatternOverrideEntry> overrides = read("patterns", "overrides", byDataset, problems,
                GameDataParser::override, previous.patternOverrides());
        List<KillSwitchEntry> kills = read("killswitch", "entries", byDataset, problems, GameDataParser::kill,
                previous.killSwitch());
        List<Notice> notices = read("notices", "notices", byDataset, problems, GameDataParser::notice,
                previous.notices());

        // Optional: added after the first releases; a release without it means "no menu confirmed".
        List<MenuLayout> menus = !byDataset.containsKey("menus") ? List.of()
                : read("menus", "menus", byDataset, problems, GameDataParser::menu, previous.menus());
        List<ModRelease> releases = !byDataset.containsKey("releases") ? List.of()
                : read("releases", "releases", byDataset, problems, GameDataParser::release, previous.releases());
        List<WayFix> ways = !byDataset.containsKey("ways") ? List.of()
                : read("ways", "ways", byDataset, problems, GameDataParser::way, previous.ways());
        List<FeaturedPack> packs = !byDataset.containsKey("packs") ? List.of()
                : read("packs", "packs", byDataset, problems, GameDataParser::pack, previous.packs());

        String islandProblem = checkIslands(islands);
        if (islandProblem != null) {
            problems.put("islands", islandProblem);
            islands = previous.islands();
        }
        return new GameData(sequence, origin, islands, overrides, kills, notices, menus, releases, ways, packs, problems);
    }

    private static <T> List<T> read(String dataset, String field,
            Map<String, TreeMap<Integer, List<Map.Entry<String, JsonElement>>>> byDataset,
            Map<String, String> problems, Function<JsonObject, T> entry, List<T> fallback) {
        TreeMap<Integer, List<Map.Entry<String, JsonElement>>> versions = byDataset.getOrDefault(dataset, new TreeMap<>());
        Integer chosen = null;
        for (Integer version : versions.descendingKeySet()) {
            if (SUPPORTED.get(dataset).contains(version)) {
                chosen = version;
                break;
            }
        }
        if (chosen == null) {
            problems.put(dataset, "no version this mod reads (has " + versions.keySet() + ", reads "
                    + new TreeSet<>(SUPPORTED.get(dataset)) + ")");
            return fallback;
        }
        List<T> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Map.Entry<String, JsonElement> file : versions.get(chosen)) {
            try {
                JsonObject root = file.getValue().getAsJsonObject();
                if (root.get("schema").getAsInt() != chosen) {
                    throw new IllegalArgumentException("schema field is not " + chosen);
                }
                JsonArray array = root.getAsJsonArray(field);
                if (array == null) {
                    throw new IllegalArgumentException("missing array '" + field + "'");
                }
                for (JsonElement element : array) {
                    if (result.size() >= MOST.get(dataset)) {
                        throw new IllegalArgumentException("more than " + MOST.get(dataset) + " " + field);
                    }
                    T value = entry.apply(element.getAsJsonObject());
                    String key = uniqueKey(value);
                    if (key != null && !ids.add(key)) {
                        throw new IllegalArgumentException("id " + key + " is used twice");
                    }
                    result.add(value);
                }
            } catch (RuntimeException e) {
                problems.put(dataset, file.getKey() + ": " + e.getMessage());
                return fallback;
            }
        }
        return result;
    }

    /** Entries that must be unique by id. Pattern overrides may repeat a key for other versions. */
    private static String uniqueKey(Object value) {
        return switch (value) {
            case IslandInfo i -> i.id().value();
            case KillSwitchEntry k -> k.id().value();
            case Notice n -> n.id().value();
            case MenuLayout m -> m.type();
            case WayFix w -> w.id().value();
            case FeaturedPack p -> p.id();
            case ModRelease r -> r.version().toString();
            default -> null;
        };
    }

    private static String checkIslands(List<IslandInfo> islands) {
        Set<String> modes = new HashSet<>();
        for (IslandInfo island : islands) {
            for (String mode : island.modes()) {
                if (!modes.add(mode)) {
                    return "mode " + mode + " belongs to two islands";
                }
            }
        }
        return null;
    }

    private static IslandInfo island(JsonObject o) {
        List<String> modes = strings(o, "modes", 20, 64);
        if (modes.isEmpty()) {
            throw new IllegalArgumentException("island without modes");
        }
        for (String mode : modes) {
            if (!MODE.matcher(mode).matches()) {
                throw new IllegalArgumentException("bad mode '" + mode + "'");
            }
        }
        return new IslandInfo(id(o, "id"), text(o, "name"), modes,
                o.has("areas") ? strings(o, "areas", 200, DataLimits.MAX_TEXT) : List.of(),
                optional(o, "warp"), o.get("confirmed").getAsBoolean());
    }

    private static PatternOverrideEntry override(JsonObject o) {
        Id key = id(o, "key");
        String regex = string(o, "regex");
        if (regex.isEmpty() || regex.length() > 1000) {
            throw new IllegalArgumentException(key + ": expression empty or too long");
        }
        Set<String> groups = new LinkedHashSet<>(strings(o, "groups", 20, 32));
        Pattern compiled;
        try {
            compiled = Pattern.compile(regex);
            Set<String> actual = compiled.namedGroups().keySet();
            if (!actual.equals(groups)) {
                throw new IllegalArgumentException(key + ": groups " + groups + " but expression has " + actual);
            }
        } catch (PatternSyntaxException e) {
            throw new IllegalArgumentException(key + ": invalid expression", e);
        }
        List<String> examples = strings(o, "examples", 10, 512);
        if (examples.isEmpty()) {
            throw new IllegalArgumentException(key + ": no examples");
        }
        if (SlowExpressions.slow(compiled, examples)) {
            throw new IllegalArgumentException(key + ": expression is too slow");
        }
        return new PatternOverrideEntry(key, new PatternOverride(regex, examples), groups, versions(o),
                string(o, "reason"));
    }

    private static KillSwitchEntry kill(JsonObject o) {
        String target = string(o, "target");
        if (!TARGET.matcher(target).matches() || target.length() > 128) {
            throw new IllegalArgumentException("bad target '" + target + "'");
        }
        KillSwitchEntry.Kind kind = KillSwitchEntry.Kind.valueOf(string(o, "kind").toUpperCase(Locale.ROOT));
        return new KillSwitchEntry(id(o, "id"), kind, target, versions(o), text(o, "reason"),
                date(string(o, "issued")));
    }

    private static Notice notice(JsonObject o) {
        String title = text(o, "title");
        if (title.length() > 80) {
            throw new IllegalArgumentException("notice title too long");
        }
        Notice.Severity severity = Notice.Severity.valueOf(string(o, "severity").toUpperCase(Locale.ROOT));
        return new Notice(id(o, "id"), severity, title, text(o, "text"), versions(o),
                optional(o, "expires").map(GameDataParser::date));
    }

    private static ModRelease release(JsonObject o) {
        SemVer version = SemVer.parse(string(o, "version"));
        ModRelease.Channel channel = ModRelease.Channel.valueOf(string(o, "channel").toUpperCase(Locale.ROOT));
        JsonArray versions = o.getAsJsonArray("minecraft");
        if (versions == null || versions.isEmpty() || versions.size() > 20) {
            throw new IllegalArgumentException("expected 1 to 20 Minecraft versions");
        }
        List<String> minecraft = new ArrayList<>();
        for (JsonElement item : versions) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()
                    || !MINECRAFT.matcher(item.getAsString()).matches()) {
                throw new IllegalArgumentException("invalid Minecraft version");
            }
            minecraft.add(item.getAsString());
        }
        Optional<String> summary = o.has("summary") ? Optional.of(text(o, "summary")) : Optional.empty();
        if (summary.filter(s -> s.length() > 120 || URL.matcher(s).find()).isPresent()) {
            throw new IllegalArgumentException("release summary contains a link or exceeds 120 characters");
        }
        if (o.has("important") && !o.getAsJsonPrimitive("important").isBoolean()) {
            throw new IllegalArgumentException("important must be a boolean");
        }
        return new ModRelease(version, channel, minecraft, date(string(o, "date")), summary,
                o.has("important") && o.get("important").getAsBoolean(), changes(o));
    }

    /** Plain lines only, so signed notes can never put a link or a colour on the player's screen. */
    private static List<String> changes(JsonObject o) {
        if (!o.has("changes")) return List.of();
        List<String> lines = new ArrayList<>();
        for (JsonElement item : o.getAsJsonArray("changes")) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("a change must be text");
            }
            String line = item.getAsString();
            checkText("changes", line, 160);
            if (URL.matcher(line).find()) throw new IllegalArgumentException("a change contains a link");
            lines.add(line);
        }
        if (lines.size() > 40) throw new IllegalArgumentException("more than 40 changes");
        return lines;
    }

    private static FeaturedPack pack(JsonObject o) {
        String id = string(o, "id");
        if (!PACK_ID.matcher(id).matches() || FeaturedPack.WORDS.contains(id)) {
            throw new IllegalArgumentException("bad pack id '" + id + "'");
        }
        JsonObject held = o.getAsJsonObject("pack");
        if (held == null || held.toString().length() > MAX_PACK) {
            throw new IllegalArgumentException(id + ": no pack, or more than " + MAX_PACK + " characters");
        }
        if (!(PackCode.of(held) instanceof PackCode.Read.Ok content)) {
            throw new IllegalArgumentException(id + ": " + ((PackCode.Read.Failed) PackCode.of(held)).why());
        }
        return new FeaturedPack(id, words(o, "name", 32), words(o, "by", 24), words(o, "activity", 24), flag(o, "partner"),
                flag(o, "sample"), date(string(o, "updated")), versions(o), content);
    }

    /** A few words for a tile: no link, no colour. */
    private static String words(JsonObject o, String field, int most) {
        String value = string(o, field);
        checkText(field, value, most);
        if (URL.matcher(value).find()) {
            throw new IllegalArgumentException("'" + field + "' contains a link");
        }
        return value;
    }

    private static boolean flag(JsonObject o, String field) {
        if (o.has(field) && !(o.get(field).isJsonPrimitive() && o.getAsJsonPrimitive(field).isBoolean())) {
            throw new IllegalArgumentException(field + " must be a boolean");
        }
        return o.has(field) && o.get(field).getAsBoolean();
    }

    private static MenuLayout menu(JsonObject o) {
        String type = string(o, "type");
        if (!MODE.matcher(type).matches()) {
            throw new IllegalArgumentException("bad menu type '" + type + "'");
        }
        MenuLayout.Kind kind = MenuLayout.Kind.valueOf(string(o, "layout").toUpperCase(Locale.ROOT));
        Set<Integer> filler = new TreeSet<>();
        JsonArray slots = o.has("filler") ? o.getAsJsonArray("filler") : new JsonArray();
        if (slots.size() > MAX_MENU_SLOT + 1) {
            throw new IllegalArgumentException(type + ": too many filler slots");
        }
        for (JsonElement e : slots) {
            int slot = e.getAsInt();
            if (slot < 0 || slot > MAX_MENU_SLOT) {
                throw new IllegalArgumentException(type + ": filler slot " + slot + " out of range");
            }
            filler.add(slot);
        }
        return new MenuLayout(type, kind, filler);
    }

    private static WayFix way(JsonObject o) {
        String island = string(o, "island");
        if (!MODE.matcher(island).matches()) {
            throw new IllegalArgumentException("bad island '" + island + "'");
        }
        List<WayFix.Box> closed = new ArrayList<>();
        for (JsonElement e : list(o, "close", 100)) {
            JsonObject box = e.getAsJsonObject();
            List<Integer> a = block(box.get("from")), b = block(box.get("to"));
            closed.add(new WayFix.Box(a.get(0), a.get(1), a.get(2), b.get(0), b.get(1), b.get(2)));
        }
        List<WayFix.Line> added = new ArrayList<>();
        for (JsonElement e : list(o, "add", 100)) {
            JsonObject line = e.getAsJsonObject();
            List<List<Integer>> points = new ArrayList<>();
            for (JsonElement point : list(line, "points", 200)) {
                points.add(block(point));
            }
            WayFix.Kind kind = optional(line, "kind").map(k -> WayFix.Kind.valueOf(k.toUpperCase(Locale.ROOT)))
                    .orElse(WayFix.Kind.WALK);
            added.add(new WayFix.Line(kind, points));
        }
        return new WayFix(id(o, "id"), island, versions(o), closed, added);
    }

    private static JsonArray list(JsonObject o, String field, int most) {
        if (!o.has(field)) {
            return new JsonArray();
        }
        JsonArray array = o.getAsJsonArray(field);
        if (array.size() > most) {
            throw new IllegalArgumentException("'" + field + "' has more than " + most + " items");
        }
        return array;
    }

    /** {@code [x, y, z]}. */
    private static List<Integer> block(JsonElement e) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != 3) {
            throw new IllegalArgumentException("a place is [x, y, z]");
        }
        List<Integer> at = new ArrayList<>();
        for (JsonElement axis : e.getAsJsonArray()) {
            int value = axis.getAsBigDecimal().intValueExact();
            if (Math.abs(value) > 30_000) {
                throw new IllegalArgumentException("a place is too far out");
            }
            at.add(value);
        }
        return at;
    }

    private static VersionRange versions(JsonObject o) {
        if (!o.has("modVersions")) {
            return VersionRange.ALL;
        }
        JsonObject r = o.getAsJsonObject("modVersions");
        return new VersionRange(optional(r, "since").map(ModVersion::parse), optional(r, "until").map(ModVersion::parse));
    }

    private static Id id(JsonObject o, String field) {
        return Id.of(string(o, field));
    }

    private static String string(JsonObject o, String field) {
        JsonElement e = o.get(field);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("missing text field '" + field + "'");
        }
        return e.getAsString();
    }

    private static Optional<String> optional(JsonObject o, String field) {
        return o.has(field) ? Optional.of(string(o, field)) : Optional.empty();
    }

    /** Text shown to players: bounded, no control characters, no colour codes. */
    private static String text(JsonObject o, String field) {
        String value = string(o, field);
        checkText(field, value, DataLimits.MAX_TEXT);
        return value;
    }

    private static void checkText(String field, String value, int max) {
        if (value.length() > max || !NO_CONTROL.matcher(value).matches()) {
            throw new IllegalArgumentException("'" + field + "' is empty, too long or has control characters");
        }
    }

    private static List<String> strings(JsonObject o, String field, int maxItems, int maxLength) {
        JsonArray array = o.getAsJsonArray(field);
        if (array == null) {
            throw new IllegalArgumentException("missing list '" + field + "'");
        }
        if (array.size() > maxItems) {
            throw new IllegalArgumentException("'" + field + "' has more than " + maxItems + " items");
        }
        List<String> values = new ArrayList<>();
        for (JsonElement e : array) {
            String value = e.getAsString();
            if (value.length() > maxLength) {
                throw new IllegalArgumentException("an item of '" + field + "' is too long");
            }
            values.add(value);
        }
        return values;
    }

    private static LocalDate date(String text) {
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("bad date '" + text + "'", e);
        }
    }
}
