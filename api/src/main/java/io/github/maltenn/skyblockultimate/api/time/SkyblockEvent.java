package io.github.maltenn.skyblockultimate.api.time;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * The scheduled SkyBlock events that follow the clock (docs/game/islands-events-mayors.md section
 * 2). Mayor perks can add events. The dates here are those of the clock alone: whether an event
 * {@link #needsMayor()} is held, and an extra one, says
 * {@link io.github.maltenn.skyblockultimate.api.skyblock.Election#window}.
 */
@Experimental
public enum SkyblockEvent {
    /** Every third day at midnight (days 1, 4, 7 ...); real time minute :55. Lasts a few minutes. */
    DARK_AUCTION("dark_auction", "Dark Auction", Cycle.EVERY_THIRD_DAY, 0, 300, 0, 0),
    /** Every third day (days 2, 5, 8 ...), lasting one SkyBlock day; real time :15 to :35. */
    JACOBS_CONTEST("jacobs_contest", "Jacob's Contest", Cycle.EVERY_THIRD_DAY, 1, 1_200, 0, 0),
    /** Early Summer 1-3 and Early Winter 1-3. */
    TRAVELING_ZOO("traveling_zoo", "Traveling Zoo", Cycle.TWICE_A_YEAR, 0, 3_600, Season.EARLY_SUMMER.ordinal(), 1),
    /** Autumn 29-31. */
    SPOOKY_FESTIVAL("spooky_festival", "Spooky Festival", Cycle.YEARLY, 0, 3_600, Season.AUTUMN.ordinal(), 29),
    /**
     * Late Winter 1-31, and all of real December (docs/game/guides/events-calendar.md). December is counted in
     * Hypixel's own time, US Eastern, like the Advent Calendar; its first and last hours were never seen live.
     */
    JERRYS_WORKSHOP("jerrys_workshop", "Jerry's Workshop", Cycle.YEARLY, 0, 31 * 1_200, Season.LATE_WINTER.ordinal(), 1),
    /** Late Winter 24-26. */
    SEASON_OF_JERRY("season_of_jerry", "Season of Jerry", Cycle.YEARLY, 0, 3_600, Season.LATE_WINTER.ordinal(), 24),
    /** Late Winter 29-31. */
    NEW_YEAR("new_year", "New Year Celebration", Cycle.YEARLY, 0, 3_600, Season.LATE_WINTER.ordinal(), 29),
    /** The election booth opens on Late Summer 27. */
    ELECTION_OPENS("election_opens", "Election booth opens", Cycle.YEARLY, 0, 60, Season.LATE_SUMMER.ordinal(), 27),
    /** The new mayor takes office on Late Spring 27. */
    ELECTION_OVER("election_over", "Election over", Cycle.YEARLY, 0, 60, Season.LATE_SPRING.ordinal(), 27),
    /** Hoppity's Hunt: Early Spring 1 to Late Spring 31. */
    HOPPITYS_HUNT("hoppitys_hunt", "Hoppity's Hunt", Cycle.YEARLY, 0, 93 * 1_200, Season.EARLY_SPRING.ordinal(), 1),
    /** Harvest Feast: Early Autumn 1 to Late Autumn 31. Finnegan's Grand Feast, a perk, fills the year instead. */
    HARVEST_FEAST("harvest_feast", "Harvest Feast", Cycle.YEARLY, 0, 93 * 1_200, Season.EARLY_AUTUMN.ordinal(), 1),
    /** Years 534, 546 and so on, all year. Years: the wiki's timers and skyblockprogress.com/events (2026-12-24). */
    YEAR_OF_THE_SEAL("year_of_the_seal", "Year of the Seal", 534),
    /** Years 536, 548 and so on, all year. */
    YEAR_OF_THE_WITCH("year_of_the_witch", "Year of the Witch", 536),
    /** Years 539, 551 and so on, all year. */
    YEAR_OF_THE_PIG("year_of_the_pig", "Year of the Pig", 539),
    /** Days 1 to 3 of every month, but only while Marina's perk of that name holds. */
    FISHING_FESTIVAL("fishing_festival", "Fishing Festival", Cycle.MONTHLY, 0, 3_600, 0, 1);

    private static final ZoneId HYPIXEL = ZoneId.of("America/New_York");

    private enum Cycle { EVERY_THIRD_DAY, MONTHLY, TWICE_A_YEAR, YEARLY, EVERY_TWELFTH_YEAR }


    /** When an event runs: {@code start} inclusive, {@code end} exclusive. */
    @Experimental
    public record Window(SkyblockEvent event, Instant start, Instant end) {
        public Window {
            Objects.requireNonNull(event, "event");
            Objects.requireNonNull(start, "start");
            Objects.requireNonNull(end, "end");
        }

        public boolean isActive(Instant now) {
            return !now.isBefore(start) && now.isBefore(end);
        }
    }

    private final String id;
    private final String displayName;
    private final Cycle cycle;
    private final int offset;
    private final int lengthSeconds;
    private final int month0;
    private final int day;

    /** One whole year out of twelve, {@code year} among them. */
    SkyblockEvent(String id, String displayName, int year) {
        this(id, displayName, Cycle.EVERY_TWELFTH_YEAR, (year - 1) * SkyblockCalendar.DAYS_PER_YEAR,
                (int) SkyblockCalendar.YEAR_SECONDS, 0, 0);
    }

    SkyblockEvent(String id, String displayName, Cycle cycle, int offset, int lengthSeconds, int month0, int day) {
        this.id = id;
        this.displayName = displayName;
        this.cycle = cycle;
        this.offset = offset;
        this.lengthSeconds = lengthSeconds;
        this.month0 = month0;
        this.day = day;
    }

    /** Stable id, usable in value and setting ids. */
    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    /** Whether it runs for hours, like Hoppity's Hunt, so that it is a season rather than a moment. */
    public boolean isLong() {
        return lengthSeconds > 3_600;
    }

    /** Whether its dates only count while a mayor or minister with the perk of the same name is in office. */
    public boolean needsMayor() {
        return this == FISHING_FESTIVAL;
    }

    /**
     * The window running at {@code now}, or else the next one to start.
     */
    public Window current(Instant now) {
        long today = SkyblockCalendar.dayIndex(now);
        long period = switch (cycle) {
            case EVERY_THIRD_DAY -> 3;
            case MONTHLY -> SkyblockCalendar.DAYS_PER_MONTH;
            case TWICE_A_YEAR -> SkyblockCalendar.DAYS_PER_YEAR / 2;
            case YEARLY -> SkyblockCalendar.DAYS_PER_YEAR;
            case EVERY_TWELFTH_YEAR -> 12 * SkyblockCalendar.DAYS_PER_YEAR;
        };
        long first = cycle == Cycle.EVERY_THIRD_DAY || cycle == Cycle.EVERY_TWELFTH_YEAR ? offset
                : (long) month0 * SkyblockCalendar.DAYS_PER_MONTH + day - 1;
        long startDay = today - Math.floorMod(today - first, period);
        Window window = window(startDay);
        if (!now.isBefore(window.end())) window = window(startDay + period);
        return this == JERRYS_WORKSHOP ? withDecember(window, now) : window;
    }

    private Window withDecember(Window lateWinter, Instant now) {
        int year = now.atZone(HYPIXEL).getYear();
        // A Late Winter over New Year's Eve still belongs to the December before.
        Window last = december(year - 1);
        if (last.isActive(now)) return last;
        Window december = december(year);
        return lateWinter.end().isBefore(december.start()) ? lateWinter : december;
    }

    /** December and every Late Winter that touches it are one opening. */
    private Window december(int year) {
        Instant from = LocalDate.of(year, 12, 1).atStartOfDay(HYPIXEL).toInstant();
        Instant to = LocalDate.of(year + 1, 1, 1).atStartOfDay(HYPIXEL).toInstant();
        Window early = latest(from);
        Window late = latest(to);
        return new Window(this, early.end().isBefore(from) ? from : early.start(), late.end().isAfter(to) ? late.end() : to);
    }

    /** The yearly window that began last at this moment. */
    private Window latest(Instant now) {
        long day0 = (long) month0 * SkyblockCalendar.DAYS_PER_MONTH + day - 1;
        long today = SkyblockCalendar.dayIndex(now);
        return window(today - Math.floorMod(today - day0, (long) SkyblockCalendar.DAYS_PER_YEAR));
    }

    /** The window that starts after the one {@link #current} returns. */
    public Window following(Instant now) {
        return current(current(now).end());
    }

    private Window window(long startDay) {
        Instant start = SkyblockCalendar.startOfDay(startDay);
        return new Window(this, start, start.plusSeconds(lengthSeconds));
    }
}
