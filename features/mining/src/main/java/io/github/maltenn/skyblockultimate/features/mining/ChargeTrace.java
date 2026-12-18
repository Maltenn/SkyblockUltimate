package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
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

    void read(Menu menu, long nowMillis) {
        boolean start = false;
        long charges = -1;
        Double percent = null;
        for (var item : menu.items()) {
            if (FossilPatterns.START.compiled().matcher(item.name()).matches()) start = true;
            for (String raw : item.lore()) {
                String line = raw.strip();
                var remaining = FossilPatterns.CHARGES.compiled().matcher(line);
                if (remaining.matches()) charges = Long.parseLong(remaining.group("charges"));
                var progressLine = FossilPatterns.PROGRESS.compiled().matcher(line);
                if (progressLine.matches()) percent = Math.min(100, Double.parseDouble(progressLine.group("percent")));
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
