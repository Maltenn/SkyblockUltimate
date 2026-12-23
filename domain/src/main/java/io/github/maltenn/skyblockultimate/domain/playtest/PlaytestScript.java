package io.github.maltenn.skyblockultimate.domain.playtest;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The guided playtest route ({@code /sbu playtest}, docs/guides/playtest.md): areas of the game,
 * each a list of steps that say where to go, what to do and what to judge out loud. The route is
 * data ({@code skyblockultimate/playtest.json}); {@code features} names the docs/parity.md rows a
 * step checks, so the report can tie spoken feedback to features.
 *
 * <p>Guidance only: the player walks there and does it. The mod never moves, clicks or sends
 * anything for the player (Hypixel rules).
 */
public final class PlaytestScript {
    /** Where the built-in route lives on the classpath. */
    public static final String RESOURCE = "/skyblockultimate/playtest.json";
    /** Longest line a step may show; the HUD card and chat stay readable. */
    public static final int MAX_LINE = 60;

    /**
     * One thing to try. {@code judge} lines say what to verify against the game; {@code features}
     * are docs/parity.md rows; {@code enable} are feature ids the playtest switches on for the run
     * (the player's own settings come back afterwards). {@code optional} steps depend on the
     * profile or on timing (an event, a mayor).
     */
    public record Step(String id, String area, String title, String where, List<String> todo,
                       List<String> judge, List<String> features, List<String> enable, boolean optional) {
        public Step {
            todo = List.copyOf(todo);
            judge = List.copyOf(judge);
            features = List.copyOf(features);
            enable = List.copyOf(enable);
        }
    }

    /**
     * A part of the game, done in one go. {@code minutes} is a rough time for all its steps. An {@code extra}
     * area repeats what others hold in another order (the quick run), so the whole route leaves it out.
     */
    public record Area(String id, String name, String where, int minutes, boolean extra, List<Step> steps) {
        public Area {
            steps = List.copyOf(steps);
        }

        public int requiredMinutes() {
            long required = steps.stream().filter(s -> !s.optional()).count();
            return steps.isEmpty() ? 0 : (int) Math.round(minutes * (double) required / steps.size());
        }
    }

    private final List<Area> areas;

    private PlaytestScript(List<Area> areas) {
        this.areas = List.copyOf(areas);
    }

    public List<Area> areas() {
        return areas;
    }

    public Optional<Area> area(String id) {
        return areas.stream().filter(a -> a.id().equalsIgnoreCase(id)).findFirst();
    }

    /** Every step there is. */
    public List<Step> steps() {
        return areas.stream().flatMap(a -> a.steps().stream()).toList();
    }

    /** The steps of the whole route, in order, without extra areas. */
    public List<Step> route() {
        return areas.stream().filter(a -> !a.extra()).flatMap(a -> a.steps().stream()).toList();
    }

    /** Rough time for the whole route. */
    public int minutes() {
        return areas.stream().filter(a -> !a.extra()).mapToInt(Area::minutes).sum();
    }

    /** The route built into the mod. */
    public static PlaytestScript builtIn() {
        try (InputStream in = PlaytestScript.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing " + RESOURCE);
            }
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Reads a route; throws {@link IllegalArgumentException} naming the first mistake. */
    public static PlaytestScript parse(Reader json) {
        Json root;
        try {
            root = new Gson().fromJson(json, Json.class);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("Playtest route is not valid JSON: " + e.getMessage(), e);
        }
        if (root == null || root.areas == null || root.areas.isEmpty()) {
            throw new IllegalArgumentException("Playtest route has no areas");
        }
        Set<String> ids = new HashSet<>();
        List<Area> areas = new ArrayList<>();
        for (JsonArea a : root.areas) {
            String areaId = required(a.id, "area id");
            if (!ids.add(areaId)) {
                throw new IllegalArgumentException("Duplicate id " + areaId);
            }
            List<Step> steps = new ArrayList<>();
            for (JsonStep s : Objects.requireNonNullElse(a.steps, List.<JsonStep>of())) {
                String id = areaId + "." + required(s.id, "step id in " + areaId);
                if (!ids.add(id)) {
                    throw new IllegalArgumentException("Duplicate id " + id);
                }
                List<String> todo = lines(s.todo, id);
                if (todo.isEmpty()) {
                    throw new IllegalArgumentException(id + " says nothing to do");
                }
                steps.add(new Step(id, areaId, line(required(s.title, id + " title"), id),
                        line(Objects.requireNonNullElse(s.where, a.where), id), todo, lines(s.judge, id),
                        Objects.requireNonNullElse(s.features, List.of()),
                        Objects.requireNonNullElse(s.enable, List.of()), s.optional));
            }
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("Area " + areaId + " has no steps");
            }
            areas.add(new Area(areaId, required(a.name, areaId + " name"), required(a.where, areaId + " where"),
                    Math.max(1, a.minutes), a.extra, steps));
        }
        return new PlaytestScript(areas);
    }

    private static String required(String value, String what) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Playtest route is missing " + what);
        }
        return value.strip();
    }

    private static List<String> lines(List<String> values, String id) {
        List<String> out = new ArrayList<>();
        for (String value : Objects.requireNonNullElse(values, List.<String>of())) {
            out.add(line(required(value, "a line in " + id), id));
        }
        return out;
    }

    private static String line(String value, String id) {
        if (value.length() > MAX_LINE) {
            throw new IllegalArgumentException(id + ": line longer than " + MAX_LINE + ": " + value);
        }
        return value;
    }

    // Gson targets: fields filled by reflection.
    @SuppressWarnings("unused")
    private static final class Json {
        int version;
        List<JsonArea> areas;
    }

    @SuppressWarnings("unused")
    private static final class JsonArea {
        String id;
        String name;
        String where;
        int minutes;
        boolean extra;
        List<JsonStep> steps;
    }

    @SuppressWarnings("unused")
    private static final class JsonStep {
        String id;
        String title;
        String where;
        List<String> todo;
        List<String> judge;
        List<String> features;
        List<String> enable;
        boolean optional;
    }
}
