package io.github.maltenn.skyblockultimate.features.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * The step-by-step guides, as data (docs/guides-menu.md). Written so that it can come from the data repository later: a
 * guide that does not read is left out, and a kind of goal this version does not know is ticked off by hand.
 */
final class GuideCatalog {
    static final int FORMAT = 1;
    /** What fits a card and a line of the list. */
    static final int TITLE = 24, LINE = 42, LINES = 3;
    /** The longest name a marker can have. */
    private static final int NAME = 32;

    /** What {@link Type#EVENT} knows, each from a line the game writes. */
    static final Set<String> EVENTS = Set.of("slayer_started", "slayer_boss", "slayer_done", "kuudra_down", "burrow",
            "burrow_chain", "creature");

    /** How a step is known to be done. */
    enum Type {
        /** Only the player knows. */
        HAND,
        /** The player is on the island {@code name}. */
        ISLAND,
        /** The NPC {@code name} said something. */
        NPC,
        /** A menu of the type {@code name} opened. */
        MENU,
        /** The player stood at the place of the step. */
        NEAR,
        /** SkyBlock level. */
        LEVEL,
        /** Level of the skill {@code name}. */
        SKILL,
        GARDEN_LEVEL,
        /** Fairy Souls found, as the game counts them where the player is. */
        SOULS,
        /** The sidebar names the area {@code name}: how a step ends that opens it. */
        AREA,
        /** The perk {@code name} of the mayor or minister is active. */
        PERK,
        /** Reputation with the player's faction on the Crimson Isle. */
        REPUTATION,
        /** One of {@link GuideCatalog#EVENTS} happened. */
        EVENT;

        /** Something that happens, while the others are so or not at any moment. */
        boolean moment() { return this == NPC || this == MENU || this == EVENT; }
    }

    record Goal(Type type, String name, int amount) {
        static final Goal BY_HAND = new Goal(Type.HAND, "", 0);
    }

    /**
     * @param kind null for the island as a whole, or with a spot
     * @param spot a place of our notes that the map does not have, else null
     */
    record Place(String island, Kind kind, String name, Point spot) {
        /** Somewhere to walk to, not just an island. */
        boolean exact() { return kind != null || spot != null; }
    }

    /** @param at null when it can be done anywhere */
    record Step(String id, String title, List<String> text, Place at, Goal done, String source) {}

    record Guide(String id, String title, String summary, String icon, String words, List<Step> steps) {
        /** The place of a step in the list, -1 for one that is not in this guide. */
        int index(String step) {
            for (int i = 0; i < steps.size(); i++) if (steps.get(i).id.equals(step)) return i;
            return -1;
        }
    }

    private static final class Loaded {
        private static final List<Guide> BUNDLED = load();
    }

    private GuideCatalog() {}

    static List<Guide> bundled() { return Loaded.BUNDLED; }

    private static List<Guide> load() {
        try (var stream = Objects.requireNonNull(GuideCatalog.class.getResourceAsStream("/data/world/guides.json"))) {
            return parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8), new ArrayList<>());
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read guides.json", e);
        }
    }

    /** @param wrong receives a line for each guide that was left out */
    static List<Guide> parse(String json, List<String> wrong) {
        var guides = new ArrayList<Guide>();
        JsonArray all;
        try {
            var root = JsonParser.parseString(json).getAsJsonObject();
            if (root.get("format").getAsInt() != FORMAT) throw new IllegalArgumentException("another format");
            all = root.getAsJsonArray("guides");
            Objects.requireNonNull(all, "guides");
        } catch (RuntimeException broken) {
            wrong.add("all: " + broken.getMessage());
            return List.of();
        }
        var ids = new HashSet<String>();
        for (JsonElement each : all) {
            try {
                var guide = guide(each.getAsJsonObject());
                if (!ids.add(guide.id)) throw new IllegalArgumentException("twice: " + guide.id);
                guides.add(guide);
            } catch (RuntimeException broken) {
                wrong.add(broken.getMessage());
            }
        }
        return List.copyOf(guides);
    }

    private static Guide guide(JsonObject from) {
        var steps = new ArrayList<Step>();
        var ids = new HashSet<String>();
        for (JsonElement each : from.getAsJsonArray("steps")) {
            var step = step(each.getAsJsonObject());
            if (!ids.add(step.id)) throw new IllegalArgumentException("Step twice: " + step.id);
            steps.add(step);
        }
        if (steps.isEmpty()) throw new IllegalArgumentException("A guide without steps");
        return new Guide(id(from), text(from, "title", TITLE), text(from, "summary", LINE), text(from, "icon", 64),
                text(from, "words", 200), List.copyOf(steps));
    }

    private static Step step(JsonObject from) {
        var lines = new ArrayList<String>();
        for (JsonElement line : from.getAsJsonArray("text")) lines.add(fits(line.getAsString(), LINE));
        if (lines.isEmpty() || lines.size() > LINES) throw new IllegalArgumentException("Lines of " + id(from));
        Place at = from.has("at") ? place(from.getAsJsonObject("at")) : null;
        Goal done = from.has("done") ? goal(from.getAsJsonObject("done")) : Goal.BY_HAND;
        if (done.type == Type.NEAR && (at == null || !at.exact())) throw new IllegalArgumentException("Near nothing: " + id(from));
        return new Step(id(from), text(from, "title", TITLE), List.copyOf(lines), at, done, text(from, "source", 100));
    }

    private static Place place(JsonObject from) {
        String island = text(from, "island", 40);
        if (from.has("spot")) {
            var spot = from.getAsJsonArray("spot");
            if (spot.size() != 3) throw new IllegalArgumentException("Spot " + spot);
            return new Place(island, null, text(from, "name", NAME),
                    new Point(spot.get(0).getAsInt(), spot.get(1).getAsInt(), spot.get(2).getAsInt(), "", false));
        }
        if (!from.has("kind")) return new Place(island, null, "", null);
        return new Place(island, Kind.valueOf(text(from, "kind", 10).toUpperCase(Locale.ROOT)), text(from, "name", NAME), null);
    }

    private static Goal goal(JsonObject from) {
        Type type;
        try {
            type = Type.valueOf(text(from, "type", 40).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException newer) {
            return Goal.BY_HAND;
        }
        return switch (type) {
            case HAND, NEAR -> new Goal(type, "", 0);
            case ISLAND, NPC, MENU, AREA, PERK -> new Goal(type, text(from, "name", 40), 0);
            case LEVEL, GARDEN_LEVEL, SOULS, REPUTATION -> new Goal(type, "", amount(from));
            case SKILL -> new Goal(type, text(from, "name", 40), amount(from));
            // An event of a later version cannot happen here.
            case EVENT -> EVENTS.contains(text(from, "name", 40)) ? new Goal(type, text(from, "name", 40), 0) : Goal.BY_HAND;
        };
    }

    private static int amount(JsonObject from) {
        int amount = from.get("amount").getAsInt();
        if (amount < 1) throw new IllegalArgumentException("Amount " + amount);
        return amount;
    }

    /** Ids are kept in the player's save. */
    private static String id(JsonObject from) {
        String id = text(from, "id", 30);
        if (!id.matches("[a-z][a-z0-9_]*")) throw new IllegalArgumentException("Id " + id);
        return id;
    }

    private static String text(JsonObject from, String key, int most) {
        if (!from.has(key)) throw new IllegalArgumentException("No " + key + " in " + from);
        return fits(from.get(key).getAsString(), most);
    }

    private static String fits(String text, int most) {
        if (text.isBlank() || text.length() > most) throw new IllegalArgumentException("Too long or empty: " + text);
        return text;
    }
}
