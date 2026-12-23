package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** The Pristine sizes the player listens for. A list replaces the lower bound; no readable size means the bound alone. */
record PristineSizes(Set<Long> sizes) {
    static final String FIESTA = "Mining Fiesta";

    PristineSizes {
        sizes = Set.copyOf(sizes);
    }

    /** Reads "20, 24". Parts that are not a whole number above zero are skipped. */
    static PristineSizes parse(String text) {
        var sizes = new HashSet<Long>();
        for (String part : text.split("[,;\\s]+")) {
            if (part.matches("[0-9]{1,6}") && Long.parseLong(part) > 0) sizes.add(Long.parseLong(part));
        }
        return new PristineSizes(sizes);
    }

    boolean wants(long count, long atLeast, boolean fiesta) {
        if (sizes.isEmpty()) return count >= atLeast;
        return fiesta ? count % 2 == 0 && sizes.contains(count / 2) : sizes.contains(count);
    }

    /**
     * Whether Cole's Mining Fiesta is on by the calendar: days 1 to 7 of Summer to Late Autumn
     * (docs/game/islands-events-mayors.md), which a warp cannot make us forget. No election data means no.
     */
    static boolean scheduled(Optional<Election.Snapshot> election, Instant now) {
        if (election.isEmpty()) return false;
        var term = election.get();
        if (Stream.concat(term.perks().stream(), term.minister().stream().map(Election.Minister::perk))
                .noneMatch(perk -> perk.name().equals(FIESTA))) return false;
        var date = SkyblockCalendar.at(now).date();
        return date.day() <= 7 && date.season().compareTo(Season.SUMMER) >= 0
                && date.season().compareTo(Season.LATE_AUTUMN) <= 0;
    }
}
