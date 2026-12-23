package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Optional;

final class ChargeTrace {
    record Usage(long max, long used) {}

    private boolean ready, digging, maxKnown;
    private long startCharges = -1, lowest = -1;
    private Double progress;

    boolean ready() { return ready; }
    boolean digging() { return digging; }
    long left() { return lowest; }
    Double progress() { return progress; }

    private final LineMatcher first = new LineMatcher(FossilPatterns.START);
    private final LineMatcher remaining = new LineMatcher(FossilPatterns.CHARGES);
    private final LineMatcher percentage = new LineMatcher(FossilPatterns.PROGRESS);

    void read(Menu menu, long nowMillis) {
        boolean start = false;
        long charges = -1;
        Double percent = null;
        List<String> last = null;
        for (var item : menu.items()) {
            if (first.matches(item.name())) start = true;
            // Every tile repeats the same two lines.
            if (item.lore().equals(last)) continue;
            last = item.lore();
            for (String raw : item.lore()) {
                String line = raw.strip();
                var left = remaining.match(line);
                if (left != null) charges = Long.parseLong(left.group("charges"));
                var progressLine = percentage.match(line);
                if (progressLine != null) percent = Math.min(100, Double.parseDouble(progressLine.group("percent")));
            }
        }
        if (start) {
            clear();
            ready = true;
        }
        if (percent != null) progress = percent;
        if (charges < 0) return;
        if (startCharges < 0) {
            maxKnown = start || progress == null || progress == 0;
            startCharges = lowest = charges;
        }
        lowest = Math.min(lowest, charges);
        digging = !start;
        ready = start;
    }

    Optional<Long> used() {
        return maxKnown && digging ? Optional.of(startCharges - lowest) : Optional.empty();
    }

    Optional<Usage> finish() {
        var usage = used().map(n -> new Usage(startCharges, n));
        clear();
        return usage;
    }

    void clear() {
        ready = digging = maxKnown = false;
        startCharges = lowest = -1;
        progress = null;
    }
}
