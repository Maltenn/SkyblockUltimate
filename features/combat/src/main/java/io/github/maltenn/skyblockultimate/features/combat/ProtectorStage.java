package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import io.github.maltenn.skyblockultimate.api.world.Vec3;

final class ProtectorStage {
    record Change(String oldPhase, String phase, Long oldStage, Long stage, boolean spotChanged) {}

    // UNVERIFIED wiki order. Awakening is already imminent in BossClock.
    private static final Map<String, Integer> WORDS = Map.of(
            "Resting", 0, "Dormant", 1, "Agitated", 2, "Disturbed", 3, "Awakening", 4);

    private Long stage;
    private String phase = "resting";
    private ProtectorSpots.Spot spot;
    private Instant since = Instant.EPOCH;

    Long stage() { return stage; }
    String phase() { return phase; }
    Optional<ProtectorSpots.Spot> spot() { return Optional.ofNullable(spot); }
    Instant since() { return since; }
    boolean active() { return phase.equals("imminent") || phase.equals("alive"); }

    private Change set(String next, Long number, ProtectorSpots.Spot location, Instant now) {
        boolean moved = !Objects.equals(location, spot);
        if (!moved && phase.equals(next) && Objects.equals(stage, number)) return null;
        var change = new Change(phase, next, stage, number, moved);
        stage = number;
        phase = next;
        spot = location;
        since = now;
        return change;
    }

    private Change numbered(long n, ProtectorSpots.Spot location, Instant now) {
        return set(n == 0 ? "resting" : n == 5 ? "imminent" : "stage", n, n == 0 ? null : location, now);
    }

    Change head(ProtectorSpots.Sighting head, Instant now) {
        return numbered(head.stage(), head.spot(), now);
    }

    Change tab(String word, Instant now) {
        return switch (word) {
            case "Summoned", "Alive" -> risen(now);
            case "Imminent" -> rising(now);
            case "Awakening" -> set("imminent", WORDS.get(word).longValue(), spot, now);
            case "1", "2", "3", "4", "5" -> numbered(Long.parseLong(word), spot, now);
            default -> WORDS.containsKey(word) ? numbered(WORDS.get(word), spot, now) : null;
        };
    }

    Change tremor(Instant now) {
        return stage == null || stage >= 4 ? null : numbered(stage + 1, spot, now);
    }

    Change rising(Instant now) { return numbered(5, spot, now); }
    Change risen(Instant now) { return set("alive", 5L, spot, now); }

    Change body(Vec3 p, Instant now) {
        return set("alive", 5L, spot == null ? ProtectorSpots.nearest(p).orElse(null) : spot, now);
    }

    Change down(Instant now) { return set("down", stage, spot, now); }

    Change tick(Instant now) {
        return phase.equals("down") && !now.isBefore(since.plusSeconds(15)) ? numbered(0, null, now) : null;
    }

    void clearSpot() { spot = null; }
}
