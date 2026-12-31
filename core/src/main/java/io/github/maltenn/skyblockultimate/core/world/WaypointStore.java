package io.github.maltenn.skyblockultimate.core.world;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.PerFeature;
import io.github.maltenn.skyblockultimate.core.storage.SaveSlot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** The {@link Waypoints} service, stored in {@code waypoints.json}, saved a moment after each change. */
public final class WaypointStore implements Waypoints, PerFeature<Waypoints> {
    private static final int SAVE_DELAY_TICKS = 40;
    /** {@code TOPA_1} in front names the layout already, so world.ordered_route can find it in the shared list. */
    private static final Pattern CODED = Pattern.compile("(?i)[a-z]{4}_[a-z\\d](?=[\\s#:]|$)");

    private final ClientThread thread;
    private final Path file;
    private final Consumer<String> problems;
    private final Map<String, List<Waypoint>> islands = new LinkedHashMap<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private record Temporary(Id feature, String island, Waypoint waypoint) {}
    private final List<Temporary> temporary = new ArrayList<>();
    private Predicate<Id> shown = feature -> true;
    private final SaveSlot saves;
    private boolean dirty;
    private int quietTicks;
    /** The Glacite Mineshaft layout the player is in, or null. */
    private String layout;

    public WaypointStore(ClientThread thread, Path file, Executor io, Consumer<String> problems) {
        this.thread = Objects.requireNonNull(thread);
        this.file = Objects.requireNonNull(file);
        Objects.requireNonNull(io);
        this.problems = Objects.requireNonNull(problems);
        saves = new SaveSlot(io, e -> problems.accept("Waypoints could not be saved: " + e));
    }

    @Override
    public List<Waypoint> on(String island) {
        if (temporary.isEmpty()) return savedOn(island);
        List<Waypoint> all = new ArrayList<>(savedOn(island));
        for (Temporary entry : temporary) {
            if (entry.island.equals(island) && (entry.feature == null || shown.test(entry.feature))) all.add(entry.waypoint);
        }
        return List.copyOf(all);
    }

    @Override
    public Subscription temporary(String island, Waypoint waypoint) {
        return temporary(null, island, waypoint);
    }

    /** Which features' temporary markers count. Call again whenever the answer may have changed. */
    public void setShown(Predicate<Id> next) {
        thread.check("Waypoints.setShown");
        shown = Objects.requireNonNull(next);
        if (!temporary.isEmpty()) notifyListeners();
    }

    @Override
    public Waypoints forFeature(Id id) {
        return new View(id);
    }

    /** The same store, which only remembers whose the temporary markers are. */
    private final class View implements Waypoints {
        private final Id feature;

        View(Id feature) {
            this.feature = feature;
        }

        @Override
        public Subscription temporary(String island, Waypoint waypoint) {
            return WaypointStore.this.temporary(feature, island, waypoint);
        }

        @Override
        public List<Waypoint> on(String island) {
            return WaypointStore.this.on(island);
        }

        @Override
        public List<Waypoint> savedOn(String island) {
            return WaypointStore.this.savedOn(island);
        }

        @Override
        public void put(String island, Waypoint waypoint) {
            WaypointStore.this.put(island, waypoint);
        }

        @Override
        public boolean append(String island, List<Waypoint> additions) {
            return WaypointStore.this.append(island, additions);
        }

        @Override
        public boolean replace(String island, String name, Waypoint next) {
            return WaypointStore.this.replace(island, name, next);
        }

        @Override
        public List<String> islands() {
            return WaypointStore.this.islands();
        }

        @Override
        public boolean remove(String island, String name) {
            return WaypointStore.this.remove(island, name);
        }

        @Override
        public Subscription onChange(Runnable listener) {
            return WaypointStore.this.onChange(listener);
        }
    }

    private Subscription temporary(Id feature, String island, Waypoint waypoint) {
        thread.check("Waypoints.temporary");
        Temporary entry = new Temporary(feature, island, waypoint);
        temporary.add(entry);
        notifyListeners();
        return () -> {
            thread.check("Waypoints.temporary.close");
            if (temporary.removeIf(value -> value == entry)) notifyListeners();
        };
    }

    /**
     * All Glacite Mineshafts are one island to Hypixel, but each layout is another map. What is saved while the layout
     * is known belongs to it, and shows only there.
     */
    public void follow(Values values) {
        // Whoever draws reads again when the island or server changes, so the end of a layout needs no notice.
        values.observe(SkyblockValues.MINESHAFT_LAYOUT, next -> {
            layout = next.orElse(null);
            if (layout != null) notifyListeners();
        });
    }

    /** The list of the layout the player is in, or the island's own. */
    private String home(String island) {
        return layout != null && Islands.id(island).equals("glacite_mineshafts") ? island + "/" + layout : island;
    }

    private static int find(List<Waypoint> list, String name) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).name().equalsIgnoreCase(name)) return i;
        return -1;
    }

    private List<Waypoint> list(String key) {
        return islands.getOrDefault(key, List.of());
    }

    /** The list that holds this name here, the layout's before the one all mineshafts share. */
    private String holder(String island, String name) {
        String home = home(island);
        return find(list(home), name) >= 0 ? home : island;
    }

    @Override
    public List<Waypoint> savedOn(String island) {
        String home = home(island);
        if (home.equals(island) || !islands.containsKey(home)) return List.copyOf(list(island));
        List<Waypoint> all = new ArrayList<>(list(home));
        for (Waypoint w : list(island)) if (find(list(home), w.name()) < 0) all.add(w);
        return List.copyOf(all);
    }

    @Override
    public void put(String island, Waypoint waypoint) {
        thread.check("Waypoints.put");
        String key = holder(island, waypoint.name());
        int at = find(list(key), waypoint.name());
        if (key.equals(island) && !CODED.matcher(waypoint.name()).lookingAt()) {
            // A new look keeps a place all mineshafts share. A new spot is this layout's, and hides the shared one here.
            boolean moved = at < 0 || !sameSpot(list(key).get(at), waypoint);
            if (moved && !home(island).equals(island)) {
                key = home(island);
                at = -1;
            }
        }
        List<Waypoint> list = islands.computeIfAbsent(key, k -> new ArrayList<>());
        // An edit keeps its place in the list.
        if (at >= 0) {
            if (list.get(at).equals(waypoint)) return;
            list.set(at, waypoint);
        } else {
            list.add(waypoint);
        }
        changed();
    }

    private static boolean sameSpot(Waypoint a, Waypoint b) {
        return a.x() == b.x() && a.y() == b.y() && a.z() == b.z();
    }

    @Override
    public boolean replace(String island, String name, Waypoint next) {
        thread.check("Waypoints.replace");
        String key = holder(island, name);
        int at = find(list(key), name);
        if (at < 0) return false;
        if (!name.equalsIgnoreCase(next.name()) && find(savedOn(island), next.name()) >= 0) return false;
        List<Waypoint> list = islands.get(key);
        if (list.get(at).equals(next)) return true;
        list.set(at, next);
        changed();
        return true;
    }

    @Override
    public List<String> islands() {
        return List.copyOf(islands.keySet());
    }

    @Override
    public boolean append(String island, List<Waypoint> additions) {
        thread.check("Waypoints.append");
        if (additions.isEmpty()) return true;
        var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Waypoint point : savedOn(island)) names.add(point.name());
        for (Waypoint point : additions) if (!names.add(point.name())) return false;
        for (Waypoint point : additions) {
            String key = CODED.matcher(point.name()).lookingAt() ? island : home(island);
            islands.computeIfAbsent(key, k -> new ArrayList<>()).add(point);
        }
        changed();
        return true;
    }

    /** Every island with saved waypoints. */
    public Map<String, List<Waypoint>> all() {
        Map<String, List<Waypoint>> out = new LinkedHashMap<>();
        islands.forEach((island, list) -> out.put(island, List.copyOf(list)));
        return out;
    }

    /** Puts these in place of all saved waypoints of one island, in this order. */
    public void replace(String island, List<Waypoint> list) {
        thread.check("Waypoints.replace");
        if (list.isEmpty()) islands.remove(island);
        else islands.put(island, new ArrayList<>(list));
        changed();
    }

    /** Sets a place by hand. One that is already saved moves and keeps its colour, opacity and mark. */
    public void place(String island, String name, int x, int y, int z, int argb) {
        for (Waypoint old : savedOn(island)) {
            if (!old.name().equalsIgnoreCase(name)) continue;
            put(island, new Waypoint(name, x, y, z, old.argb(), old.mark()));
            return;
        }
        put(island, new Waypoint(name, x, y, z, argb));
    }

    @Override
    public boolean remove(String island, String name) {
        thread.check("Waypoints.remove");
        String key = holder(island, name);
        List<Waypoint> list = islands.get(key);
        if (list == null || !list.removeIf(w -> w.name().equalsIgnoreCase(name))) {
            return false;
        }
        if (list.isEmpty()) {
            islands.remove(key);
        }
        changed();
        return true;
    }

    @Override
    public Subscription onChange(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener));
        return () -> listeners.remove(listener);
    }

    private void changed() {
        dirty = true;
        quietTicks = 0;
        notifyListeners();
    }

    private void notifyListeners() {
        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    /** Call once per client tick. Starts a save when changes have settled. */
    public void tick() {
        if (dirty && ++quietTicks >= SAVE_DELAY_TICKS) {
            String json = toJson();
            dirty = false;
            saves.later(file, json.getBytes(UTF_8));
        }
    }

    /** Saves pending changes now. For shutdown. */
    public void flush() {
        if (dirty) {
            dirty = false;
            saves.now(file, toJson().getBytes(UTF_8));
        } else {
            saves.flush();
        }
    }

    /** Loads the file, if there is one. Entries that are not valid are skipped. */
    public void load() {
        thread.check("Waypoints.load");
        try {
            Optional<byte[]> bytes = saves.read(file, WaypointStore::isReadable);
            if (bytes.isEmpty()) {
                if (Files.exists(file)) {
                    problems.accept("waypoints.json could not be read; no waypoints loaded");
                }
                return;
            }
            loadJson(new String(bytes.get(), UTF_8));
        } catch (IOException e) {
            problems.accept("waypoints.json could not be read: " + e);
        }
    }

    static boolean isReadable(byte[] bytes) {
        try {
            return JsonParser.parseString(new String(bytes, UTF_8)).isJsonObject();
        } catch (JsonParseException e) {
            return false;
        }
    }

    void loadJson(String json) {
        islands.clear();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        JsonObject all = root.has("islands") && root.get("islands").isJsonObject()
                ? root.getAsJsonObject("islands") : new JsonObject();
        for (Map.Entry<String, JsonElement> island : all.entrySet()) {
            if (!island.getValue().isJsonArray()) {
                continue;
            }
            List<Waypoint> list = new ArrayList<>();
            for (JsonElement element : island.getValue().getAsJsonArray()) {
                try {
                    JsonObject o = element.getAsJsonObject();
                    list.add(new Waypoint(o.get("name").getAsString(), o.get("x").getAsInt(), o.get("y").getAsInt(),
                            o.get("z").getAsInt(), (int) Long.parseLong(o.get("color").getAsString(), 16), mark(o),
                            !o.has("hidden") || !o.get("hidden").getAsBoolean()));
                } catch (RuntimeException e) {
                    problems.accept("A waypoint on " + island.getKey() + " was skipped: " + e.getMessage());
                }
            }
            if (!list.isEmpty()) {
                islands.put(island.getKey(), list);
            }
        }
    }

    /** A mark from a newer version shows in full instead of losing the place. */
    private static Waypoint.Mark mark(JsonObject o) {
        if (o.has("mark") && o.get("mark").isJsonPrimitive()) {
            for (var mark : Waypoint.Mark.values()) {
                if (mark.name().equalsIgnoreCase(o.get("mark").getAsString())) return mark;
            }
        }
        return Waypoint.Mark.FULL;
    }

    String toJson() {
        JsonObject all = new JsonObject();
        islands.forEach((island, list) -> {
            JsonArray array = new JsonArray();
            for (Waypoint w : list) {
                JsonObject o = new JsonObject();
                o.addProperty("name", w.name());
                o.addProperty("x", w.x());
                o.addProperty("y", w.y());
                o.addProperty("z", w.z());
                o.addProperty("color", String.format(java.util.Locale.ROOT, "%08X", w.argb()));
                if (w.mark() != Waypoint.Mark.FULL) o.addProperty("mark", w.mark().name().toLowerCase(java.util.Locale.ROOT));
                if (!w.shown()) o.addProperty("hidden", true);
                array.add(o);
            }
            all.add(island, array);
        });
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        root.add("islands", all);
        return root.toString();
    }
}
