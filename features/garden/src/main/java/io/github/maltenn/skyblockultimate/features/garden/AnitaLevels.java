package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.Anita;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/** What Anita's Extra Farming Fortune still costs up to its last level. Her menu shows only the next one. */
final class AnitaLevels {
    private record Level(long gold, long tickets) {}
    record Rest(int level, int last, long gold, long tickets) {}

    private static final List<Level> LEVELS = load();

    private AnitaLevels() {}

    private static List<Level> load() {
        try (var in = AnitaLevels.class.getResourceAsStream("/data/garden/anita_fortune.csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(row -> !row.startsWith("#") && !row.startsWith("level,")).map(row -> row.split(","))
                    .map(part -> new Level(Long.parseLong(part[1]), Long.parseLong(part[2]))).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Empty at the last level, and when her price for the next one is not the one in the table. */
    static Optional<Rest> rest(Anita offer) {
        if (offer == null || offer.gain() <= 0) return Optional.empty();
        long level = Math.round(offer.current() / offer.gain());
        if (level < 0 || level >= LEVELS.size() || LEVELS.get((int) level).tickets() != offer.tickets()) return Optional.empty();
        long gold = 0;
        long tickets = 0;
        for (var next : LEVELS.subList((int) level, LEVELS.size())) {
            gold += next.gold();
            tickets += next.tickets();
        }
        return Optional.of(new Rest((int) level, LEVELS.size(), gold, tickets));
    }
}
