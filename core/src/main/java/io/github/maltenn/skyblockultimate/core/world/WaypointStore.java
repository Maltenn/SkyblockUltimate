package io.github.maltenn.skyblockultimate.core.world;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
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

/** The {@link Waypoints} service, stored in {@code waypoints.json}, saved a moment after each change. */
public final class WaypointStore implements Waypoints {
    private static final int SAVE_DELAY_TICKS = 40;

    private final ClientThread thread;
    private final Path file;
    private final Consumer<String> problems;
    private final Map<String, List<Waypoint>> islands = new LinkedHashMap<>();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private record Temporary(String island, Waypoint waypoint) {}
    private final List<Temporary> temporary = new ArrayList<>();
    private final SaveSlot saves;
    private boolean dirty;
    private int quietTicks;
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
            if (entry.island.equals(island)) all.add(entry.waypoint);
        }
        return List.copyOf(all);
    }

    @Override
    public Subscription temporary(String island, Waypoint waypoint) {
        thread.check("Waypoints.temporary");
        Temporary entry = new Temporary(island, waypoint);
        temporary.add(entry);
        notifyListeners();
        return () -> {
            thread.check("Waypoints.temporary.close");
            if (temporary.removeIf(value -> value == entry)) notifyListeners();
        };
    }

    /**
     * Every Glacite Mineshaft is one island to Hypixel, but its layouts are different maps. What is saved while a
     * layout is known belongs to that layout, and shows only there.
     */
    public void follow(Values values) {
        // Features read again when the island or server changes, so forgetting needs no notice of its own.
        values.observe(SkyblockValues.MINESHAFT_LAYOUT, next -> {
            layout = next.orElse(null);
            if (layout != null) notifyListeners();
        });
    }

    /** The list a new place goes to: the layout's own inside a known mineshaft, else the island's. */
    private String home(String island) {
        return layout != null && Islands.id(island).equals("glacite_mineshafts") ? island + "/" + layout : island;
    }

    @Override
    public List<Waypoint> savedOn(String island) {
        List<Waypoint> shared = islands.getOrDefault(island, List.of());
        String home = home(island);
        if (home.equals(island) || !islands.containsKey(home)) return List.copyOf(shared);
        List<Waypoint> all = new ArrayList<>(islands.get(home));
        for (Waypoint w : shared) if (find(islands.get(home), w.name()) < 0) all.add(w);
        return List.copyOf(all);
    }

    private static int find(List<Waypoint> list, String name) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).name().equalsIgnoreCase(name)) return i;
        return -1;
    }

    @Override
    public void put(String island, Waypoint waypoint) {
        thread.check("Waypoints.put");
        String home = home(island);
        List<Waypoint> shared = islands.get(island);
        int old = home.equals(island) || shared == null || find(islands.getOrDefault(home, List.of()), waypoint.name()) >= 0
                ? -1 : find(shared, waypoint.name());
        if (old >= 0) {
            Waypoint before = shared.get(old);
            // A new look keeps a place saved before layouts were known. A new spot is this layout's.
            if (before.x() == waypoint.x() && before.y() == waypoint.y() && before.z() == waypoint.z()) {
                home = island;
            } else {
                shared.remove(old);
                if (shared.isEmpty()) islands.remove(island);
            }
        }
        List<Waypoint> list = islands.computeIfAbsent(home, k -> new ArrayList<>());
        int at = find(list, waypoint.name());
        // An edit keeps its place in the list.
        if (at >= 0) {
            if (list.get(at).equals(waypoint)) return;
            list.set(at, waypoint);
        } else {
            list.add(waypoint);
        }
        changed();
    }

    @Override
    public boolean append(String island, List<Waypoint> additions) {
        thread.check("Waypoints.append");
        if (additions.isEmpty()) return true;
        var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Waypoint point : savedOn(island)) names.add(point.name());
        for (Waypoint point : additions) if (!names.add(point.name())) return false;
        islands.computeIfAbsent(home(island), k -> new ArrayList<>()).addAll(additions);
        changed();
        return true;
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
        String key = find(islands.getOrDefault(home(island), List.of()), name) >= 0 ? home(island) : island;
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
            Optional<byte[]> bytes = AtomicFiles.read(file, WaypointStore::isReadable);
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
                            o.get("z").getAsInt(), (int) Long.parseLong(o.get("color").getAsString(), 16), mark(o)));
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
        if (o.has("mark")) {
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
