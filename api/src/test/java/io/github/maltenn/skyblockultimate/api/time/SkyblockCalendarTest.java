package io.github.maltenn.skyblockultimate.api.time;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SkyblockCalendarTest {
    @Test
    void epochIsYearOneEarlySpringFirst() {
        SkyblockCalendar.Time time = SkyblockCalendar.at(Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND));
        assertEquals(1, time.year());
        assertEquals(new SkyblockDate(Season.EARLY_SPRING, 1), time.date());
        assertEquals("12:00am", time.clock());
    }

    @Test
    void matchesTheWikisWorkedExample() {
        // docs/game/islands-events-mayors.md: Unix 1797218200 is Year 531, 14th of Early Winter.
        SkyblockCalendar.Time time = SkyblockCalendar.at(Instant.ofEpochSecond(1_797_218_200L));
        assertEquals(531, time.year());
        assertEquals(new SkyblockDate(Season.EARLY_WINTER, 14), time.date());
        assertEquals("Early Winter 14th, Year 531", time.dateText());
    }

    @Test
    void hoursAreFiftySecondsAndClockShowsTensOfMinutes() {
        Instant day = SkyblockCalendar.startOf(531, new SkyblockDate(Season.LATE_WINTER, 14));
        assertEquals("8:50am", SkyblockCalendar.at(day.plusSeconds(8 * 50 + 49)).clock());
        assertEquals("12:00pm", SkyblockCalendar.at(day.plusSeconds(12 * 50)).clock());
        assertEquals("11:50pm", SkyblockCalendar.at(day.plusSeconds(1_199)).clock());
        assertEquals(new SkyblockDate(Season.LATE_WINTER, 14), SkyblockCalendar.at(day).date());
    }

    @Test
    void darkAuctionAtMinuteFiftyFiveAndJacobAtFifteen() {
        Instant now = Instant.parse("2026-12-14T16:30:00Z");
        SkyblockEvent.Window auction = SkyblockEvent.DARK_AUCTION.current(now);
        assertEquals(55, auction.start().atZone(ZoneOffset.UTC).getMinute());
        assertFalse(auction.isActive(now));
        assertTrue(Duration.between(now, auction.start()).toMinutes() <= 60);
        SkyblockEvent.Window jacob = SkyblockEvent.JACOBS_CONTEST.current(now);
        assertEquals(15, jacob.start().atZone(ZoneOffset.UTC).getMinute());
        assertEquals(Duration.ofMinutes(20), Duration.between(jacob.start(), jacob.end()));
        assertEquals(Duration.ofHours(1),
                Duration.between(jacob.start(), SkyblockEvent.JACOBS_CONTEST.following(now).start()));
    }

    @Test
    void yearlyEventsFallOnTheirDates() {
        Instant now = Instant.ofEpochSecond(1_797_218_200L); // Early Winter 14th, Year 531
        assertEquals(new SkyblockDate(Season.AUTUMN, 29),
                SkyblockCalendar.at(SkyblockEvent.SPOOKY_FESTIVAL.current(now).start()).date());
        assertEquals(532, SkyblockCalendar.at(SkyblockEvent.SPOOKY_FESTIVAL.current(now).start()).year());
        assertEquals(new SkyblockDate(Season.LATE_WINTER, 29),
                SkyblockCalendar.at(SkyblockEvent.NEW_YEAR.current(now).start()).date());
        assertEquals(new SkyblockDate(Season.EARLY_SUMMER, 1),
                SkyblockCalendar.at(SkyblockEvent.TRAVELING_ZOO.current(now).start()).date());
        // Three SkyBlock months: 31 real hours.
        SkyblockEvent.Window feast = SkyblockEvent.HARVEST_FEAST.current(now);
        assertEquals(new SkyblockDate(Season.EARLY_AUTUMN, 1), SkyblockCalendar.at(feast.start()).date());
        assertEquals(new SkyblockDate(Season.EARLY_WINTER, 1), SkyblockCalendar.at(feast.end()).date());
        assertEquals(Duration.ofHours(31), Duration.between(feast.start(), feast.end()));
        // Early Winter 1st to 3rd: one real hour.
        Instant second = SkyblockCalendar.startOf(531, new SkyblockDate(Season.EARLY_WINTER, 2));
        assertTrue(SkyblockEvent.TRAVELING_ZOO.current(second).isActive(second));
        Instant fourth = SkyblockCalendar.startOf(531, new SkyblockDate(Season.EARLY_WINTER, 4));
        assertFalse(SkyblockEvent.TRAVELING_ZOO.current(fourth).isActive(fourth));
    }

    @Test
    void theYearsOfTheSealWitchAndPigFillOneYearInTwelve() {
        Instant now = Instant.parse("2026-12-24T17:00:00Z"); // Year 533
        assertEquals(Instant.parse("2026-12-25T13:55:00Z"), SkyblockEvent.YEAR_OF_THE_SEAL.current(now).start());
        assertEquals(Instant.parse("2026-12-30T17:55:00Z"), SkyblockEvent.YEAR_OF_THE_SEAL.current(now).end());
        assertEquals(Instant.parse("2027-01-04T21:55:00Z"), SkyblockEvent.YEAR_OF_THE_WITCH.current(now).start());
        assertEquals(Instant.parse("2027-01-20T09:55:00Z"), SkyblockEvent.YEAR_OF_THE_PIG.current(now).start());
        assertEquals(546, SkyblockCalendar.at(SkyblockEvent.YEAR_OF_THE_SEAL.following(now).start()).year());
    }

    /** Our recording of 2026-12-14 (about 14:51 to 15:10 UTC) shows "Event: Fishing Festival" with "Starts In: 4h". */
    @Test
    void theFishingFestivalOpensEveryMonth() {
        Instant recorded = Instant.parse("2026-12-14T15:00:00Z");
        SkyblockEvent.Window festival = SkyblockEvent.FISHING_FESTIVAL.current(recorded);
        assertEquals(Instant.parse("2026-12-14T19:35:00Z"), festival.start());
        assertEquals(Duration.ofHours(1), Duration.between(festival.start(), festival.end()));
        assertEquals(Duration.ofMinutes(620), Duration.between(festival.start(),
                SkyblockEvent.FISHING_FESTIVAL.following(recorded).start()));
    }

    @Test
    void festivalsFollowWhoIsInOffice() {
        Instant now = SkyblockCalendar.startOf(534, new SkyblockDate(Season.LATE_SUMMER, 10));
        Instant extra = SkyblockCalendar.startOf(534, new SkyblockDate(Season.LATE_SUMMER, 22));
        Instant monthly = SkyblockCalendar.startOf(534, new SkyblockDate(Season.EARLY_AUTUMN, 1));
        Instant spooky = SkyblockCalendar.startOf(534, new SkyblockDate(Season.AUTUMN, 29));
        Election nobody = Optional::empty;
        assertEquals(Optional.empty(), nobody.window(SkyblockEvent.FISHING_FESTIVAL, now));
        assertEquals(spooky, nobody.window(SkyblockEvent.SPOOKY_FESTIVAL, now).orElseThrow().start());

        Perk festival = new Perk("Fishing Festival", "");
        Perk more = new Perk("Extra Event", "Schedules an extra §bFishing Festival §7event during the year.");
        Election marina = office(now, List.of(festival), Optional.empty());
        assertEquals(monthly, marina.window(SkyblockEvent.FISHING_FESTIVAL, now).orElseThrow().start());
        assertEquals(spooky, marina.window(SkyblockEvent.SPOOKY_FESTIVAL, now).orElseThrow().start());
        Instant last = SkyblockCalendar.startOf(535, new SkyblockDate(Season.LATE_SPRING, 4));
        assertEquals(Optional.empty(), marina.window(SkyblockEvent.FISHING_FESTIVAL, last), "her term ends first");

        Election foxy = office(now, List.of(more), Optional.empty());
        SkyblockEvent.Window bonus = foxy.window(SkyblockEvent.FISHING_FESTIVAL, now).orElseThrow();
        assertEquals(extra, bonus.start());
        assertTrue(bonus.isActive(extra.plusSeconds(3_599)));
        assertEquals(Optional.empty(), foxy.window(SkyblockEvent.FISHING_FESTIVAL, bonus.end()));
        assertEquals(spooky, foxy.window(SkyblockEvent.SPOOKY_FESTIVAL, now).orElseThrow().start());

        Election both = office(now, List.of(festival), Optional.of(new Election.Minister("Foxy", more)));
        assertEquals(extra, both.window(SkyblockEvent.FISHING_FESTIVAL, now).orElseThrow().start());
        assertEquals(monthly, both.window(SkyblockEvent.FISHING_FESTIVAL, bonus.end()).orElseThrow().start());
        Election old = office(now.minusSeconds(SkyblockCalendar.YEAR_SECONDS), List.of(festival), Optional.empty());
        assertEquals(Optional.empty(), old.window(SkyblockEvent.FISHING_FESTIVAL, now), "last year's mayor");
    }

    private static Election office(Instant now, List<Perk> perks, Optional<Election.Minister> minister) {
        var snapshot = Optional.of(new Election.Snapshot("Mayor", "key", perks, minister,
                Election.Term.at(now).year(), now, List.of(), false));
        return () -> snapshot;
    }

    @Test
    void countdownsAndOrdinals() {
        assertEquals("45s", SkyblockCalendar.countdown(Duration.ofSeconds(45)));
        assertEquals("12m 5s", SkyblockCalendar.countdown(Duration.ofSeconds(725)));
        assertEquals("3h 5m", SkyblockCalendar.countdown(Duration.ofMinutes(185)));
        assertEquals("2d 4h", SkyblockCalendar.countdown(Duration.ofHours(52)));
        assertEquals("0s", SkyblockCalendar.countdown(Duration.ofSeconds(-5)));
        // Whole minutes, hours and days lose the zero (round 17).
        assertEquals("6m", SkyblockCalendar.countdown(360));
        assertEquals("1h", SkyblockCalendar.countdown(3_600));
        assertEquals("1h", SkyblockCalendar.countdown(3_659));
        assertEquals("2d", SkyblockCalendar.countdown(2 * 86_400));
        assertEquals("1m 23s", SkyblockCalendar.countdown(83));
        assertEquals("3h", SkyblockCalendar.rough(3 * 3_600 + 1_700));
        assertEquals("59s", SkyblockCalendar.rough(59));
        assertEquals("2d", SkyblockCalendar.rough(2 * 86_400 + 80_000));
        assertEquals("48.2s", SkyblockCalendar.precise(48_210));
        assertEquals("1m 12.4s", SkyblockCalendar.precise(72_400));
        assertEquals("1m 0.0s", SkyblockCalendar.precise(59_960));
        assertEquals("1st 2nd 3rd 4th 11th 12th 13th 21st 22nd 31st",
                String.join(" ", SkyblockCalendar.ordinal(1), SkyblockCalendar.ordinal(2), SkyblockCalendar.ordinal(3),
                        SkyblockCalendar.ordinal(4), SkyblockCalendar.ordinal(11), SkyblockCalendar.ordinal(12),
                        SkyblockCalendar.ordinal(13), SkyblockCalendar.ordinal(21), SkyblockCalendar.ordinal(22),
                        SkyblockCalendar.ordinal(31)));
    }

    /** Open for all of real December, so nothing about it is "in 2d" or starts again within the month. */
    @Test
    void jerrysWorkshopIsOpenAllDecember() {
        var workshop = SkyblockEvent.JERRYS_WORKSHOP;
        for (int year = 2024; year < 2036; year++) {
            Instant from = Instant.parse(year + "-12-01T05:00:00Z");
            Instant to = Instant.parse(year + 1 + "-01-01T05:00:00Z");
            var december = workshop.current(from);
            assertFalse(december.start().isAfter(from));
            assertFalse(december.end().isBefore(to));
            for (Instant now = from.minusSeconds(200_000); now.isBefore(to.plusSeconds(200_000)); now = now.plusSeconds(7_000)) {
                var window = workshop.current(now);
                assertTrue(now.isBefore(window.end()));
                if (!now.isBefore(from) && now.isBefore(to)) assertEquals(december, window);
                // One opening is told once: the same window as long as it runs.
                if (december.isActive(now)) assertEquals(december, window);
                // Late Winter alone keeps its dates, and the next opening never overlaps this one.
                boolean lateWinter = SkyblockCalendar.at(now).date().season() == Season.LATE_WINTER;
                if (lateWinter) assertTrue(window.isActive(now));
                assertTrue(workshop.following(now).start().isAfter(window.end()));
            }
        }
        assertEquals(Instant.parse("2027-01-04T11:35:00Z").getEpochSecond() / 86_400,
                workshop.following(Instant.parse("2026-12-14T10:00:00Z")).start().getEpochSecond() / 86_400);
    }
}
