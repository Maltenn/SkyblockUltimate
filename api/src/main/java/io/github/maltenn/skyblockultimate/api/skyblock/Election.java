package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** Client-thread view of Hypixel's public election resource. Empty until this term is confirmed. */
@Experimental
public interface Election {
    Optional<Snapshot> snapshot();

    /** Who is in office at {@code now}; empty while only an earlier term is known. */
    default Optional<Snapshot> office(Instant now) {
        return snapshot().filter(s -> s.year() == Term.at(now).year());
    }

    /**
     * The window of an event that runs at {@code now} or comes next, as this term's perks have it. Empty when
     * nobody in office holds it, or as long as that is not known. Foxy's Extra Event puts one more Spooky or
     * Fishing Festival on Late Summer 22 to 24; the perk's description says which. What Jerry borrows for six
     * hours is left out: his festival, if there is one, does not follow the calendar.
     */
    default Optional<SkyblockEvent.Window> window(SkyblockEvent event, Instant now) {
        Optional<SkyblockEvent.Window> usual = Optional.of(event.current(now));
        if (event != SkyblockEvent.FISHING_FESTIVAL && event != SkyblockEvent.SPOOKY_FESTIVAL) {
            return usual;
        }
        Term term = Term.at(now);
        Snapshot office = office(now).orElse(null);
        if (event.needsMayor() && (office == null || office.perk(event.displayName()).isEmpty()
                || !usual.get().start().isBefore(term.end()))) {
            usual = Optional.empty();
        }
        if (office == null || office.perk("Extra Event").filter(p -> p.description().contains(event.displayName())).isEmpty()) {
            return usual;
        }
        Instant start = SkyblockCalendar.startOf(term.year(), new SkyblockDate(SkyblockDate.Season.LATE_SUMMER, 22));
        var extra = new SkyblockEvent.Window(event, start, start.plusSeconds(3 * SkyblockCalendar.DAY_SECONDS));
        boolean first = now.isBefore(extra.end()) && usual.filter(w -> w.start().isBefore(start)).isEmpty();
        return first ? Optional.of(extra) : usual;
    }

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

    /** @param asMinister the one perk that counts after second place; empty for special candidates and while not known */
    @Experimental
    record Candidate(String name, String key, List<Perk> perks, long votes, Optional<Perk> asMinister) {
        public Candidate {
            perks = List.copyOf(perks);
        }

        public Candidate(String name, String key, List<Perk> perks, long votes) {
            this(name, key, perks, votes, Optional.empty());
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

        /** The perk of this name, held by the mayor or the minister. */
        public Optional<Perk> perk(String name) {
            return Stream.concat(perks.stream(), minister.map(Minister::perk).stream())
                    .filter(p -> p.name().equalsIgnoreCase(name)).findFirst();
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
