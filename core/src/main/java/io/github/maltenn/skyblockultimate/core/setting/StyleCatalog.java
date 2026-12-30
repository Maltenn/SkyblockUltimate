package io.github.maltenn.skyblockultimate.core.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the setup tour offers (docs/style-builder.md), read from {@code presets/style-builder.json}: the
 * parts of the look in order, and per part its controls. Every option is a few setting values, so a
 * choice in the tour is the same as setting them by hand.
 */
public final class StyleCatalog {
    private final List<Part> parts;

    private StyleCatalog(List<Part> parts) {
        this.parts = List.copyOf(parts);
    }

    /** One part of the look, such as the chat. */
    public record Part(String id, String name, List<Control> controls) {
        public Part {
            controls = List.copyOf(controls);
        }

        /** Every setting this part can change. */
        public Set<String> settings() {
            Set<String> ids = new LinkedHashSet<>();
            for (Control control : controls) {
                switch (control) {
                    case Choice choice -> choice.options().forEach(option -> ids.addAll(option.values().keySet()));
                    case Slider slider -> ids.add(slider.setting());
                    case Toggle toggle -> ids.add(toggle.setting());
                    case View view -> { }
                }
            }
            return ids;
        }
    }

    /** One control of a part. {@code only} is null, or when the control has any effect. */
    public sealed interface Control {
        String name();

        Only only();
    }

    /**
     * A pick between a few options.
     *
     * @param picture which sample is drawn on each option, or empty for plain words
     */
    public record Choice(String name, String picture, List<Option> options, Only only) implements Control {
        public Choice {
            options = List.copyOf(options);
        }
    }

    /** An option and the setting values it stands for. */
    public record Option(String name, Map<String, JsonElement> values) {
        public Option {
            values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        }
    }

    public record Slider(String name, String setting, long min, long max, long step, String unit, Only only)
            implements Control {
        /** The nearest value on the slider's steps to {@code fraction} of its way. */
        public long at(double fraction) {
            return Math.clamp(min + Math.round(Math.clamp(fraction, 0, 1) * (max - min) / step) * step, min, max);
        }

        /** As {@link #at(double)}, with one stop more: the look's {@code own} value, which may lie between two steps. */
        public long at(double fraction, long own) {
            double exact = min + Math.clamp(fraction, 0, 1) * (max - min);
            long stop = at(fraction);
            return stops(own) && Math.abs(own - exact) < Math.abs(stop - exact) ? own : stop;
        }

        /** The stop after {@code value}, or the one before it when {@code by} is negative; {@code own} is one of them. */
        public long next(long value, int by, long own) {
            long steps = by > 0 ? Math.floorDiv(value - min, step) + 1 : Math.ceilDiv(value - min, step) - 1;
            long stop = Math.clamp(min + steps * step, min, max);
            return stops(own) && (by > 0 ? own > value && own < stop : own < value && own > stop) ? own : stop;
        }

        /** What the slider says for a value: some sizes are kept as a factor and said in percent. */
        public long shown(Object value) {
            return value instanceof Long whole ? whole : value instanceof Double factor ? Math.round(factor * 100) : min;
        }

        /** The value of {@code setting} the slider stands for where it says {@code shown}. */
        public JsonElement value(Setting<?> setting, long shown) {
            return setting != null && setting.defaultValue() instanceof Double ? new com.google.gson.JsonPrimitive(shown / 100.0)
                    : new com.google.gson.JsonPrimitive(shown);
        }

        private boolean stops(long own) {
            return own >= min && own <= max;
        }
    }

    public record Toggle(String name, String setting, Only only) implements Control {
    }

    /** Switches what the sample shows; it changes no setting. */
    public record View(String name, List<String> options, Only only) implements Control {
        public View {
            options = List.copyOf(options);
        }
    }

    /**
     * A control works only while {@code setting} has one of these values.
     *
     * @param hide whether it is not there at all otherwise, for two that take turns in one place
     */
    public record Only(String setting, List<JsonElement> values, boolean hide) {
        public Only {
            values = List.copyOf(values);
        }

        public boolean met(SettingsStore settings, Map<String, Setting<?>> known) {
            return values.stream().anyMatch(value -> has(settings, known, setting, value));
        }
    }

    /** @throws IllegalArgumentException when the text is not such a file */
    public static StyleCatalog parse(String json) {
        try {
            List<Part> parts = new ArrayList<>();
            for (JsonElement element : JsonParser.parseString(json).getAsJsonObject().getAsJsonArray("parts")) {
                JsonObject part = element.getAsJsonObject();
                List<Control> controls = new ArrayList<>();
                part.getAsJsonArray("controls").forEach(control -> controls.add(control(control.getAsJsonObject())));
                parts.add(new Part(text(part, "id"), text(part, "name"), controls));
            }
            return new StyleCatalog(parts);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not a style catalogue: " + e.getMessage(), e);
        }
    }

    private static Control control(JsonObject json) {
        String name = text(json, "name");
        Only only = null;
        if (json.has("only")) {
            JsonObject when = json.getAsJsonObject("only");
            only = new Only(text(when, "setting"), when.getAsJsonArray("is").asList(),
                    when.has("hide") && when.get("hide").getAsBoolean());
        }
        if (json.has("options")) {
            List<Option> options = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray("options")) {
                JsonObject option = element.getAsJsonObject();
                options.add(new Option(text(option, "name"), option.getAsJsonObject("set").asMap()));
            }
            return new Choice(name, json.has("picture") ? text(json, "picture") : "", options, only);
        }
        if (json.has("view")) {
            JsonArray view = json.getAsJsonArray("view");
            return new View(name, view.asList().stream().map(JsonElement::getAsString).toList(), only);
        }
        String setting = text(json, "setting");
        return json.has("max") ? new Slider(name, setting, json.get("min").getAsLong(), json.get("max").getAsLong(),
                json.get("step").getAsLong(), json.has("unit") ? text(json, "unit") : "", only)
                : new Toggle(name, setting, only);
    }

    private static String text(JsonObject json, String key) {
        return json.get(key).getAsString();
    }

    public List<Part> parts() {
        return parts;
    }

    /** One line per setting or value the mod does not have; empty when the file is fine. */
    public List<String> check(Map<String, Setting<?>> known) {
        List<String> problems = new ArrayList<>();
        for (Part part : parts) {
            for (Control control : part.controls()) {
                String where = part.id() + ", " + control.name() + ": ";
                if (control.only() != null) {
                    control.only().values().forEach(value -> value(problems, known, where, control.only().setting(), value));
                }
                switch (control) {
                    case Choice choice -> choice.options().forEach(option -> option.values().forEach((id, value) ->
                            value(problems, known, where, id, value)));
                    case Slider slider -> {
                        value(problems, known, where, slider.setting(), slider.value(known.get(slider.setting()), slider.min()));
                        value(problems, known, where, slider.setting(), slider.value(known.get(slider.setting()), slider.max()));
                    }
                    case Toggle toggle -> value(problems, known, where, toggle.setting(),
                            new com.google.gson.JsonPrimitive(true));
                    case View view -> { }
                }
            }
        }
        return problems;
    }

    private static void value(List<String> problems, Map<String, Setting<?>> known, String where, String id,
            JsonElement value) {
        Setting<?> setting = known.get(id);
        if (setting == null) {
            problems.add(where + "unknown setting " + id);
        } else if (LookPreset.decode(setting, value).isEmpty()) {
            problems.add(where + value + " is not valid for " + id);
        }
    }

    /** Whether every value of the option is the player's own now (not only {@link #show}n). */
    public static boolean chosen(Option option, SettingsStore settings, Map<String, Setting<?>> known) {
        return option.values().entrySet().stream().allMatch(e -> has(settings, known, e.getKey(), e.getValue()));
    }

    private static boolean has(SettingsStore settings, Map<String, Setting<?>> known, String id, JsonElement value) {
        Setting<?> setting = known.get(id);
        return setting != null && Objects.equals(LookPreset.decode(setting, value).orElse(null), settings.own(setting));
    }

    /** Stores these values as the player's own. */
    public static void keep(Map<String, JsonElement> values, Settings settings, Map<String, Setting<?>> known) {
        values.forEach((id, value) -> with(known.get(id), value, new Change() {
            @Override
            public <T> void to(Setting<T> setting, T decoded) {
                settings.set(setting, decoded);
            }
        }));
    }

    /** Shows these values without storing them, until {@link #hide}. */
    public static void show(Map<String, JsonElement> values, SettingsStore settings, Map<String, Setting<?>> known) {
        values.forEach((id, value) -> with(known.get(id), value, new Change() {
            @Override
            public <T> void to(Setting<T> setting, T decoded) {
                settings.override(setting, decoded);
            }
        }));
    }

    /** Ends {@link #show} for these settings. */
    public static void hide(Set<String> ids, SettingsStore settings, Map<String, Setting<?>> known) {
        ids.stream().map(known::get).filter(Objects::nonNull).forEach(settings::clearOverride);
    }

    private interface Change {
        <T> void to(Setting<T> setting, T value);
    }

    private static <T> void with(Setting<T> setting, JsonElement value, Change change) {
        if (setting != null) {
            Optional<T> decoded = LookPreset.decode(setting, value);
            decoded.ifPresent(v -> change.to(setting, v));
        }
    }
}
