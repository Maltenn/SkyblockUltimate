package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

final class KingRotation {
    // Source: SkyHanni KingTalismanHelper.kt (rotation from day of month); not confirmed live
    static final List<String> KINGS = List.of("Brammor", "Emkam", "Redros", "Erren", "Thormyr", "Emmor", "Grandan");
    static final double KING_X = 129.6, KING_Y = 196.5, KING_Z = 194.1;
    static final double NEAR = 10;

    private KingRotation() {}

    record Slot(String king, Instant start, Instant end) {}

    static String kingOn(long dayIndex) {
        int day = SkyblockCalendar.at(SkyblockCalendar.startOfDay(dayIndex)).date().day();
        return KINGS.get((day + 5) % 7);
    }

    private static Slot slot(long day) {
        return new Slot(kingOn(day), SkyblockCalendar.startOfDay(day), SkyblockCalendar.startOfDay(day + 1));
    }

    static List<Slot> upcoming(Instant now, int days) {
        long today = SkyblockCalendar.dayIndex(now);
        return LongStream.range(today, today + days).mapToObj(KingRotation::slot).toList();
    }

    static Optional<Slot> nextMissing(Instant now, Set<String> met) {
        if (met.containsAll(KINGS)) return Optional.empty();
        long today = SkyblockCalendar.dayIndex(now);
        for (long day = today; day < today + 40; day++) {
            if (!met.contains(kingOn(day))) return Optional.of(slot(day));
        }
        return Optional.empty();
    }
}
