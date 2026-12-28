package io.github.maltenn.skyblockultimate.core.preset;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * What the presets Minimal and Everything change, by area. Balanced is what the code's own defaults say, so it has no
 * entries and no file. A file names settings by id and cards by widget id; what it names wrongly is left out with a
 * line in the log, and an id nobody declares does nothing.
 */
public final class PresetCatalog {
    /** The areas with presets, in the order of the settings screen. How far the game is thinned out is no preset here. */
    public static final List<String> AREAS = List.of("everyday", "combat", "garden", "mining", "dungeons", "fishing", "foraging",
            "items", "world");
    static final PresetCatalog NONE = new PresetCatalog(Map.of());

    /**
     * @param settings by setting id
     * @param cards by widget id: whether the card is on the HUD
     */
    public record Entries(Map<Id, JsonElement> settings, Map<Id, Boolean> cards) {
        static final Entries NONE = new Entries(Map.of(), Map.of());

        public Entries {
            settings = Map.copyOf(settings);
            cards = Map.copyOf(cards);
        }
    }

    private final Map<String, Entries> entries;

    private PresetCatalog(Map<String, Entries> entries) {
        this.entries = entries;
    }

    /** The presets that come with the mod. */
    public static PresetCatalog builtIn(Consumer<String> problems) {
        var out = new LinkedHashMap<String, Entries>();
        for (String area : AREAS) {
            try (InputStream in = PresetCatalog.class.getResourceAsStream("/skyblockultimate/presets/" + area + ".json")) {
                if (in == null) {
                    problems.accept("No presets for " + area);
                    continue;
                }
                read(area, new String(in.readAllBytes(), UTF_8), out, problems);
            } catch (IOException e) {
                problems.accept("The presets for " + area + " could not be read: " + e);
            }
        }
        return new PresetCatalog(Map.copyOf(out));
    }

    /** One file on its own. */
    static PresetCatalog of(String area, String json, Consumer<String> problems) {
        var out = new LinkedHashMap<String, Entries>();
        read(area, json, out, problems);
        return new PresetCatalog(out);
    }

    /** What an area's preset changes. Nothing for Balanced. */
    public Entries entries(String area, String level) {
        return entries.getOrDefault(area + "." + level, Entries.NONE);
    }

    private static void read(String area, String json, Map<String, Entries> out, Consumer<String> problems) {
        JsonObject root;
        try {
            root = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            problems.accept("The presets for " + area + " are damaged: " + e.getMessage());
            return;
        }
        for (String level : List.of(Presets.MINIMAL, Presets.EVERYTHING)) {
            if (!(root.get(level) instanceof JsonObject one)) continue;
            var settings = new LinkedHashMap<Id, JsonElement>();
            each(area, one, "settings", problems, (id, value) -> {
                if (!value.isJsonPrimitive()) return false;
                settings.put(id, value);
                return true;
            });
            var cards = new LinkedHashMap<Id, Boolean>();
            each(area, one, "cards", problems, (id, value) -> {
                if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) return false;
                cards.put(id, value.getAsBoolean());
                return true;
            });
            out.put(area + "." + level, new Entries(settings, cards));
        }
    }

    private interface Entry {
        /** Whether the value can be one. */
        boolean take(Id id, JsonElement value);
    }

    private static void each(String area, JsonObject level, String part, Consumer<String> problems, Entry entry) {
        if (!(level.get(part) instanceof JsonObject all)) return;
        all.entrySet().forEach(e -> {
            boolean taken;
            try {
                taken = entry.take(Id.of(e.getKey()), e.getValue());
            } catch (IllegalArgumentException typo) {
                taken = false;
            }
            if (!taken) problems.accept("Left out of the presets for " + area + ": " + e.getKey());
        });
    }
}
