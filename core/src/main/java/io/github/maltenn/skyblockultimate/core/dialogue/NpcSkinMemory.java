package io.github.maltenn.skyblockultimate.core.dialogue;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins.Skin;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * The NPC skins this player's game has seen (issue #95): when somebody who stands there talks, the
 * game already knows the skin they wear, so its id is kept by name. It fills the gaps of the
 * bundled table and wins over it, so a look Hypixel changes is right again after one visit. Only
 * ids, only in a local file; nothing is sent anywhere. Client thread, except the write.
 */
public final class NpcSkinMemory {
    /** Far more than SkyBlock has NPCs; the oldest go first. */
    static final int LIMIT = 2000;

    private final Map<String, Skin> seen = new LinkedHashMap<>();
    private final Path file;
    private final Executor io;
    private final Consumer<String> problems;
    private volatile long revision;

    public NpcSkinMemory(Path file, Executor io, Consumer<String> problems) {
        this.file = file;
        this.io = io;
        this.problems = problems;
        try {
            AtomicFiles.readExpendable(file, NpcSkinMemory::valid).ifPresent(bytes -> seen.putAll(decode(bytes)));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot read the seen NPC skins: " + e);
        }
    }

    private static Map<String, Skin> decode(byte[] bytes) {
        JsonObject json = JsonParser.parseString(new String(bytes, UTF_8)).getAsJsonObject();
        Map<String, Skin> skins = new LinkedHashMap<>();
        json.getAsJsonObject("npcs").entrySet()
                .forEach(e -> skins.put(e.getKey(), Skin.parse(e.getValue().getAsString())));
        return skins;
    }

    private static boolean valid(byte[] bytes) {
        try {
            decode(bytes);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public Optional<Skin> find(String speaker, boolean rift) {
        return NpcSkins.find(seen, speaker, rift);
    }

    public int size() {
        return seen.size();
    }

    /** Keeps the skin an NPC was seen in; writes only when it is news. */
    public void remember(String speaker, boolean rift, Skin skin) {
        String key = NpcSkins.key(speaker, rift);
        if (key.isBlank() || skin.equals(seen.get(key))) {
            return;
        }
        seen.remove(key);
        seen.put(key, skin);
        if (seen.size() > LIMIT) {
            seen.remove(seen.keySet().iterator().next());
        }
        long next = ++revision;
        Map<String, String> rows = new TreeMap<>();
        seen.forEach((name, s) -> rows.put(name, s.toString()));
        io.execute(() -> write(next, rows));
    }

    private synchronized void write(long current, Map<String, String> rows) {
        if (current != revision) {
            return; // a newer one follows
        }
        try {
            AtomicFiles.write(file, new Gson().toJson(Map.of("version", 1, "npcs", rows)).getBytes(UTF_8));
        } catch (IOException | RuntimeException e) {
            problems.accept("Cannot save the seen NPC skins: " + e);
        }
    }
}
