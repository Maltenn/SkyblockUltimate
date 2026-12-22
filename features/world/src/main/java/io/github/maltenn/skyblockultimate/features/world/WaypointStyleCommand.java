package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.WaypointStyle.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Plans edits without writing settings or chat. */
public final class WaypointStyleCommand {
    private static final String USAGE = "Use /sbu waypoint style [all|personal|route|race|diana|shared|helpers] [key value|reset]";

    private WaypointStyleCommand() {}

    public record Change<T>(Setting<T> setting, T value) {}
    public record Result(String message, List<Change<?>> changes) {}

    private static Result reply(String message) {
        return new Result(message, List.of());
    }

    public static Result run(Settings settings, String args) {
        if (args.isBlank()) return listing(settings);
        String[] parts = args.strip().split("\\s+");
        String scope = parts[0];
        boolean all = scope.equals("all");
        var override = OVERRIDES.get(scope);
        if (!all && override == null) return reply(USAGE);
        if (parts.length == 1 && !all) {
            String text = settings.get(override);
            String description = LookText.describe(LookText.apply(global(settings), text));
            return reply(scope + ": " + (description.isEmpty() ? "normal look" : description) + ignored(text));
        }
        if (parts.length == 2 && parts[1].equals("reset")) {
            List<Change<?>> changes = new ArrayList<>();
            if (all) {
                for (var setting : GLOBAL) changes.add(new Change<>(setting, null));
                changes.add(new Change<>(ENABLED, null));
            } else {
                changes.add(new Change<>(override, null));
            }
            return new Result(scope + ": reset", List.copyOf(changes));
        }
        if (parts.length != 3) return reply(USAGE);
        String key = parts[1];
        var setting = LookText.find(key);
        if (setting == null) {
            StringJoiner keys = new StringJoiner(", ");
            for (var item : GLOBAL) keys.add(LookText.key(item));
            return reply("Unknown key '" + key + "'. Keys: " + keys);
        }
        Object value;
        try {
            value = LookText.parse(setting, parts[2]);
        } catch (IllegalArgumentException bad) {
            return reply(key + "=" + parts[2] + ": " + bad.getMessage());
        }
        Change<?> change;
        if (all) {
            change = typed(setting, value);
        } else {
            String next = LookText.set(settings.get(override), key, value.toString());
            if (next.length() > LookText.LIMIT) return reply(scope + ": override exceeds 200 characters");
            change = new Change<>(override, next);
        }
        return new Result(scope + ": " + key + "=" + value, List.of(change));
    }

    private static <T> Change<T> typed(Setting<T> setting, Object value) {
        return new Change<>(setting, setting.valueType().cast(value));
    }

    private static Result listing(Settings settings) {
        List<String> lines = new ArrayList<>();
        String global = LookText.describe(global(settings));
        if (!global.isEmpty()) lines.add("all: " + global);
        for (String category : MarkerLook.CATEGORIES) {
            String text = settings.get(OVERRIDES.get(category));
            if (text.isBlank()) continue;
            String overrides = LookText.canonical(text);
            lines.add(category + ": " + (overrides.isEmpty() ? "no overrides" : overrides) + ignored(text));
        }
        if (lines.isEmpty()) lines.add("Waypoints use the normal look.");
        if (!settings.get(ENABLED)) lines.add("Waypoint style is off (world.waypoint_style).");
        return reply(String.join("\n", lines));
    }

    private static String ignored(String text) {
        var problems = LookText.problems(text);
        return problems.isEmpty() ? "" : " (ignored: " + String.join(", ", problems) + ")";
    }
}
