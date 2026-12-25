package io.github.maltenn.skyblockultimate.core.world;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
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

    @Override
    public List<Waypoint> savedOn(String island) {
        return List.copyOf(islands.getOrDefault(island, List.of()));
    }

    @Override
    public void put(String island, Waypoint waypoint) {
        thread.check("Waypoints.put");
        List<Waypoint> list = islands.computeIfAbsent(island, k -> new ArrayList<>());
        int at = 0;
        while (at < list.size() && !list.get(at).name().equalsIgnoreCase(waypoint.name())) at++;
        // An edit keeps its place in the list.
        if (at < list.size()) {
            if (list.get(at).equals(waypoint)) return;
            list.set(at, waypoint);
        } else {
            list.add(waypoint);
        }
        changed();
    }

    @Override
    public boolean replace(String island, String name, Waypoint next) {
        thread.check("Waypoints.replace");
        List<Waypoint> list = islands.getOrDefault(island, List.of());
        int at = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).name().equalsIgnoreCase(name)) at = i;
            else if (list.get(i).name().equalsIgnoreCase(next.name())) return false;
        }
        if (at < 0) return false;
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
        for (Waypoint point : islands.getOrDefault(island, List.of())) names.add(point.name());
        for (Waypoint point : additions) if (!names.add(point.name())) return false;
        islands.computeIfAbsent(island, k -> new ArrayList<>()).addAll(additions);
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
        List<Waypoint> list = islands.get(island);
        if (list == null || !list.removeIf(w -> w.name().equalsIgnoreCase(name))) {
            return false;
        }
        if (list.isEmpty()) {
            islands.remove(island);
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
