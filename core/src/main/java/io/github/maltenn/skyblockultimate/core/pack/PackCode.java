package io.github.maltenn.skyblockultimate.core.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CodeText;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.ShareCode;
import io.github.maltenn.skyblockultimate.core.hud.HudLayout;
import io.github.maltenn.skyblockultimate.core.hud.LayoutCodec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * A pack as text, in the family of the widget and layout codes. The same text is the file. It comes from a stranger:
 * reading one changes nothing, bounds everything, and says what it left out.
 */
public final class PackCode {
    public static final String PREFIX = "SBU-PACK1:";
    /** The most text a pack can hold, and the longest code. */
    public static final int MAX_JSON = 1024 * 1024;
    public static final int MAX_CODE = 1024 * 1024;
    static final int MAX_SETTINGS = 5_000;
    static final int MAX_PLACES = 5_000;
    private static final int MAX_LOOK = 300;
    private static final Pattern ISLAND = Pattern.compile("[a-z0-9_]{1,40}");
    private static final Pattern UNSEEN = Pattern.compile("[\\p{Cc}\\u202a-\\u202e\\u2066-\\u2069]");
    /** A private island. Its places lead nowhere for a friend. */
    static final String OWN_ISLAND = "dynamic";

    public sealed interface Read {
        /** @param leftOut one short line for each thing that cannot be added */
        record Ok(Pack pack, List<String> leftOut) implements Read {
        }

        /** @param why one short line for the player */
        record Failed(String why) implements Read {
        }
    }

    private PackCode() {
    }

    public static String write(Pack pack) {
        JsonObject root = new JsonObject();
        root.addProperty("format", 1);
        if (!pack.settings().isEmpty()) {
            JsonObject settings = new JsonObject();
            pack.settings().forEach(settings::add);
            root.add("settings", settings);
        }
        pack.look().ifPresent(code -> root.addProperty("look", code));
        pack.hud().ifPresent(hud -> root.add("hud", JsonParser.parseString(LayoutCodec.write(hud))));
        if (!pack.widgets().isEmpty()) {
            JsonArray widgets = new JsonArray();
            for (CustomWidget widget : pack.widgets()) {
                JsonObject one = new JsonObject();
                one.addProperty("id", widget.id());
                one.add("widget", ShareCode.data(widget));
                widgets.add(one);
            }
            root.add("widgets", widgets);
        }
        if (!pack.rules().isEmpty()) {
            JsonArray rules = new JsonArray();
            for (Rule rule : pack.rules()) {
                JsonObject one = new JsonObject();
                one.add("rule", ShareCode.data(rule));
                if (!rule.enabled()) one.addProperty("on", false);
                rules.add(one);
            }
            root.add("rules", rules);
        }
        if (!pack.places().isEmpty()) root.add("places", places(pack.places()));
        return CodeText.pack(PREFIX, root);
    }

    static JsonObject places(Map<String, List<Waypoint>> places) {
        JsonObject out = new JsonObject();
        places.forEach((island, list) -> {
            JsonArray all = new JsonArray();
            for (Waypoint w : list) {
                JsonObject one = new JsonObject();
                one.addProperty("name", w.name());
                one.addProperty("x", w.x());
                one.addProperty("y", w.y());
                one.addProperty("z", w.z());
                one.addProperty("color", String.format(Locale.ROOT, "%08X", w.argb()));
                if (w.mark() != Waypoint.Mark.FULL) one.addProperty("mark", w.mark().name().toLowerCase(Locale.ROOT));
                if (!w.shown()) one.addProperty("hidden", true);
                all.add(one);
            }
            out.add(island, all);
        });
        return out;
    }

    /** What the text holds. Never throws, and changes nothing. */
    public static Read read(String text) {
        try {
            if (text == null || text.isBlank()) return new Read.Failed("Copy a pack code first");
            if (text.length() > MAX_CODE) return new Read.Failed("This is too long for a pack");
            String code = CodeText.bare(text);
            if (!code.startsWith(PREFIX)) {
                return new Read.Failed(code.matches("(?s)SBU-PACK[0-9]{1,4}:.*") ? CodeText.NEWER
                        : code.startsWith("SBU") ? "This code holds one thing, not a pack" : "This is no pack code");
            }
            return decode(CodeText.unpack(code.substring(PREFIX.length()), MAX_JSON));
        } catch (NumberFormatException wrong) {
            return new Read.Failed(CodeText.DAMAGED);
        } catch (IllegalArgumentException wrong) {
            return new Read.Failed(wrong.getMessage() == null ? CodeText.DAMAGED : wrong.getMessage());
        } catch (RuntimeException | StackOverflowError wrong) {
            return new Read.Failed(CodeText.DAMAGED);
        }
    }

    /** What a pack holds that lies open as JSON, as in the live data. Never throws, and changes nothing. */
    public static Read of(JsonObject pack) {
        try {
            JsonObject root = pack.deepCopy();
            if (!root.has("format")) root.addProperty("format", 1);
            return decode(root);
        } catch (IllegalArgumentException wrong) {
            return new Read.Failed(wrong.getMessage() == null ? CodeText.DAMAGED : wrong.getMessage());
        } catch (RuntimeException | StackOverflowError wrong) {
            return new Read.Failed(CodeText.DAMAGED);
        }
    }

    private static Read decode(JsonObject root) {
        JsonElement format = root.get("format");
        if (format == null) return new Read.Failed(CodeText.DAMAGED);
        if (!format.toString().equals("1")) return new Read.Failed(CodeText.NEWER);
        var left = new ArrayList<String>();
        for (String part : root.keySet()) {
            if (!List.of("format", "settings", "look", "hud", "widgets", "rules", "places").contains(part)) {
                left.add("A part from a newer version of the mod");
                break;
            }
        }
        var pack = new Pack(settings(root, left), look(root), hud(root, left), widgets(root, left), rules(root, left), places(root, left));
        for (Pack.Part part : Pack.Part.values()) if (pack.has(part)) return new Read.Ok(pack, List.copyOf(left));
        return new Read.Failed(left.isEmpty() ? "This pack is empty" : "Nothing in this pack can be added");
    }

    private static Map<String, JsonPrimitive> settings(JsonObject root, List<String> left) {
        var out = new LinkedHashMap<String, JsonPrimitive>();
        if (!root.has("settings")) return out;
        JsonObject settings = root.getAsJsonObject("settings");
        if (settings.size() > MAX_SETTINGS) throw new IllegalArgumentException("This pack holds too much");
        int odd = 0;
        for (var entry : settings.entrySet()) {
            if (entry.getValue().isJsonPrimitive()) out.put(entry.getKey(), entry.getValue().getAsJsonPrimitive());
            else odd++;
        }
        if (odd > 0) left.add(count(odd, "setting") + " that cannot be read");
        return out;
    }

    private static Optional<String> look(JsonObject root) {
        return root.has("look") ? Optional.of(root.get("look").getAsString()).filter(code -> !code.isBlank() && code.length() <= MAX_LOOK)
                : Optional.empty();
    }

    private static Optional<HudLayout> hud(JsonObject root, List<String> left) {
        if (!root.has("hud")) return Optional.empty();
        LayoutCodec.Loaded loaded;
        try {
            loaded = LayoutCodec.read(root.getAsJsonObject("hud").toString());
        } catch (IllegalArgumentException newer) {
            left.add("The HUD places need a newer version of the mod");
            return Optional.empty();
        }
        if (!loaded.problems().isEmpty()) left.add(count(loaded.problems().size(), "card place") + " that cannot be read");
        return Optional.of(loaded.layout());
    }

    private static List<CustomWidget> widgets(JsonObject root, List<String> left) {
        var out = new ArrayList<CustomWidget>();
        if (!root.has("widgets")) return out;
        JsonArray all = root.getAsJsonArray("widgets");
        if (all.size() > CustomContent.MAX_WIDGETS) throw new IllegalArgumentException("This pack holds too many widgets");
        var ids = new HashSet<String>();
        for (JsonElement element : all) {
            String name = "";
            try {
                JsonObject one = element.getAsJsonObject();
                name = name(one.getAsJsonObject("widget"));
                CustomWidget widget = ShareCode.widgetOf(one.getAsJsonObject("widget"));
                String id = one.get("id").getAsString();
                if (!ids.add(id)) throw new IllegalArgumentException("It is in here twice");
                out.add(new CustomWidget(id, widget.lines(), widget.showIf(), widget.name()));
            } catch (RuntimeException wrong) {
                left.add("Widget" + name + ": " + why(wrong));
            }
        }
        return out;
    }

    private static List<Rule> rules(JsonObject root, List<String> left) {
        var out = new ArrayList<Rule>();
        if (!root.has("rules")) return out;
        JsonArray all = root.getAsJsonArray("rules");
        if (all.size() > CustomContent.MAX_RULES) throw new IllegalArgumentException("This pack holds too many rules");
        var names = new HashSet<String>();
        for (JsonElement element : all) {
            String name = "";
            try {
                JsonObject one = element.getAsJsonObject();
                name = name(one.getAsJsonObject("rule"));
                Rule rule = ShareCode.ruleOf(one.getAsJsonObject("rule"));
                if (!names.add(rule.name())) throw new IllegalArgumentException("It is in here twice");
                out.add(rule.withEnabled(!one.has("on") || one.get("on").getAsBoolean()));
            } catch (RuntimeException wrong) {
                left.add("Rule" + name + ": " + why(wrong));
            }
        }
        return out;
    }

    private static Map<String, List<Waypoint>> places(JsonObject root, List<String> left) {
        if (!root.has("places")) return Map.of();
        int[] odd = {0};
        var out = places(root.getAsJsonObject("places"), odd, false);
        if (odd[0] > 0) left.add(count(odd[0], "waypoint") + " that cannot be read");
        return out;
    }

    /**
     * @param odd counts what could not be read
     * @param own the player's own backup, which comes back as it was
     */
    static Map<String, List<Waypoint>> places(JsonObject all, int[] odd, boolean own) {
        var out = new LinkedHashMap<String, List<Waypoint>>();
        int total = 0;
        for (var island : all.entrySet()) {
            JsonArray list = island.getValue().getAsJsonArray();
            total += list.size();
            if (!own && total > MAX_PLACES) throw new IllegalArgumentException("This pack holds too many waypoints");
            if (!own && !ISLAND.matcher(island.getKey()).matches()) {
                odd[0] += list.size();
                continue;
            }
            var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            var points = new ArrayList<Waypoint>();
            for (JsonElement element : list) {
                try {
                    JsonObject o = element.getAsJsonObject();
                    String name = o.get("name").getAsString();
                    if (!own) name = UNSEEN.matcher(name).replaceAll(" ").replaceAll("§.?", "").strip();
                    var mark = o.has("mark") ? Waypoint.Mark.valueOf(o.get("mark").getAsString().toUpperCase(Locale.ROOT)) : Waypoint.Mark.FULL;
                    var point = new Waypoint(name, o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt(),
                            (int) Long.parseLong(o.get("color").getAsString(), 16), mark,
                            !o.has("hidden") || !o.get("hidden").getAsBoolean());
                    if (names.add(name) || own) points.add(point);
                    else odd[0]++;
                } catch (RuntimeException wrong) {
                    odd[0]++;
                }
            }
            if (!points.isEmpty()) out.put(island.getKey(), points);
        }
        return out;
    }

    private static String name(JsonObject one) {
        String name = one != null && one.has("name") ? UNSEEN.matcher(one.get("name").getAsString()).replaceAll(" ") : "";
        return name.isBlank() ? "" : " \"" + (name.length() > 40 ? name.substring(0, 40) : name) + "\"";
    }

    private static String why(RuntimeException wrong) {
        // Only our own words. What Java or Gson says means nothing to a player.
        return wrong.getClass() == IllegalArgumentException.class && wrong.getMessage() != null ? wrong.getMessage() : "It cannot be read";
    }

    static String count(int n, String what) {
        return n + " " + what + (n == 1 ? "" : "s");
    }
}
