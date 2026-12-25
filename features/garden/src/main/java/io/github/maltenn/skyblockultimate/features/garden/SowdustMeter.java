package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.SowdustPatterns;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Sowdust per hour of farming. While the balance rises the sidebar shortens it ("30.1M"), so a short
 * number counts only at the moment it steps: then the balance is at a known place between two steps.
 */
final class SowdustMeter {
    /** @param unit the size of one step of the number shown, 1 for the whole number */
    record Reading(long amount, long unit) {
        static Optional<Reading> read(String line) {
            var match = SowdustPatterns.BALANCE.compiled().matcher(line.strip());
            if (!match.matches()) return Optional.empty();
            long scale = switch (match.group("unit").toLowerCase(Locale.ROOT)) {
                case "k" -> 1_000;
                case "m" -> 1_000_000;
                case "b" -> 1_000_000_000;
                default -> 1;
            };
            long unit = scale;
            // "30M" is 30.0M with its zero left out.
            int decimals = scale == 1 ? 0 : match.group("decimals") == null ? 1 : match.group("decimals").length();
            for (int i = 0; i < decimals && unit > 1; i++) unit /= 10;
            try {
                double amount = Double.parseDouble(match.group("amount").replace(",", ""));
                return Optional.of(new Reading(Math.round(amount * scale), unit));
            } catch (NumberFormatException tooLong) {
                return Optional.empty();
            }
        }

        boolean exact() {
            return unit == 1;
        }

        /** The least the balance can be. */
        long least() {
            return amount - unit / 2;
        }

        long most() {
            return amount + unit / 2;
        }
    }

    private record Point(long amount, long unit, long active) {}

    private static final long WINDOW = 15 * 60_000;
    private static final long LEAST = 20_000;

    private final Deque<Point> points = new ArrayDeque<>();
    private Reading last;
    /** Milliseconds of farming, and when they were last counted (0 while not farming). */
    private long active;
    private long counted;
    /** {@link #active} at the last reading. */
    private long readAt;
    /** The last whole balance, -1 before the first, and all gains between whole ones. */
    private long whole = -1;
    private long gained;
    private OptionalLong rate = OptionalLong.empty();

    void farming(boolean farming, long now) {
        if (farming) {
            if (counted > 0) active += Math.max(0, now - counted);
            counted = now;
        } else if (counted > 0) {
            // The crop rate goes away this long after the last crop: that was no farming.
            long measured = points.isEmpty() ? 0 : points.getLast().active();
            active = Math.max(measured, active - FarmingRate.IDLE.toMillis());
            counted = 0;
        }
    }

    /** The player was elsewhere: whatever the balance did meanwhile is not from this farming. The rate stays. */
    void restart() {
        counted = 0;
        points.clear();
        last = null;
    }

    void read(Reading reading) {
        Reading before = last;
        last = reading;
        if (reading.exact()) {
            if (whole >= 0) gained += Math.max(0, reading.amount() - whole);
            whole = reading.amount();
        }
        // The balance can turn whole, with the last gains, just after the farming ended.
        boolean farmed = counted > 0 || active > readAt;
        readAt = active;
        if (before != null && reading.amount() + reading.unit() < before.amount() - before.unit()) {
            points.clear(); // spent on a chip
        }
        // A gain while not farming is from the Greenhouse, not the crops. The first crop of a new run
        // only shortens the number.
        if (!farmed && before != null
                && Math.abs(reading.amount() - before.amount()) > Math.max(reading.unit(), before.unit())) {
            points.clear();
        }
        boolean step = before != null && !before.exact() && before.unit() == reading.unit()
                && before.amount() != reading.amount();
        if (!reading.exact() && !step) return;
        points.addLast(new Point(reading.amount(), reading.unit(), active));
        while (points.size() > 2 && points.getFirst().active() < active - WINDOW) points.removeFirst();
        var now = measure();
        if (now.isPresent()) rate = now;
    }

    /** The last rate measured: a purchase, a Greenhouse harvest or a break does not take it away. */
    OptionalLong perHour() {
        return rate;
    }

    /** All Sowdust that came in, from farming or the Greenhouse. */
    long gained() {
        return gained;
    }

    /** The best known balance: the last whole one, moved into what a short number allows. -1 before the first. */
    long balance() {
        if (last == null) return whole;
        return last.exact() || whole < 0 ? last.amount() : Math.clamp(whole, last.least(), last.most());
    }

    /** From the oldest reading that is precise enough together with the newest one. */
    private OptionalLong measure() {
        if (points.size() < 2) return OptionalLong.empty();
        Point end = points.getLast();
        for (Point start : points) {
            long time = end.active() - start.active();
            if (time < LEAST) break;
            long gained = end.amount() - start.amount();
            // Two steps of the same size are both at the edge of a step; mixed ones can be one step off.
            long error = start.unit() == end.unit() ? 0 : Math.max(start.unit(), end.unit());
            if (gained > 0 && error * 10 <= gained) return OptionalLong.of(Math.round(gained * 3_600_000.0 / time));
        }
        return OptionalLong.empty();
    }

    Optional<Reading> last() {
        return Optional.ofNullable(last);
    }
}
