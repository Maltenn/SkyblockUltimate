package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.features.everyday.UpgradeShop.Offer;
import io.github.maltenn.skyblockultimate.features.everyday.UpgradeShop.State;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * One running upgrade.
 *
 * @param due when it can be claimed; at the latest then when the start was not seen
 * @param tells how often the player was told
 */
record UpgradeBook(String name, Instant due, int tells) {
    static final int MOST_TELLS = 3;

    static UpgradeBook started(Offer offer, Instant now) {
        return new UpgradeBook(offer.name(), now.plus(offer.duration()), 0);
    }

    /** What the open shop says about it, which wins over what was remembered. Empty while its end cannot be told. */
    static Optional<UpgradeBook> seen(Offer offer, Optional<UpgradeBook> known, Instant now) {
        var same = known.filter(k -> k.name.equalsIgnoreCase(offer.name()));
        if (offer.state() == State.READY) {
            return same.filter(k -> k.ready(now)).or(() -> Optional.of(new UpgradeBook(offer.name(), now, 0)));
        }
        // The shop shows the whole length, not what is left: a second look must not start the clock again.
        Instant latest = now.plus(offer.duration());
        var running = same.filter(k -> !k.ready(now));
        if (offer.duration().isZero()) return running;
        return running.filter(k -> k.due.isBefore(latest))
                .or(() -> Optional.of(new UpgradeBook(offer.name(), latest, 0)));
    }

    boolean ready(Instant now) {
        return !due.isAfter(now);
    }

    Duration left(Instant now) {
        return Duration.between(now, due);
    }

    UpgradeBook told() {
        return new UpgradeBook(name, due, tells + 1);
    }

    String save() {
        return due.getEpochSecond() + " " + tells + " " + name;
    }

    static Optional<UpgradeBook> load(String text) {
        String[] parts = text.split(" ", 3);
        if (parts.length < 3 || parts[2].isBlank()) return Optional.empty();
        var due = SavedNumbers.whole(parts[0]).filter(s -> s >= 0 && s < 100_000_000_000L);
        var tells = SavedNumbers.whole(parts[1]);
        if (due.isEmpty() || tells.isEmpty()) return Optional.empty();
        return Optional.of(new UpgradeBook(parts[2], Instant.ofEpochSecond(due.get()),
                Math.clamp(tells.get(), 0, MOST_TELLS)));
    }
}
