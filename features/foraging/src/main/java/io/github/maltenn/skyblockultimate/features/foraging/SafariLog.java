package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The last visits, newest first, and what {@code /sbu safari} says about them. */
final class SafariLog {
    static final int KEPT = 30;
    private static final int LISTED = 5;
    private static final int MISSES_LISTED = 6;
    private static final int PLAYERS_LISTED = 4;

    private final List<SafariVisit> visits = new ArrayList<>();

    static SafariLog decode(String text) {
        var log = new SafariLog();
        text.lines().map(SafariVisit::decode).flatMap(Optional::stream).limit(KEPT).forEach(log.visits::add);
        return log;
    }

    String encode() {
        return String.join("\n", visits.stream().map(SafariVisit::encode).toList());
    }

    void add(SafariVisit visit) {
        visits.addFirst(visit);
        if (visits.size() > KEPT) visits.removeLast();
    }

    List<SafariVisit> visits() {
        return List.copyOf(visits);
    }

    /** "21 kinds (12 yours) in 12m 4s, shards worth 340k". */
    static String result(SafariVisit visit) {
        int kinds = visit.kinds().size();
        return kinds + (kinds == 1 ? " kind" : " kinds")
                + (visit.shared().isEmpty() ? "" : " (" + visit.own().size() + " yours)") + " in " + visit.time()
                + (visit.coins() < 0 ? "" : ", shards worth " + WoodCard.number(visit.coins()));
    }

    String text(long total, long now) {
        if (visits.isEmpty()) return "No Safari visit yet. Each one with a catch is kept here";
        var lines = new ArrayList<String>();
        long average = Math.round(visits.stream().mapToInt(v -> v.kinds().size()).average().orElse(0));
        lines.add("Safari visits: " + Math.max(total, visits.size()) + " · about " + average
                + (average == 1 ? " kind" : " kinds") + " each");
        for (var visit : visits.stream().limit(LISTED).toList()) lines.add(ago(now - visit.end()) + ": " + result(visit));
        for (var player : visits.getFirst().players().stream().limit(PLAYERS_LISTED).toList()) {
            lines.add(player.getKey() + " caught " + String.join(", ", player.getValue().stream().limit(MISSES_LISTED).toList())
                    + (player.getValue().size() > MISSES_LISTED ? " and " + (player.getValue().size() - MISSES_LISTED) + " more" : ""));
        }
        var never = never();
        if (visits.size() > 1 && !never.isEmpty()) {
            lines.add("Not caught in the last " + visits.size() + " visits: "
                    + String.join(", ", never.stream().limit(MISSES_LISTED).toList())
                    + (never.size() > MISSES_LISTED ? " and " + (never.size() - MISSES_LISTED) + " more" : ""));
        }
        return String.join("\n", lines);
    }

    /** Kinds nobody caught in the visits kept here, rarest first. */
    private List<String> never() {
        var missing = new ArrayList<SafariCritter>();
        for (var biome : Biome.values()) missing.addAll(SafariCritter.of(biome));
        for (var visit : visits) {
            for (String name : visit.kinds()) SafariCritter.of(name).ifPresent(missing::remove);
        }
        missing.sort(java.util.Comparator.comparing(SafariCritter::rarity).reversed().thenComparing(SafariCritter::name));
        return missing.stream().map(SafariCritter::name).toList();
    }

    private static String ago(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        if (minutes < 1) return "Just now";
        if (minutes < 60) return minutes + "m ago";
        return minutes < 48 * 60 ? minutes / 60 + "h ago" : minutes / (24 * 60) + "d ago";
    }
}
