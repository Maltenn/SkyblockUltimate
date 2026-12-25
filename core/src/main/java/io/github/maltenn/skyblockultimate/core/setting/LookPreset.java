package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * An area preset whose levels are looks (docs/themes.md section 4.2): a few named, sparse sets of
 * setting values, read from {@code presets/appearance.json}. The default look has no entries,
 * because the settings' own defaults are that look; the others are diffs from it.
 *
 * <p>Applying a level sets every setting it names and resets every other setting that any level
 * names, so switching looks never leaves a value of the previous look behind. Values are checked
 * against each setting's schema; a bad or unknown entry is reported and skipped, never fatal.
 * A look only carries display settings, never a feature switch or a keybind
 * ({@link #check}).
 */
public final class LookPreset {
    private final String area;
    private final Map<String, Map<String, JsonElement>> levels;

    private LookPreset(String area, Map<String, Map<String, JsonElement>> levels) {
        this.area = area;
        this.levels = levels;
    }

    /**
     * Reads the preset file: {@code {"area": "...", "levels": {"<name>": {"settings": {"<id>": value}}}}}.
     *
     * @throws IllegalArgumentException when the text is not such a file
     */
    public static LookPreset parse(String json) {
        try {
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            String area = root.get("area").getAsString();
            Map<String, Map<String, JsonElement>> levels = new LinkedHashMap<>();
            for (var level : root.getAsJsonObject("levels").entrySet()) {
                Map<String, JsonElement> values = new LinkedHashMap<>();
                JsonObject body = level.getValue().getAsJsonObject();
                if (body.has("settings")) {
                    for (var entry : body.getAsJsonObject("settings").entrySet()) {
                        values.put(entry.getKey(), entry.getValue());
                    }
                }
                levels.put(level.getKey(), Collections.unmodifiableMap(values));
            }
            if (levels.isEmpty()) {
                throw new IllegalArgumentException("no levels");
            }
            return new LookPreset(area, Collections.unmodifiableMap(levels));
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a look preset file: " + e.getMessage(), e);
        }
    }

    public String area() {
        return area;
    }

    /** The level names, in file order. */
    public List<String> levels() {
        return List.copyOf(levels.keySet());
    }

    /** The values one level names, by setting id (empty for the default look or an unknown name). */
    public Map<String, JsonElement> level(String name) {
        return levels.getOrDefault(name, Map.of());
    }

    /** Every setting id any level names. */
    public Set<String> ids() {
        Set<String> ids = new LinkedHashSet<>();
        levels.values().forEach(values -> ids.addAll(values.keySet()));
        return ids;
    }

    /**
     * The safety rules (settings-presets.md 2.1): every id is a known setting, no id is a feature
     * switch ({@code .enabled}) or a key, and every value is valid for its setting.
     *
     * @return one line per problem; empty when the file is fine
     */
    public List<String> check(Map<String, Setting<?>> known) {
        List<String> problems = new ArrayList<>();
        for (var level : levels.entrySet()) {
            for (var entry : level.getValue().entrySet()) {
                String id = entry.getKey();
                if (id.endsWith(".enabled") || id.contains(".key")) {
                    problems.add(level.getKey() + ": " + id + " is a feature switch or key; a look may not set it");
                    continue;
                }
                Setting<?> setting = known.get(id);
                if (setting == null) {
                    problems.add(level.getKey() + ": unknown setting " + id);
                } else if (decode(setting, entry.getValue()).isEmpty()) {
                    problems.add(level.getKey() + ": " + entry.getValue() + " is not valid for " + id);
                }
            }
        }
        return problems;
    }

    /**
     * Applies a level: the values it names, and the default for every other id the file names.
     * Entries that fail {@link #check} are skipped.
     *
     * @return the number of settings whose value changed
     */
    public int apply(Settings settings, Map<String, Setting<?>> known, String level) {
        Map<String, JsonElement> values = level(level);
        int changed = 0;
        for (String id : ids()) {
            if (id.endsWith(".enabled") || id.contains(".key")) {
                continue;
            }
            Setting<?> setting = known.get(id);
            if (setting == null) {
                continue;
            }
            Object before = settings.get(setting);
            JsonElement value = values.get(id);
            Optional<?> decoded = value == null ? Optional.empty() : decode(setting, value);
            if (value != null && decoded.isEmpty()) {
                continue;
            }
            if (decoded.isPresent()) {
                set(settings, setting, decoded.get());
            } else {
                settings.reset(setting);
            }
            if (!Objects.equals(before, settings.get(setting))) {
                changed++;
            }
        }
        return changed;
    }

    /**
     * The level the current values match: every id any level names has the level's value, or its
     * default where the level does not name it. Levels that name more settings are tried first,
     * so the default look (no entries) is the last resort.
     */
    public Optional<String> current(Settings settings, Map<String, Setting<?>> known) {
        List<String> order = new ArrayList<>(levels.keySet());
        order.sort(Comparator.comparingInt((String name) -> levels.get(name).size()).reversed());
        for (String name : order) {
            if (matches(settings, known, name)) {
                return Optional.of(name);
            }
        }
        return Optional.empty();
    }

    private boolean matches(Settings settings, Map<String, Setting<?>> known, String level) {
        Map<String, JsonElement> values = level(level);
        for (String id : ids()) {
            Setting<?> setting = known.get(id);
            if (setting == null) {
                continue;
            }
            JsonElement value = values.get(id);
            Object expected = value == null ? setting.defaultValue() : decode(setting, value).orElse(null);
            if (!Objects.equals(expected, settings.get(setting))) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(Settings settings, Setting<T> setting, Object value) {
        settings.set(setting, (T) value);
    }

    /** The JSON value as the setting's type, if it is valid for it. */
    public static <T> Optional<T> decode(Setting<T> setting, JsonElement element) {
        if (!(element instanceof JsonPrimitive primitive)) {
            return Optional.empty();
        }
        Object value = switch (setting.kind()) {
            case TOGGLE -> primitive.isBoolean() ? primitive.getAsBoolean() : null;
            case WHOLE_NUMBER -> whole(primitive) ? primitive.getAsLong() : null;
            case NUMBER -> primitive.isNumber() ? primitive.getAsDouble() : null;
            case TEXT, CHOICE, COLOR -> primitive.isString() ? primitive.getAsString() : null;
        };
        return value == null ? Optional.empty() : setting.validate(setting.valueType().cast(value));
    }

    /** Also false for one no {@code long} can hold: that would throw, or turn into some other number. */
    private static boolean whole(JsonPrimitive primitive) {
        if (!primitive.isNumber()) {
            return false;
        }
        double value = primitive.getAsDouble();
        return value == Math.rint(value) && Math.abs(value) < 0x1p63;
    }
}
