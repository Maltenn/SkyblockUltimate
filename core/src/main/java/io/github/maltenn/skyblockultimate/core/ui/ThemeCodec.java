package io.github.maltenn.skyblockultimate.core.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.Id;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Reads and writes themes as JSON, the format packs carry:
 *
 * <pre>{@code
 * {"format": 1, "id": "my_theme", "parent": "modern",
 *  "colors": {"accent": "#FFE0AF68"}, "numbers": {"radius": 6}}
 * }</pre>
 *
 * Colours are {@code #RRGGBB} or {@code #AARRGGBB}. Unknown fields and tokens are kept, so a theme
 * written for a newer version still loads.
 */
public final class ThemeCodec {
    public static final int FORMAT = 1;

    private ThemeCodec() {
    }

    /**
     * @param parents looks up the parent theme by id; may return {@code null}, which fails the load
     * @throws IllegalArgumentException when the JSON is not a valid theme
     */
    public static Theme read(String json, Function<Id, Theme> parents) {
        JsonObject root;
        try {
            root = JsonParser.parseString(json).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("theme is not a JSON object", e);
        }
        int format = root.has("format") ? root.get("format").getAsInt() : FORMAT;
        if (format > FORMAT) {
            throw new IllegalArgumentException("theme format " + format + " is newer than supported " + FORMAT);
        }
        Id id = Id.of(string(root, "id"));
        Theme parent = null;
        if (root.has("parent")) {
            Id parentId = Id.of(string(root, "parent"));
            parent = parents.apply(parentId);
            if (parent == null) {
                throw new IllegalArgumentException("theme " + id + " has unknown parent " + parentId);
            }
        }
        Map<Id, Integer> colors = new HashMap<>();
        if (root.has("colors")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("colors").entrySet()) {
                colors.put(Id.of(e.getKey()), parseColor(e.getValue().getAsString()));
            }
        }
        Map<String, Float> numbers = new HashMap<>();
        if (root.has("numbers")) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("numbers").entrySet()) {
                float value = e.getValue().getAsFloat();
                if (!Float.isFinite(value)) {
                    throw new IllegalArgumentException("theme number " + e.getKey() + " is not finite");
                }
                numbers.put(e.getKey(), value);
            }
        }
        return new Theme(id, parent, colors, numbers);
    }

    public static String write(Theme theme) {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("id", theme.id().value());
        if (theme.parent() != null) {
            root.addProperty("parent", theme.parent().id().value());
        }
        JsonObject colors = new JsonObject();
        theme.ownColors().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> colors.addProperty(e.getKey().value(), formatColor(e.getValue())));
        root.add("colors", colors);
        JsonObject numbers = new JsonObject();
        theme.ownNumbers().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> numbers.addProperty(e.getKey(), e.getValue()));
        root.add("numbers", numbers);
        return root.toString();
    }

    public static int parseColor(String text) {
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (!hex.matches("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) {
            throw new IllegalArgumentException("not a colour: " + text);
        }
        long value = Long.parseLong(hex, 16);
        return hex.length() == 6 ? (int) (0xFF000000L | value) : (int) value;
    }

    public static String formatColor(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    private static String string(JsonObject root, String field) {
        if (!root.has(field)) {
            throw new IllegalArgumentException("theme has no '" + field + "'");
        }
        return root.get(field).getAsString();
    }
}
