package io.github.maltenn.skyblockultimate.core.pack;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.ShareCode;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.pack.Pack.Part;
import io.github.maltenn.skyblockultimate.core.pack.PackPlan.Placed;
import io.github.maltenn.skyblockultimate.core.pack.PackPlan.Ruled;
import io.github.maltenn.skyblockultimate.core.pack.PackPlan.Value;
import io.github.maltenn.skyblockultimate.core.setting.LookPreset;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.world.RouteNames;
import io.github.maltenn.skyblockultimate.core.world.WaypointStore;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Makes a pack of this player's setup, works out what a friend's pack would change, adds it and takes it back.
 * Nothing is added before a backup of what it replaces lies on the disk. Client thread only.
 */
public final class Packs {
    /** Backups kept; each undo uses up the newest. */
    static final int KEEP = 5;
    private static final Pattern BACKUP = Pattern.compile("before-([0-9]{1,19})\\.json");
    /** Put before the name of a backup that could not be used. */
    private static final String ASIDE = "kept-";
    private static final String TAKEN = "featured.json";
    /** The setup being tried, while the player looks at their own: that one is saved then, and a crash ends the look. */
    private static final String HELD = "held.json";
    private static final int MAX_BACKUP = 16 * 1024 * 1024;

    /** The mod's whole look, which has a code of its own. */
    public interface Look {
        String code();

        /** What a code looks like, by name, or empty when it cannot be worn here. */
        Optional<String> name(String code);

        void wear(String code);

        /** What wearing one takes over and its code does not hold, such as the game's own chat sliders, as text. */
        default String rest() {
            return "";
        }

        /** Puts that back. */
        default void rest(String before) {
        }

        /** The player gave this look up for a pack's. Not called while they only try one. */
        default void replaced(String code) {
        }
    }

    private final SettingsStore settings;
    private final Supplier<SettingsCatalog> catalog;
    private final HudLayout hud;
    private final CustomContent custom;
    private final WaypointStore waypoints;
    private final Look look;
    private final Path folder;
    private final Runnable changed;
    private final Consumer<String> problems;

    /**
     * @param folder where the backups go
     * @param changed runs after anything was added or taken back: features look at their switches, the HUD is saved
     */
    public Packs(SettingsStore settings, Supplier<SettingsCatalog> catalog, HudLayout hud, CustomContent custom, WaypointStore waypoints,
                 Look look, Path folder, Runnable changed, Consumer<String> problems) {
        this.settings = settings;
        this.catalog = catalog;
        this.hud = hud;
        this.custom = custom;
        this.waypoints = waypoints;
        this.look = look;
        this.folder = folder;
        this.changed = changed;
        this.problems = problems;
    }

    // Making one -------------------------------------------------------------------------------

    /** @param stays one short line for each thing of the player's that no friend could add */
    public record Made(Pack pack, List<String> stays) {
    }

    private record Known(SettingsCatalog.Row row, String feature) {
    }

    /** Every setting that may travel, in the order of the settings screen. */
    private Map<String, Known> known() {
        var out = new LinkedHashMap<String, Known>();
        String feature = "";
        for (var row : catalog.get().rows("")) {
            if (row.kind() == SettingsCatalog.Kind.FEATURE) feature = row.label();
            if (row.setting() != null && PackPolicy.travels(row.setting())) out.putIfAbsent(row.setting().id().value(), new Known(row, feature));
        }
        return out;
    }

    /** Every setting by id. The player's own backup comes back whole, also what no pack may carry any more. */
    private Map<String, Setting<?>> every() {
        var out = new HashMap<String, Setting<?>>();
        for (var row : catalog.get().rows("")) if (row.setting() != null) out.putIfAbsent(row.setting().id().value(), row.setting());
        return out;
    }

    /** The player's setup: what differs from a fresh install, and nothing about the player. */
    public Made make() {
        var stays = new ArrayList<String>();
        var values = new LinkedHashMap<String, JsonPrimitive>();
        known().forEach((id, known) -> {
            Object own = settings.own(known.row().setting());
            JsonPrimitive value = json(own);
            if ((!own.equals(known.row().setting().defaultValue()) || settings.isChanged(known.row().setting())) && PackPolicy.fits(known.row().setting(), value)) values.put(id, value);
        });
        var rules = new ArrayList<Rule>();
        for (Rule rule : custom.rules()) {
            try {
                ShareCode.data(rule);
                rules.add(rule);
            } catch (IllegalArgumentException no) {
                stays.add("Rule \"" + rule.name() + "\": " + no.getMessage());
            }
        }
        var places = new LinkedHashMap<>(waypoints.all());
        places.remove(PackCode.OWN_ISLAND);
        // With the cards of the maker's preset: whoever adds this may have another one.
        HudLayout whole = hud.whole();
        boolean empty = whole.equals(new HudLayout());
        return new Made(new Pack(values, Optional.of(look.code()), empty ? Optional.empty() : Optional.of(whole), custom.widgets(), rules,
                places), List.copyOf(stays));
    }

    // Looking at one ---------------------------------------------------------------------------

    /** What this pack would change here. Changes nothing. */
    public PackPlan plan(PackCode.Read.Ok read) {
        return plan(read, false);
    }

    /**
     * What this pack would change here. Changes nothing.
     *
     * @param exact also sets back to default what the player changed and the pack does not name, so that it looks as
     *     it does at its maker's. What no pack may change stays also then.
     */
    public PackPlan plan(PackCode.Read.Ok read, boolean exact) {
        Pack pack = read.pack();
        var notes = new EnumMap<Part, String>(Part.class);
        var open = EnumSet.noneOf(Part.class);
        var left = new ArrayList<>(read.leftOut());
        var values = values(pack, exact, notes, left);
        if (!values.isEmpty()) open.add(Part.SETTINGS);
        Optional<String> style = pack.look().filter(code -> {
            Optional<String> name = look.name(code);
            if (name.isEmpty()) {
                left.add("A look this version cannot show");
                return false;
            }
            boolean same = code.equals(look.code());
            notes.put(Part.LOOK, same ? "Same as yours" : "Replaces your look");
            return !same;
        });
        if (style.isPresent()) open.add(Part.LOOK);
        var ids = new HashMap<String, String>();
        var widgets = widgets(pack, ids, notes);
        if (!widgets.isEmpty()) open.add(Part.WIDGETS);
        var rules = rules(pack, notes);
        if (!rules.isEmpty()) open.add(Part.RULES);
        var moves = new LinkedHashMap<String, PackPlan.Moves>();
        var places = places(pack, notes, moves);
        if (!places.isEmpty()) open.add(Part.PLACES);
        Optional<HudLayout> layout = pack.hud().map(theirs -> layout(theirs, ids)).filter(theirs -> {
            boolean same = theirs.equals(hud.whole());
            notes.put(Part.HUD, same ? "Same as yours" : "Replaces where your cards are");
            return !same;
        });
        if (layout.isPresent()) open.add(Part.HUD);
        return new PackPlan(values, style, layout, widgets, rules, places, moves, notes, open, left);
    }

    private List<Value> values(Pack pack, boolean exact, Map<Part, String> notes, List<String> left) {
        if (pack.settings().isEmpty()) return List.of();
        var known = known();
        var all = new HashSet<String>();
        var guarded = new ArrayList<String>();
        for (var row : catalog.get().rows("")) {
            if (row.setting() == null) continue;
            String id = row.setting().id().value();
            all.add(id);
            if (PackPolicy.guards(row.setting()) && Boolean.TRUE.equals(settings.own(row.setting()))) guarded.add(id);
        }
        // Moved first and judged then: what an old id leads to is what the pack would change.
        var theirs = SettingsStore.movedPack(pack.settings());
        var wanted = new LinkedHashMap<String, JsonPrimitive>();
        theirs.forEach((id, value) -> wanted.put(id, value.getAsJsonPrimitive()));
        if (exact) {
            known.forEach((id, here) -> {
                Setting<?> setting = here.row().setting();
                if (!settings.own(setting).equals(setting.defaultValue())) wanted.putIfAbsent(id, json(setting.defaultValue()));
            });
        }
        var out = new ArrayList<Value>();
        int kept = 0, unknown = 0, reset = 0;
        for (var entry : wanted.entrySet()) {
            Known here = known.get(entry.getKey());
            if (here == null) {
                if (all.contains(entry.getKey())) kept++;
                else unknown++;
                continue;
            }
            Setting<?> setting = here.row().setting();
            Object to = PackPolicy.fits(setting, entry.getValue()) ? LookPreset.decode(setting, entry.getValue()).orElse(null) : null;
            if (to == null) {
                unknown++;
                continue;
            }
            Object from = settings.own(setting);
            if (from.equals(to)) continue;
            boolean toggle = here.row().kind() == SettingsCatalog.Kind.FEATURE;
            if (toggle && to.equals(false) && guarded.stream().anyMatch(id -> id.startsWith(here.row().setting().id().value().replaceFirst("[a-z_]+$", "")))) {
                kept++;
                continue;
            }
            if (!theirs.containsKey(entry.getKey())) reset++;
            out.add(new Value(setting, here.feature(), here.row().label(), toggle, from, to));
        }
        if (kept > 0) left.add(PackCode.count(kept, "setting") + " a pack may not change");
        if (unknown > 0) left.add(PackCode.count(unknown, "setting") + " this version does not know");
        notes.put(Part.SETTINGS, out.isEmpty() ? "Same as yours" : !exact ? "Changes " + out.size() + ". Your others stay"
                : "Changes " + out.size() + (reset == 0 ? "" : ", " + reset + " of them back to default"));
        return out;
    }

    private List<Placed> widgets(Pack pack, Map<String, String> ids, Map<Part, String> notes) {
        if (pack.widgets().isEmpty()) return List.of();
        var mine = custom.widgets();
        var used = new HashSet<String>();
        mine.forEach(w -> used.add(w.id()));
        int before = used.size();
        var out = new ArrayList<Placed>();
        var taken = new HashSet<String>();
        for (CustomWidget theirs : pack.widgets()) {
            // One of the player's stands for one of theirs, also when two of theirs have one name.
            CustomWidget twin = mine.stream().filter(w -> !taken.contains(w.id()) && w.title().equalsIgnoreCase(theirs.title())).findFirst().orElse(null);
            String id = twin != null ? twin.id() : theirs.id();
            for (int i = 1; twin == null && used.contains(id); i++) id = "widget" + i;
            used.add(id);
            taken.add(id);
            ids.put(theirs.id(), id);
            Optional<String> name = id.equals(theirs.title()) ? Optional.empty() : Optional.of(theirs.title());
            CustomWidget here = new CustomWidget(id, theirs.lines(), theirs.showIf(), name);
            if (twin == null || !CustomContent.json(twin).equals(CustomContent.json(here))) out.add(new Placed(here, twin != null));
        }
        if (used.size() > Math.max(before, CustomContent.MAX_WIDGETS)) {
            notes.put(Part.WIDGETS, "No room. You have " + before + " of " + CustomContent.MAX_WIDGETS);
            ids.clear();
            return List.of();
        }
        notes.put(Part.WIDGETS, note(out.size(), out.stream().filter(Placed::replaces).count(), "Adds "));
        return out;
    }

    private List<Ruled> rules(Pack pack, Map<Part, String> notes) {
        if (pack.rules().isEmpty()) return List.of();
        var mine = new HashMap<String, Rule>();
        custom.rules().forEach(r -> mine.put(r.name(), r));
        var out = new ArrayList<Ruled>();
        for (Rule theirs : pack.rules()) {
            Rule twin = mine.get(theirs.name());
            if (twin == null || !CustomContent.json(twin).equals(CustomContent.json(theirs))) out.add(new Ruled(theirs, twin != null));
        }
        long added = out.stream().filter(r -> !r.replaces()).count();
        if (added > 0 && mine.size() + added > CustomContent.MAX_RULES) {
            notes.put(Part.RULES, "No room. You have " + mine.size() + " of " + CustomContent.MAX_RULES);
            return List.of();
        }
        notes.put(Part.RULES, note(out.size(), out.size() - added, "Adds "));
        return out;
    }

    private static String note(long all, long replaced, String verb) {
        if (all == 0) return "Same as yours";
        if (replaced == 0) return verb + all;
        return (all == replaced ? "" : verb + (all - replaced) + ", ") + (all == replaced ? "Replaces " : "replaces ") + replaced
                + " of yours";
    }

    /** The list as it is stored. In a mineshaft {@code savedOn} adds what belongs to that layout alone. */
    private List<Waypoint> saved(String island) {
        return waypoints.all().getOrDefault(island, List.of());
    }

    /** The lists as they will be, only for islands where something changes. */
    private Map<String, List<Waypoint>> places(Pack pack, Map<Part, String> notes, Map<String, PackPlan.Moves> moves) {
        if (pack.places().isEmpty()) return Map.of();
        var out = new LinkedHashMap<String, List<Waypoint>>();
        int added = 0, replaced = 0;
        for (var island : pack.places().entrySet()) {
            var mine = saved(island.getKey());
            var theirs = new ArrayList<>(island.getValue());
            var routes = RouteNames.routes(theirs);
            var next = new ArrayList<Waypoint>();
            var swapped = new ArrayList<String>();
            var gone = new ArrayList<String>();
            for (Waypoint point : mine) {
                Waypoint same = theirs.stream().filter(w -> w.name().equalsIgnoreCase(point.name())).findFirst().orElse(null);
                if (same != null) {
                    theirs.remove(same);
                    next.add(same);
                    if (!same.equals(point)) swapped.add(point.name());
                } else if (RouteNames.stopOf(point.name(), routes)) {
                    // A shorter route in place of a longer one: the stops behind its end go too.
                    gone.add(point.name());
                } else {
                    next.add(point);
                }
            }
            added += theirs.size();
            replaced += swapped.size() + gone.size();
            next.addAll(theirs);
            if (next.equals(mine)) continue;
            out.put(island.getKey(), next);
            moves.put(island.getKey(), new PackPlan.Moves(theirs.stream().map(Waypoint::name).toList(), swapped, gone));
        }
        notes.put(Part.PLACES, note(added + replaced, replaced, "Adds "));
        return out;
    }

    /** Their layout as it fits here: their widgets have their new ids, and the player's own widgets keep their places. */
    private HudLayout layout(HudLayout theirs, Map<String, String> ids) {
        HudLayout out = new HudLayout();
        out.setHudScale(theirs.hudScale());
        out.setCardScale(hud.cardScale()); // a setting (appearance.style.card_size), which comes with the pack's settings
        out.setConstantPixelSize(theirs.constantPixelSize());
        theirs.base().forEach((id, entry) -> place(out, null, id, entry, ids));
        theirs.overrides().forEach((context, layer) -> layer.forEach((id, entry) -> place(out, context, id, entry, ids)));
        var given = new HashSet<>(ids.values());
        hud.base().forEach((id, entry) -> keep(out, null, id, entry, given));
        hud.overrides().forEach((context, layer) -> layer.forEach((id, entry) -> keep(out, context, id, entry, given)));
        out.undoPreset(hud);
        return out;
    }

    private static void place(HudLayout out, Id context, Id id, WidgetLayout entry, Map<String, String> ids) {
        Optional<Id> here = here(id, ids);
        if (here.isEmpty()) return;
        Placement at = entry.placement();
        if (at.target() instanceof Placement.Target.Widget(Id on)) {
            Optional<Id> beside = here(on, ids);
            // Beside a widget that is not in the pack there is no place.
            if (beside.isEmpty()) return;
            at = new Placement(new Placement.Target.Widget(beside.get()), at.at(), at.self(), at.offsetX(), at.offsetY(), at.scale());
        }
        out.put(context, here.get(), new WidgetLayout(at, entry.hidden(), entry.locked(), entry.style(), entry.show(), entry.atDefault(), entry.sized()));
    }

    private static void keep(HudLayout out, Id context, Id id, WidgetLayout entry, Set<String> given) {
        if (id.value().startsWith("custom.") && !given.contains(id.value().substring(7))) out.put(context, id, entry);
    }

    private static Optional<Id> here(Id id, Map<String, String> ids) {
        if (!id.value().startsWith("custom.")) return Optional.of(id);
        return Optional.ofNullable(ids.get(id.value().substring(7))).map(own -> Id.of("custom." + own));
    }

    // Adding it --------------------------------------------------------------------------------

    /**
     * Adds these parts, after a backup of what they replace was written.
     *
     * @throws IllegalStateException when nothing was changed, with one short line for the player
     */
    public void add(PackPlan plan, Set<Part> parts) {
        add(plan, parts, From.FRIEND, false);
    }

    /**
     * Where a pack came from.
     *
     * @param id of a featured pack, or empty
     * @param updated the day of that version, or empty
     */
    public record From(String name, String id, String updated) {
        static final From FRIEND = new From("this pack", "", "");
    }

    /** Adds a featured pack for good. */
    public void add(PackPlan plan, Set<Part> parts, FeaturedPack pack) {
        add(plan, parts, pack.from(), false);
    }

    /**
     * Adds these parts to look at. It stays that way, also after a restart, until {@link #keepTried} or {@link #undo}.
     *
     * @param pack null for a friend's code
     */
    public void tryOut(PackPlan plan, Set<Part> parts, FeaturedPack pack) {
        add(plan, parts, pack == null ? From.FRIEND : pack.from(), true);
    }

    private void add(PackPlan plan, Set<Part> parts, From from, boolean trying) {
        var chosen = EnumSet.noneOf(Part.class);
        for (Part part : parts) if (plan.open(part)) chosen.add(part);
        if (chosen.isEmpty()) throw new IllegalStateException("Nothing to add");
        JsonObject before = backup(plan, chosen);
        JsonObject origin = new JsonObject();
        origin.addProperty("name", from.name());
        origin.addProperty("id", from.id());
        origin.addProperty("updated", from.updated());
        if (taken().containsKey(from.id())) origin.addProperty("had", taken().get(from.id()));
        before.add("from", origin);
        if (trying) before.addProperty("trying", true);
        Path file = keep(before);
        try {
            if (chosen.contains(Part.WIDGETS)) plan.widgets().forEach(w -> custom.putWidget(w.widget()));
            if (chosen.contains(Part.RULES)) plan.rules().forEach(r -> custom.putRule(r.rule()));
            if (chosen.contains(Part.PLACES)) plan.places().forEach(waypoints::replace);
            if (chosen.contains(Part.HUD)) hud.replaceWith(plan.hud().orElseThrow());
            if (chosen.contains(Part.LOOK)) look.wear(plan.look().orElseThrow());
            if (chosen.contains(Part.SETTINGS)) plan.values().forEach(v -> set(v.setting(), v.to()));
        } catch (RuntimeException e) {
            problems.accept("A pack could not be added: " + e);
            if (!restore(before)) {
                aside(file);
                throw new IllegalStateException("It could not be added, nor all of yours put back. See " + folder.getFileName());
            }
            drop(file);
            throw new IllegalStateException("It could not be added. Nothing changed");
        } finally {
            newest = null;
            changed.run();
        }
        if (!trying) decided(before, from);
    }

    // Trying one -------------------------------------------------------------------------------

    /** The newest backup as it was read, or null when it was not looked at since the last change. */
    private Newest newest;
    /** The setup with the pack in it, while the player looks at their own. */
    private JsonObject theirs;

    private record Newest(Path file, JsonObject before) {
    }

    /** The pack the player is trying and has not decided on. */
    public Optional<From> trying() {
        return tried().map(n -> from(n.before()));
    }

    private Optional<Newest> tried() {
        if (newest == null) {
            var all = backups();
            JsonObject before = new JsonObject();
            // The one put aside last came after these. Trying them ended with it.
            if (!all.isEmpty() && number(all.getFirst()) > lastAside()) {
                try {
                    var read = readBackup(all.getFirst());
                    if (read.isEmpty()) problems.accept("A backup is damaged: " + all.getFirst().getFileName());
                    before = read.orElse(before);
                } catch (IOException e) {
                    // Perhaps only held by another program: looked at again the next time.
                    problems.accept("A backup could not be read: " + e);
                    return Optional.empty();
                }
            }
            newest = new Newest(all.isEmpty() ? null : all.getFirst(), before);
        }
        return Optional.of(newest).filter(n -> n.before().has("trying"));
    }

    private static From from(JsonObject before) {
        try {
            JsonObject o = before.getAsJsonObject("from");
            return new From(o.get("name").getAsString(), o.get("id").getAsString(), o.get("updated").getAsString());
        } catch (RuntimeException none) {
            return From.FRIEND;
        }
    }

    /**
     * Shows the player's own setup in place of the one they are trying, or theirs again. Nothing is decided by it, and
     * what they changed while trying comes back with theirs.
     */
    public void compare(boolean mine) {
        if (mine == (theirs != null)) return;
        if (mine) {
            var tried = tried();
            if (tried.isEmpty()) return;
            JsonObject own = moved(tried.get().before(), new ArrayList<>());
            theirs = now(own);
            hold(tried.get().file(), theirs);
            restore(own);
        } else {
            JsonObject back = theirs;
            theirs = null;
            restore(back);
            letGo();
        }
        changed.run();
    }

    /** Without this file only a crash while looking costs something, so a failure does not stop the look. */
    private void hold(Path tried, JsonObject setup) {
        JsonObject out = new JsonObject();
        out.addProperty("of", tried.getFileName().toString());
        out.add("theirs", setup);
        try {
            AtomicFiles.write(folder.resolve(HELD), out.toString().getBytes(UTF_8));
        } catch (IOException e) {
            problems.accept("The setup being tried could not be saved: " + e);
        }
    }

    private void letGo() {
        drop(folder.resolve(HELD));
    }

    /**
     * Once when the game has started: puts the setup the player is trying back on when the last game ended while they
     * looked at their own.
     */
    public void resume() {
        Path file = folder.resolve(HELD);
        if (!Files.exists(file)) return;
        try {
            var held = read(file);
            var tried = tried();
            // Its backup cannot be opened now: the next start tries again.
            if (newest == null) return;
            if (held.isPresent() && tried.isPresent()
                    && tried.get().file().getFileName().toString().equals(held.get().get("of").getAsString())) {
                restore(moved(held.get().getAsJsonObject("theirs"), new ArrayList<>()));
                changed.run();
            }
        } catch (IOException | RuntimeException e) {
            problems.accept("The setup being tried could not be put back on: " + e);
        }
        letGo();
    }

    /** Whether the player's own setup is shown while they are trying one. */
    public boolean comparing() {
        return theirs != null;
    }

    /** What stands now where this backup would put something back, in the same form. */
    private JsonObject now(JsonObject before) {
        JsonObject out = new JsonObject();
        if (before.has("settings")) {
            JsonObject values = new JsonObject();
            var every = every();
            for (String id : before.getAsJsonObject("settings").keySet()) {
                Setting<?> setting = every.get(id);
                if (setting == null) continue;
                values.add(id, before(setting, settings.own(setting)));
            }
            out.add("settings", values);
        }
        if (before.has("look")) {
            out.addProperty("look", look.code());
            out.addProperty("look_rest", look.rest());
        }
        if (before.has("hud")) out.add("hud", JsonParser.parseString(LayoutCodec.write(hud)));
        if (before.has("widgets")) out.add("widgets", widgetsNow(before.getAsJsonObject("widgets").keySet()));
        if (before.has("rules")) out.add("rules", rulesNow(before.getAsJsonObject("rules").keySet()));
        if (before.has("places")) {
            var lists = new LinkedHashMap<String, List<Waypoint>>();
            before.getAsJsonObject("places").keySet().forEach(island -> lists.put(island, saved(island)));
            out.add("places", PackCode.places(lists));
        }
        return out;
    }

    private JsonObject widgetsNow(Iterable<String> ids) {
        JsonObject out = new JsonObject();
        for (String id : ids) {
            out.add(id, custom.widgets().stream().filter(m -> m.id().equals(id)).findFirst()
                    .<JsonElement>map(CustomContent::json).orElse(JsonNull.INSTANCE));
        }
        return out;
    }

    private JsonObject rulesNow(Iterable<String> names) {
        JsonObject out = new JsonObject();
        for (String name : names) {
            out.add(name, custom.rules().stream().filter(m -> m.name().equals(name)).findFirst()
                    .<JsonElement>map(CustomContent::json).orElse(JsonNull.INSTANCE));
        }
        return out;
    }

    /**
     * Keeps what the player is trying. Undo still takes it back.
     *
     * @throws IllegalStateException when that could not be saved, with one short line for the player
     */
    public void keepTried() {
        compare(false);
        var tried = tried();
        if (tried.isEmpty()) return;
        JsonObject before = tried.get().before().deepCopy();
        before.remove("trying");
        try {
            AtomicFiles.write(tried.get().file(), before.toString().getBytes(UTF_8));
        } catch (IOException e) {
            problems.accept("Keeping a pack could not be saved: " + e);
            throw new IllegalStateException("That could not be saved. Try again");
        }
        newest = null;
        decided(before, from(before));
    }

    /** The player took this pack for good. */
    private void decided(JsonObject before, From from) {
        if (before.has("look")) look.replaced(before.get("look").getAsString());
        remember(from.id(), Optional.of(from.updated()));
    }

    // Featured packs in use --------------------------------------------------------------------

    /** Which version of each featured pack the player took, by id. */
    private Map<String, String> taken;

    private Map<String, String> taken() {
        if (taken == null) {
            taken = new LinkedHashMap<>();
            Path file = folder.resolve(TAKEN);
            if (Files.exists(file)) {
                try {
                    read(file).orElseThrow(() -> new IOException("damaged")).entrySet().forEach(e -> taken.put(e.getKey(), e.getValue().getAsString()));
                } catch (IOException | RuntimeException e) {
                    problems.accept("The featured packs in use could not be read: " + e);
                }
            }
        }
        return taken;
    }

    /** @param version the one in use now, or empty when the player has none of this pack */
    private void remember(String id, Optional<String> version) {
        if (id.isEmpty() || version.equals(Optional.ofNullable(taken().get(id)))) return;
        version.ifPresentOrElse(v -> taken().put(id, v), () -> taken().remove(id));
        JsonObject out = new JsonObject();
        taken().forEach(out::addProperty);
        try {
            Files.createDirectories(folder);
            AtomicFiles.write(folder.resolve(TAKEN), out.toString().getBytes(UTF_8));
        } catch (IOException e) {
            problems.accept("The featured packs in use could not be saved: " + e);
        }
    }

    /** Whether the maker changed this pack since the player took it. It never changes by itself. */
    public boolean updated(FeaturedPack pack) {
        String had = taken().get(pack.id());
        return had != null && had.compareTo(pack.updated().toString()) < 0;
    }

    @SuppressWarnings("unchecked")
    private <T> void set(Setting<T> setting, Object value) {
        settings.set(setting, (T) value);
    }

    /** A value as a backup holds it. Null is what the setting comes with, whatever the preset is when it goes back. */
    private static JsonElement before(Setting<?> setting, Object value) {
        return value.equals(setting.defaultValue()) ? JsonNull.INSTANCE : json(value);
    }

    /** Puts a setting back to what it comes with, over a preset that says something else. */
    private <T> void standard(Setting<T> setting) {
        if (settings.presetValue(setting).equals(setting.defaultValue())) settings.reset(setting);
        else settings.set(setting, setting.defaultValue());
    }

    private JsonObject backup(PackPlan plan, Set<Part> parts) {
        JsonObject out = new JsonObject();
        out.addProperty("format", 1);
        if (parts.contains(Part.SETTINGS)) {
            JsonObject old = new JsonObject();
            for (Value value : plan.values()) {
                old.add(value.setting().id().value(), before(value.setting(), value.from()));
            }
            out.add("settings", old);
        }
        if (parts.contains(Part.LOOK)) {
            out.addProperty("look", look.code());
            out.addProperty("look_rest", look.rest());
        }
        if (parts.contains(Part.HUD)) out.add("hud", JsonParser.parseString(LayoutCodec.write(hud)));
        if (parts.contains(Part.WIDGETS)) out.add("widgets", widgetsNow(plan.widgets().stream().map(w -> w.widget().id()).toList()));
        if (parts.contains(Part.RULES)) out.add("rules", rulesNow(plan.rules().stream().map(r -> r.rule().name()).toList()));
        if (parts.contains(Part.PLACES)) {
            var old = new LinkedHashMap<String, List<Waypoint>>();
            plan.places().keySet().forEach(island -> old.put(island, saved(island)));
            out.add("places", PackCode.places(old));
            out.add("places_after", PackCode.places(plan.places()));
        }
        return out;
    }

    private Path keep(JsonObject before) {
        try {
            Files.createDirectories(folder);
            var old = backups();
            long name = Math.max(System.currentTimeMillis(), Math.max(lastAside(), old.isEmpty() ? 0 : number(old.getFirst())) + 1);
            Path file = folder.resolve("before-" + name + ".json");
            AtomicFiles.write(file, before.toString().getBytes(UTF_8));
            old.stream().skip(KEEP - 1).forEach(this::drop);
            return file;
        } catch (IOException e) {
            problems.accept("The backup before a pack could not be written: " + e);
            throw new IllegalStateException("The backup could not be saved, so nothing changed");
        }
    }

    // Taking it back ---------------------------------------------------------------------------

    /** Whether there is a pack to take back. */
    public boolean canUndo() {
        return !backups().isEmpty();
    }

    /**
     * Puts back what the last pack replaced, and takes out what it added. What the player changed elsewhere since
     * stays, and so do waypoints and widgets made since. A damaged backup is put aside and nothing is undone: the
     * player asked for the last pack, and the next press is for the one before.
     *
     * @throws IllegalStateException when it could not be done or not as a whole, with one short line for the player
     */
    public void undo() {
        var all = backups();
        if (all.isEmpty()) throw new IllegalStateException("No pack to undo");
        Path file = all.getFirst();
        Optional<JsonObject> read;
        try {
            read = readBackup(file);
        } catch (IOException e) {
            problems.accept("A backup could not be read: " + e);
            throw new IllegalStateException("The last backup cannot be opened now. Try again");
        }
        if (read.isEmpty()) {
            problems.accept("A backup is damaged: " + file.getFileName());
            // The pack stays on, so no longer the player's own in its place.
            compare(false);
            if (!aside(file)) throw new IllegalStateException("The last backup is damaged: " + file.getFileName());
            newest = null;
            throw new IllegalStateException("The last backup is damaged and was put aside"
                    + (all.size() > 1 ? ". Undo again for the pack before" : ""));
        }
        JsonObject before = read.get();
        theirs = null;
        var lost = new ArrayList<String>();
        boolean whole = restore(moved(before, lost)) && lost.isEmpty();
        if (!lost.isEmpty()) problems.accept("Undoing a pack: no safe place in this version for " + lost);
        // What did not come back is only in that file.
        if (whole) drop(file);
        else aside(file);
        letGo();
        newest = null;
        remember(from(before).id(), had(before));
        changed.run();
        if (!whole) throw new IllegalStateException("Not all of it came back. The backup stays in " + folder.getFileName());
    }

    /** Which version of that pack the player had before. */
    private static Optional<String> had(JsonObject before) {
        try {
            return Optional.of(before.getAsJsonObject("from").get("had").getAsString());
        } catch (RuntimeException none) {
            return Optional.empty();
        }
    }

    /**
     * What a backup holds, or the copy that saving left beside it. Moves nothing.
     *
     * @return empty when both are damaged
     * @throws IOException when it cannot be opened, perhaps only now
     */
    private static Optional<JsonObject> readBackup(Path file) throws IOException {
        var main = read(file).filter(o -> o.has("format"));
        if (main.isPresent()) return main;
        AtomicFiles.keepBeforeWriting(file);
        return read(AtomicFiles.backupOf(file)).filter(o -> o.has("format"));
    }

    /** Empty when it is not there or damaged. */
    private static Optional<JsonObject> read(Path file) throws IOException {
        try {
            if (Files.size(file) > MAX_BACKUP) return Optional.empty();
            return JsonParser.parseString(Files.readString(file)) instanceof JsonObject o ? Optional.of(o) : Optional.empty();
        } catch (NoSuchFileException | CharacterCodingException | JsonParseException damaged) {
            return Optional.empty();
        }
    }

    /** Keeps a backup that could not be used, out of the way of the older ones. Whether it could. */
    private boolean aside(Path file) {
        try {
            Files.move(file, file.resolveSibling(ASIDE + file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            problems.accept("A backup could not be set aside: " + e);
            return false;
        }
    }

    /**
     * The backup with its settings under the ids of this version.
     *
     * @param lost gets the ids whose value has no safe place
     */
    private JsonObject moved(JsonObject before, List<String> lost) {
        if (!(before.get("settings") instanceof JsonObject old)) return before;
        var moved = settings.movedBackup(old.asMap());
        lost.addAll(moved.lost());
        JsonObject values = new JsonObject();
        moved.values().forEach(values::add);
        JsonObject out = before.deepCopy();
        out.add("settings", values);
        return out;
    }

    /** Each part on its own: one that fails does not keep the others from coming back. Whether all did. */
    private boolean restore(JsonObject before) {
        boolean whole = part(before, "settings", old -> {
            var every = every();
            old.getAsJsonObject().entrySet().forEach(e -> {
                Setting<?> setting = every.get(e.getKey());
                if (setting == null) return;
                if (e.getValue().isJsonNull()) standard(setting);
                else LookPreset.decode(setting, e.getValue()).ifPresent(value -> set(setting, value));
            });
        });
        whole &= part(before, "look", old -> {
            look.wear(old.getAsString());
            if (before.has("look_rest")) look.rest(before.get("look_rest").getAsString());
        });
        whole &= part(before, "hud", old -> {
            HudLayout back = LayoutCodec.read(old.toString()).layout();
            // A widget made since keeps its place. The pack's own go, and so do their places.
            var given = new HashSet<String>();
            if (before.has("widgets")) given.addAll(before.getAsJsonObject("widgets").keySet());
            var made = custom.widgets().stream().map(CustomWidget::hudId).filter(id -> back.at(null, id).isEmpty()).toList();
            hud.base().forEach((id, entry) -> {
                if (made.contains(id)) keep(back, null, id, entry, given);
            });
            hud.overrides().forEach((context, layer) -> layer.forEach((id, entry) -> {
                if (made.contains(id) && back.at(context, id).isEmpty()) keep(back, context, id, entry, given);
            }));
            back.setCardScale(hud.cardScale());
            hud.replaceWith(back);
        });
        whole &= part(before, "widgets", old -> old.getAsJsonObject().entrySet().forEach(e -> {
            if (e.getValue().isJsonNull()) custom.removeWidget(e.getKey());
            else custom.putWidget(CustomContent.widgetFrom(e.getValue().getAsJsonObject()));
        }));
        whole &= part(before, "rules", old -> old.getAsJsonObject().entrySet().forEach(e -> {
            if (e.getValue().isJsonNull()) custom.removeRule(e.getKey());
            else custom.putRule(CustomContent.ruleFrom(e.getValue().getAsJsonObject()));
        }));
        whole &= part(before, "places", old -> {
            JsonObject islands = old.getAsJsonObject();
            var lists = PackCode.places(islands, new int[1], true);
            JsonObject after = before.has("places_after") ? before.getAsJsonObject("places_after") : new JsonObject();
            var added = PackCode.places(after, new int[1], true);
            for (String island : islands.keySet()) {
                var back = new ArrayList<>(lists.getOrDefault(island, List.of()));
                if (after.has(island)) {
                    // Set since the pack: neither from it nor from before.
                    var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    back.forEach(w -> names.add(w.name()));
                    added.getOrDefault(island, List.of()).forEach(w -> names.add(w.name()));
                    saved(island).stream().filter(w -> !names.contains(w.name())).forEach(back::add);
                }
                waypoints.replace(island, back);
            }
        });
        return whole;
    }

    private boolean part(JsonObject before, String name, Consumer<JsonElement> back) {
        if (!before.has(name)) return true;
        try {
            back.accept(before.get(name));
            return true;
        } catch (RuntimeException e) {
            problems.accept("Undoing a pack: " + name + " could not be put back: " + e);
            return false;
        }
    }

    /** The newest first. */
    private List<Path> backups() {
        return backups("");
    }

    /** The number of the newest backup that was put aside, or 0. */
    private long lastAside() {
        return backups(ASIDE).stream().findFirst().map(Packs::number).orElse(0L);
    }

    private List<Path> backups(String prefix) {
        try (Stream<Path> all = Files.list(folder)) {
            return all.filter(p -> p.getFileName().toString().startsWith(prefix)
                            && BACKUP.matcher(p.getFileName().toString().substring(prefix.length())).matches())
                    .sorted(Comparator.comparingLong(Packs::number).reversed()).toList();
        } catch (IOException none) {
            return List.of();
        }
    }

    private static long number(Path file) {
        String name = file.getFileName().toString();
        try {
            return Long.parseLong(name.substring(name.lastIndexOf('-') + 1, name.length() - 5));
        } catch (NumberFormatException huge) {
            return 0;
        }
    }

    private void drop(Path file) {
        try {
            Files.deleteIfExists(file);
            Files.deleteIfExists(AtomicFiles.backupOf(file));
        } catch (IOException e) {
            problems.accept("An old backup could not be removed: " + e);
        }
    }

    private static JsonPrimitive json(Object value) {
        return switch (Objects.requireNonNull(value)) {
            case Boolean b -> new JsonPrimitive(b);
            case Number n -> new JsonPrimitive(n);
            default -> new JsonPrimitive(value.toString());
        };
    }
}
