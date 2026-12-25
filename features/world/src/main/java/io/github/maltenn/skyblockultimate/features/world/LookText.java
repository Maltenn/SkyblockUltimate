package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.WaypointStyle.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

/** The typed global settings also define the override grammar, bounds and display order. */
final class LookText {
    static final int LIMIT = 200;

    private LookText() {}

    static String key(Setting<?> setting) {
        return setting.id().value().substring(PREFIX.length());
    }

    static Setting<?> find(String key) {
        for (var setting : GLOBAL) if (key(setting).equals(key)) return setting;
        return null;
    }

    static Object parse(Setting<?> setting, String raw) {
        try {
            return switch (setting.kind()) {
                case WHOLE_NUMBER -> Math.clamp(Long.parseLong(raw), (long) setting.min(), (long) setting.max());
                case NUMBER -> {
                    double value = Double.parseDouble(raw);
                    if (!Double.isFinite(value)) throw new NumberFormatException();
                    yield Math.clamp(value, setting.min(), setting.max());
                }
                case CHOICE -> {
                    String value = raw.toLowerCase(Locale.ROOT);
                    if (!setting.choices().contains(value)) {
                        throw new IllegalArgumentException("it can be " + String.join(", ", setting.choices()));
                    }
                    yield value;
                }
                default -> throw new IllegalArgumentException("no such setting");
            };
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("it needs a number");
        }
    }

    private static Map<Setting<?>, Object> read(String text, List<String> errors) {
        Map<Setting<?>, Object> values = new HashMap<>();
        if (text.length() > LIMIT) {
            int end = LIMIT;
            while (end > 0 && text.charAt(end) != ';' && !Character.isWhitespace(text.charAt(end))) end--;
            text = text.substring(0, end);
            errors.add("text beyond 200 characters");
        }
        for (String token : text.split("[;\\s]+")) {
            if (token.isEmpty()) continue;
            int split = token.indexOf('=');
            var setting = split < 0 ? null : find(token.substring(0, split));
            if (setting == null) {
                errors.add(token + " (no such setting)");
                continue;
            }
            try {
                values.put(setting, parse(setting, token.substring(split + 1)));
            } catch (IllegalArgumentException bad) {
                errors.add(token + " (" + bad.getMessage() + ")");
            }
        }
        return values;
    }

    static List<String> problems(String text) {
        List<String> errors = new ArrayList<>();
        read(text, errors);
        return errors;
    }

    private static Map<Setting<?>, Object> values(MarkerLook look) {
        Map<Setting<?>, Object> values = new HashMap<>();
        values.put(OPACITY, (long) look.opacity());
        values.put(FADE_NEAR, (long) look.fadeNear());
        values.put(FADE_FAR, (long) look.fadeFar());
        values.put(MAX_DISTANCE, (long) look.maxDistance());
        values.put(BEAM, look.beam() ? "keep" : "off");
        values.put(BEAM_HEIGHT, (long) look.beamHeight());
        values.put(BEAM_HIDE_NEAR, (long) look.beamHideNear());
        values.put(BOX, look.box());
        values.put(LABELS, look.labels() ? "keep" : "off");
        values.put(DISTANCE_TEXT, look.distanceText());
        values.put(LABEL_SIZE, look.labelSize());
        values.put(LABEL_FAR, (long) look.labelFar());
        values.put(LABEL_HIDE_NEAR, (long) look.labelHideNear());
        values.put(THROUGH_WALLS, look.throughWalls());
        values.put(LABEL_OPACITY, (long) look.labelOpacity());
        values.put(LABEL_SHADOW, look.labelShadow() ? "on" : "off");
        values.put(LINE_WIDTH, look.lineWidth());
        return values;
    }

    static MarkerLook apply(MarkerLook base, String text) {
        if (text.isBlank()) return base;
        var merged = values(base);
        merged.putAll(read(text, new ArrayList<>()));
        return new MarkerLook(
                ((Long) merged.get(OPACITY)).intValue(),
                ((Long) merged.get(FADE_NEAR)).intValue(),
                ((Long) merged.get(FADE_FAR)).intValue(),
                ((Long) merged.get(MAX_DISTANCE)).intValue(),
                merged.get(BEAM).equals("keep"),
                ((Long) merged.get(BEAM_HEIGHT)).intValue(),
                ((Long) merged.get(BEAM_HIDE_NEAR)).intValue(),
                (String) merged.get(BOX),
                merged.get(LABELS).equals("keep"),
                (String) merged.get(DISTANCE_TEXT),
                (double) merged.get(LABEL_SIZE),
                ((Long) merged.get(LABEL_FAR)).intValue(),
                ((Long) merged.get(LABEL_HIDE_NEAR)).intValue(),
                (String) merged.get(THROUGH_WALLS),
                ((Long) merged.get(LABEL_OPACITY)).intValue(),
                merged.get(LABEL_SHADOW).equals("on"),
                (double) merged.get(LINE_WIDTH));
    }

    static String set(String text, String key, String value) {
        var values = read(text, new ArrayList<>());
        var setting = find(key);
        if (setting != null) values.put(setting, parse(setting, value));
        return format(values);
    }

    static String canonical(String text) {
        return format(read(text, new ArrayList<>()));
    }

    static String remove(String text, String key) {
        var values = read(text, new ArrayList<>());
        values.remove(find(key));
        return format(values);
    }

    static String describe(MarkerLook look) {
        var values = values(look);
        values.entrySet().removeIf(entry -> entry.getKey().defaultValue().equals(entry.getValue()));
        return format(values);
    }

    private static String format(Map<Setting<?>, Object> values) {
        StringJoiner out = new StringJoiner(" ");
        for (var setting : GLOBAL) {
            if (values.containsKey(setting)) out.add(key(setting) + "=" + values.get(setting));
        }
        return out.toString();
    }
}
