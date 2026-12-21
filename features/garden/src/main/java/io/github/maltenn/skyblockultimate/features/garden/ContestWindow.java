package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.*;

final class ContestWindow {
    record Guess(long day, String crop) {}
    private final Set<String> crops = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private long day = Long.MIN_VALUE;
    private long guessed = Long.MIN_VALUE;
    private int samples;
    private String last;

    void open(Instant now, String list) {
        // The last sample can land just before the calendar publishes the end of the window.
        if (day == Long.MIN_VALUE) day = SkyblockCalendar.dayIndex(now);
        var names = new StringTokenizer(list, ",");
        while (names.hasMoreTokens()) crops.add(names.nextToken().strip());
    }

    void sample(Instant now, String list, String crop) {
        open(now, list);
        if (!crop.isBlank() && crops.contains(crop)) {
            samples++;
            last = crop;
        }
    }

    Optional<Guess> close(Boolean running) {
        if (Boolean.TRUE.equals(running)) return Optional.empty();
        Guess result = null;
        if (Boolean.FALSE.equals(running) && samples >= 60 && guessed != day) {
            guessed = day;
            result = new Guess(day, last);
        }
        reset();
        return Optional.ofNullable(result);
    }

    void reset() {
        samples = 0;
        crops.clear();
        day = Long.MIN_VALUE;
    }
}
