package io.github.maltenn.skyblockultimate.core.custom;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * One widget or one rule as a code for another player, in the family of the HUD layout and key codes: a
 * prefix, then Base64 of zipped JSON. A code comes from a stranger, so reading one adds nothing, bounds
 * everything, and refuses what it does not know instead of leaving it out. A rule can only do what
 * {@link Rule} can: show text, play a sound, and hide or change the player's own view of a chat line.
 */
public final class ShareCode {
    public static final String WIDGET = "SBU-WIDGET1:";
    public static final String RULE = "SBU-RULE1:";
    /** The most text a code can hold, and the longest code. */
    static final int MAX_JSON = 64 * 1024;
    static final int MAX_CODE = 96 * 1024;
    private static final int MAX_WORDS = 300;
    private static final int MAX_SOUND = 200;
    private static final Pattern PREFIX = Pattern.compile("SBU-([A-Z]{1,12})([0-9]{0,4}):.*", Pattern.DOTALL);
    private static final Set<String> WIDGET_FIELDS = Set.of("name", "lines", "showIf");
    private static final Set<String> RULE_FIELDS = Set.of("name", "chatContains", "chatMatches", "trigger", "if", "title", "chat",
            "sound", "sound_choice", "cooldown", "hide", "replace", "bar", "toast",
            "heading", "icon", "seconds");
    /** Can turn text around, so it reads as something else. */
    private static final Pattern UNSEEN = Pattern.compile("[\\p{Cc}\\u202a-\\u202e\\u2066-\\u2069]");

    public sealed interface Read {
        record Widget(CustomWidget widget) implements Read {
        }

        record OneRule(Rule rule) implements Read {
        }

        /** @param why one short line for the player */
        record Failed(String why) implements Read {
        }
    }

    private ShareCode() {
    }

    public static String of(CustomWidget widget) {
        return pack(WIDGET, "widget", data(widget));
    }

    /** What a code says about a widget, for a code that holds more than one. */
    public static JsonObject data(CustomWidget widget) {
        JsonObject one = CustomContent.json(widget);
        one.remove("id");
        one.addProperty("name", widget.title());
        return one;
    }

    /**
     * What a code says about a rule, for a code that holds more than one.
     *
     * @throws IllegalArgumentException when nobody could add it, with the reason
     */
    public static JsonObject data(Rule rule) {
        JsonObject one = CustomContent.json(rule);
        one.remove("enabled");
        rule(one.deepCopy());
        return one;
    }

    /** Reads {@link #data(CustomWidget)} as strictly as a code. @throws RuntimeException when it is not right */
    public static CustomWidget widgetOf(JsonObject one) {
        if (!WIDGET_FIELDS.containsAll(one.keySet())) throw new IllegalArgumentException(NEWER);
        return widget(clean(one));
    }

    /** Reads {@link #data(Rule)} as strictly as a code. @throws RuntimeException when it is not right */
    public static Rule ruleOf(JsonObject one) {
        if (!RULE_FIELDS.containsAll(one.keySet())) throw new IllegalArgumentException(NEWER);
        return rule(clean(one));
    }

    /** @throws IllegalArgumentException when nobody could add it, with the reason */
    public static String of(Rule rule) {
        JsonObject one = CustomContent.json(rule);
        one.remove("enabled");
        String code = pack(RULE, "rule", one);
        if (read(code) instanceof Read.Failed failed) throw new IllegalArgumentException(failed.why());
        return code;
    }

    private static String pack(String prefix, String kind, JsonObject one) {
        JsonObject root = new JsonObject();
        root.addProperty("format", 1);
        root.add(kind, one);
        return CodeText.pack(prefix, root);
    }

    /** What the text holds. Never throws, and changes nothing. */
    public static Read read(String text) {
        try {
            if (text == null || text.isBlank()) return new Read.Failed("Copy a code first");
            if (text.length() > MAX_CODE) return new Read.Failed("This is too long for a code");
            return decode(CodeText.bare(text));
        } catch (NumberFormatException wrong) {
            return new Read.Failed(DAMAGED);
        } catch (IllegalArgumentException wrong) {
            return new Read.Failed(wrong.getMessage() == null ? DAMAGED : wrong.getMessage());
        } catch (RuntimeException | StackOverflowError wrong) {
            return new Read.Failed(DAMAGED);
        }
    }

    private static final String DAMAGED = CodeText.DAMAGED;
    private static final String NEWER = CodeText.NEWER;

    private static Read decode(String code) {
        var prefix = PREFIX.matcher(code);
        if (!prefix.matches()) return new Read.Failed("This is no widget or rule code");
        boolean widget = prefix.group(1).equals("WIDGET");
        if (!widget && !prefix.group(1).equals("RULE")) {
            return new Read.Failed(switch (prefix.group(1)) {
                case "HUD" -> "This is a HUD layout. Import it in /sbu hud";
                case "KEYS" -> "This is a key code. Use /sbu key import";
                case "WP" -> "These are waypoints. Use /sbu waypoint import";
                case "PACK" -> "This is a whole pack. Use /sbu pack";
                default -> "This is another kind of code";
            });
        }
        if (!prefix.group(2).equals("1")) return new Read.Failed(NEWER);
        JsonObject root = CodeText.unpack(code.substring(code.indexOf(':') + 1), MAX_JSON);
        JsonElement format = root.get("format");
        if (format == null) return new Read.Failed(DAMAGED);
        if (!format.toString().equals("1")) return new Read.Failed(NEWER);
        JsonObject one = root.getAsJsonObject(widget ? "widget" : "rule");
        if (one == null) return new Read.Failed(DAMAGED);
        // A part this version does not know may be the one that matters.
        if (!(widget ? WIDGET_FIELDS : RULE_FIELDS).containsAll(one.keySet())) return new Read.Failed(NEWER);
        one = clean(one);
        return widget ? new Read.Widget(widget(one)) : new Read.OneRule(rule(one));
    }

    /** The texts without what nobody sees. A name holds no colors either. */
    private static JsonObject clean(JsonObject one) {
        JsonObject out = new JsonObject();
        for (String field : one.keySet()) {
            JsonElement value = one.get(field);
            if (field.equals("lines")) {
                var lines = new com.google.gson.JsonArray();
                value.getAsJsonArray().forEach(line -> lines.add(seen(line.getAsString())));
                value = lines;
            } else if (Set.of("name", "title", "chat", "replace", "bar", "toast", "heading").contains(field) && !value.isJsonNull()) {
                String text = seen(value.getAsString());
                value = new com.google.gson.JsonPrimitive(field.equals("name") ? text.replaceAll("§.?", "").strip() : text);
            }
            out.add(field, value);
        }
        return out;
    }

    private static String seen(String text) {
        return UNSEEN.matcher(text).replaceAll(" ");
    }

    private static CustomWidget widget(JsonObject one) {
        String name = one.has("name") ? one.get("name").getAsString() : "";
        one.addProperty("name", name.isBlank() ? "Widget" : name);
        // Whoever adds it gives it an id of its own.
        one.addProperty("id", "shared");
        return CustomContent.widgetFrom(one);
    }

    private static Rule rule(JsonObject one) {
        if (!one.has("name") || one.get("name").getAsString().isBlank()) one.addProperty("name", "Rule");
        long starts = one.keySet().stream().filter(Set.of("chatContains", "chatMatches", "trigger")::contains).count();
        if (starts != 1) throw new IllegalArgumentException(DAMAGED);
        for (String field : List.of("sound", "sound_choice")) {
            if (!one.has(field)) continue;
            String sound = one.get(field).getAsString();
            if (sound.length() > MAX_SOUND || SoundChoice.parse(sound).isEmpty()) throw new IllegalArgumentException("Its sound is not known here");
        }
        Optional<String> cue = Optional.ofNullable(one.get("sound")).map(s -> s.getAsString().toUpperCase(Locale.ROOT));
        if (cue.isPresent() && java.util.Arrays.stream(io.github.maltenn.skyblockultimate.api.alert.Alerts.Sound.values())
                .noneMatch(s -> s.name().equals(cue.get()))) {
            throw new IllegalArgumentException("Its sound is not known here");
        }
        if (one.has("chatContains") && one.get("chatContains").getAsString().length() > MAX_WORDS) {
            throw new IllegalArgumentException("Its chat text is too long");
        }
        Rule rule = CustomContent.ruleFrom(one);
        if (rule.when().chatMatches().filter(p -> !ForeignPattern.isSafe(p)).isPresent()) {
            throw new IllegalArgumentException("Its pattern could freeze the game");
        }
        return rule;
    }
}
