package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Client-thread view of Hypixel's public election resource. Empty until this term is confirmed. */
@Experimental
public interface Election {
    Optional<Snapshot> snapshot();

    @Experimental
    record Perk(String name, String description) {
        /** Whether this is the perk, whatever its case and punctuation: {@code QUAD TAXES!!!} is "Quad Taxes". */
        public boolean named(String plain) {
            return letters(name).equals(letters(plain));
        }

        private static String letters(String text) {
            return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        }
    }

    @Experimental
    record Minister(String name, Perk perk) {}

    @Experimental
    record Candidate(String name, String key, List<Perk> perks, long votes) {
        public Candidate {
            perks = List.copyOf(perks);
        }
    }

    /** Year labels the current or upcoming ballot, not the election won by the incumbent. */
    @Experimental
    record Snapshot(String name, String key, List<Perk> perks, Optional<Minister> minister,
                    int year, Instant lastUpdated, List<Candidate> candidates, boolean open) {
        public Snapshot {
            perks = List.copyOf(perks);
            candidates = List.copyOf(candidates);
        }
    }

    /** The election named for year Y closes the following spring, even during the event's first minute. */
    @Experimental
    record Term(int year, Instant start, Instant opens, Instant end) {
        public static Term at(Instant now) {
            Instant end = SkyblockEvent.ELECTION_OVER.current(now).start();
            if (!end.isAfter(now)) {
                end = end.plusSeconds(SkyblockCalendar.YEAR_SECONDS);
            }
            Instant start = end.minusSeconds(SkyblockCalendar.YEAR_SECONDS);
            return new Term(SkyblockCalendar.at(start).year(), start,
                    SkyblockEvent.ELECTION_OPENS.current(start).start(), end);
        }

        public boolean open(Instant now) {
            return !now.isBefore(opens) && now.isBefore(end);
        }
    }
}
