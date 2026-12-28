package io.github.maltenn.skyblockultimate.core.election;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Candidate;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Parse the active ballot only. mayor.election is the completed election. */
final class ElectionJson {
    private ElectionJson() {}

    static Snapshot parse(byte[] bytes) {
        var root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!root.get("success").getAsBoolean()) {
            throw new IllegalArgumentException("Unsuccessful election response");
        }
        Instant updated = Instant.ofEpochMilli(root.get("lastUpdated").getAsLong());
        Term term = Term.at(updated);
        JsonObject mayor = root.getAsJsonObject("mayor");
        Optional<Minister> minister = object(mayor, "minister")
                .map(m -> new Minister(name(m), perk(m.getAsJsonObject("perk"))));
        List<Candidate> candidates = new ArrayList<>();
        object(root, "current").filter(b -> term.open(updated) && b.has("candidates")
                && (!b.has("year") || b.get("year").getAsInt() == term.year())).ifPresent(ballot -> {
            for (var entry : ballot.getAsJsonArray("candidates")) {
                var c = entry.getAsJsonObject();
                candidates.add(new Candidate(name(c), text(c, "key"), perks(c),
                        c.has("votes") ? Math.max(0, c.get("votes").getAsLong()) : 0, ministerPerk(c)));
            }
        });
        return new Snapshot(name(mayor), text(mayor, "key"), perks(mayor), minister,
                term.year(), updated, candidates, term.open(updated));
    }

    /** Hypixel marks it with {@code "minister": true} among the candidate's perks. */
    private static Optional<Perk> ministerPerk(JsonObject candidate) {
        if (!candidate.has("perks")) return Optional.empty();
        for (var entry : candidate.getAsJsonArray("perks")) {
            var perk = entry.getAsJsonObject();
            if (perk.has("minister") && perk.get("minister").isJsonPrimitive() && perk.get("minister").getAsBoolean()) {
                return Optional.of(perk(perk));
            }
        }
        return Optional.empty();
    }

    private static Optional<JsonObject> object(JsonObject parent, String field) {
        return Optional.ofNullable(parent.get(field)).filter(e -> e.isJsonObject()).map(e -> e.getAsJsonObject());
    }

    private static String text(JsonObject obj, String field) {
        return obj.has(field) && !obj.get(field).isJsonNull() ? obj.get(field).getAsString() : "";
    }

    private static String name(JsonObject obj) {
        String name = text(obj, "name").strip();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Missing election name");
        }
        return name;
    }

    private static Perk perk(JsonObject obj) {
        return new Perk(name(obj), text(obj, "description"));
    }

    private static List<Perk> perks(JsonObject obj) {
        List<Perk> perks = new ArrayList<>();
        if (obj.has("perks")) {
            for (var entry : obj.getAsJsonArray("perks")) {
                perks.add(perk(entry.getAsJsonObject()));
            }
        }
        return perks;
    }
}
