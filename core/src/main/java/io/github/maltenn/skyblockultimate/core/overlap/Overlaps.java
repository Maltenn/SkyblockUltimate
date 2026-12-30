package io.github.maltenn.skyblockultimate.core.overlap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What other mods do that we do as well ({@code overlaps.tsv}), and which of it is switched on over there.
 * Reads their settings files, never writes them, and what stands in them goes nowhere.
 */
public final class Overlaps {
    private static final long LONGEST = 16L << 20;
    private static final String SBO_OFF = "sbo:disabledSubs";

    /**
     * @param theirs their switches, as the table explains
     * @param name what they call it
     * @param card what they do is our card with the feature's id, which can be off the screen while the feature is on
     * @param part ours does clearly more than theirs
     */
    public record Row(OtherMod mod, String feature, String theirs, String name, boolean card, boolean part) {}

    /**
     * What was found.
     *
     * @param mods the ones that are installed, whether or not their settings could be read
     * @param states per mod and feature of ours, whether theirs is on; without an entry nobody knows
     */
    public record Found(List<OtherMod> mods, Map<OtherMod, Map<String, Boolean>> states) {
        public static final Found NONE = new Found(List.of(), Map.of());

        /** Empty when it is not known. A mod that is not installed does nothing. */
        Optional<Boolean> does(OtherMod mod, String feature) {
            return mods.contains(mod) ? Optional.ofNullable(states.getOrDefault(mod, Map.of()).get(feature)) : Optional.of(false);
        }
    }

    private Overlaps() {
    }

    private static final class Table {
        static final List<Row> ROWS = load();

        private static List<Row> load() {
            var rows = new ArrayList<Row>();
            try (var in = Overlaps.class.getResourceAsStream("/skyblockultimate/overlaps.tsv");
                    var lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                for (String line; (line = lines.readLine()) != null;) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    String[] cells = line.split("\t", -1);
                    if (cells.length != 4) throw new IllegalStateException("overlaps.tsv: " + line);
                    String[] ours = cells[1].split("#");
                    var marks = List.of(ours).subList(1, ours.length);
                    if (!List.of("card", "part").containsAll(marks)) throw new IllegalStateException("overlaps.tsv: " + line);
                    rows.add(new Row(OtherMod.of(cells[0]).orElseThrow(), ours[0], cells[2], cells[3],
                            marks.contains("card"), marks.contains("part")));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return List.copyOf(rows);
        }
    }

    public static List<Row> table() {
        return Table.ROWS;
    }

    /** Reads from the disk: not for the client thread, except when the player asks. */
    public static Found read(Path config, Predicate<String> installed) {
        var mods = new ArrayList<OtherMod>();
        var states = new EnumMap<OtherMod, Map<String, Boolean>>(OtherMod.class);
        for (OtherMod mod : OtherMod.values()) {
            if (!installed.test(mod.id)) continue;
            mods.add(mod);
            settings(config.resolve(mod.file)).ifPresent(json -> {
                var found = new HashMap<String, Boolean>();
                for (Row row : table()) {
                    if (row.mod() == mod) on(json, row.theirs()).ifPresent(on -> found.put(row.feature(), on));
                }
                states.put(mod, Map.copyOf(found));
            });
        }
        return new Found(List.copyOf(mods), states);
    }

    private static Optional<JsonObject> settings(Path file) {
        try {
            if (!Files.isRegularFile(file) || Files.size(file) > LONGEST) return Optional.empty();
            // JsonParser reads leniently, so SBO's comments are fine.
            try (var in = Files.newBufferedReader(file)) {
                return JsonParser.parseReader(in) instanceof JsonObject json ? Optional.of(json) : Optional.empty();
            }
        } catch (IOException | RuntimeException | StackOverflowError unreadable) {
            return Optional.empty();
        }
    }

    /** Whether what the switches say is on. Empty when one is missing that would decide it. */
    static Optional<Boolean> on(JsonObject settings, String switches) {
        boolean unknown = false;
        for (String any : switches.split("\\|")) {
            boolean off = false, missing = false;
            for (String each : any.split("\\+")) {
                Optional<Boolean> state = one(settings, each);
                missing |= state.isEmpty();
                off |= state.isPresent() && !state.get();
            }
            if (!off && !missing) return Optional.of(true);
            unknown |= !off;
        }
        return unknown ? Optional.empty() : Optional.of(false);
    }

    private static Optional<Boolean> one(JsonObject settings, String path) {
        JsonElement at = settings;
        for (String step : path.split("\\.")) {
            String name = step;
            int group = step.indexOf('[');
            if (group > 0) name = step.substring(0, group);
            if (!(at instanceof JsonObject here) || !here.has(name)) return Optional.empty();
            at = here.get(name);
            if (group > 0 && at instanceof JsonObject category && category.get(SBO_OFF) instanceof JsonArray off
                    && off.asList().stream().anyMatch(e -> e.isJsonPrimitive()
                            && e.getAsString().equals(step.substring(group + 1, step.length() - 1)))) {
                return Optional.of(false);
            }
        }
        if (at == null || !at.isJsonPrimitive()) return Optional.empty();
        var value = at.getAsJsonPrimitive();
        if (value.isBoolean()) return Optional.of(value.getAsBoolean());
        // A choice with an Off among its options.
        return value.isString() ? Optional.of(!value.getAsString().equalsIgnoreCase("off")) : Optional.empty();
    }
}
