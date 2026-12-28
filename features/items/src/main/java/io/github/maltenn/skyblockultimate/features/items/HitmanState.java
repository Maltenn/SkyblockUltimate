package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MissedEggs;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

/** A summary can show only eggs. Unknown counts are -1 until a full reading arrives. */
record HitmanState(long eggs, long purchased, long max, Instant readAt, Optional<Instant> nextSlotAt,
                   Optional<Instant> allSlotsAt, List<Long> slotCosts, long claims) {
    /** How long an opened slot rests, without the attribute (docs/game/guides/hoppity.md). */
    static final long SLOT_SECONDS = SkyblockCalendar.DAY_SECONDS;

    /** Hitman Cooldown takes 2.5% off per level, 25% at level X (menu of the recording of 2026-12-14). */
    static long slotSeconds(int attribute) {
        return SLOT_SECONDS - SLOT_SECONDS * Math.clamp(attribute, 0, 10) / 40;
    }

    HitmanState {
        slotCosts = slotCosts.stream().sorted().toList();
        if (eggs < -1 || purchased < -1 || max < purchased || (purchased < 0) != (max < 0)
                || claims < 0 || slotCosts.stream().anyMatch(c -> c <= 0)) throw new IllegalArgumentException();
    }

    /** The slot of an opened egg rests, after those that rest already. The factory page then gives the real time. */
    HitmanState claim(Instant now, long rest) {
        var rested = allSlotsAt.filter(now::isBefore).orElse(now).plusSeconds(rest);
        return new HitmanState(eggs, purchased, max, readAt, nextSlotAt, Optional.of(rested), slotCosts, claims + 1);
    }

    long eggsNow() { return Math.max(0, eggs - claims); }

    long openSlots(Instant now, long rest) {
        return Math.max(0, purchased - eggsNow() - Math.ceilDiv(secondsToAllSlots(now), rest));
    }

    /**
     * What the Hitman took since this reading. He takes a missed egg when the next one of its meal comes, one per open
     * slot (docs/game/guides/hoppity.md). Nobody has watched the moment live.
     *
     * @param full when the last slot went, empty while one is open or only resting
     * @param about whether somebody may have found one of these eggs after all
     */
    record Fill(long taken, Optional<Instant> full, boolean about) {
        static final Fill NONE = new Fill(0, Optional.empty(), false);
    }

    Fill fill(List<MissedEggs.Egg> missed, long rest) {
        if (eggs < 0 || purchased < 0) return Fill.NONE;
        long taken = 0;
        boolean about = false;
        for (var egg : missed) {
            if (!egg.at().isAfter(readAt) || openSlots(egg.at(), rest) <= taken) continue;
            taken++;
            about |= !egg.sure();
            if (eggsNow() + taken >= purchased) return new Fill(taken, Optional.of(egg.at()), about);
        }
        return new Fill(taken, Optional.empty(), about);
    }

    /** Whether a Hunt nobody followed has ended since: its eggs may have filled what was open. */
    boolean before(Instant lastHuntEnd) {
        return readAt.isBefore(lastHuntEnd) && eggsNow() < purchased;
    }

    /**
     * Whether a meal egg of the running Hunt came again since this reading. With nobody following the eggs he may have
     * taken any of them, so what was open says nothing now.
     */
    boolean unfollowed(Instant huntStart, Instant now) {
        return eggsNow() < purchased && replaced(huntStart, readAt) < replaced(huntStart, now);
    }

    /** From the third day of a Hunt on, each of its three meals replaces an egg (docs/game/guides/hoppity.md). */
    private static long replaced(Instant huntStart, Instant at) {
        long seconds = Duration.between(huntStart, at).getSeconds() - 2 * SkyblockCalendar.DAY_SECONDS;
        if (seconds < 0) return 0;
        long hour = seconds % SkyblockCalendar.DAY_SECONDS / SkyblockCalendar.HOUR_SECONDS;
        return seconds / SkyblockCalendar.DAY_SECONDS * 3 + (hour >= 21 ? 3 : hour >= 14 ? 2 : hour >= 7 ? 1 : 0);
    }

    private static long left(Instant now, Optional<Instant> end) {
        if (end.isEmpty() || !end.get().isAfter(now)) return 0;
        var duration = Duration.between(now, end.get());
        return duration.getSeconds() + (duration.getNano() == 0 ? 0 : 1);
    }

    long secondsToNextSlot(Instant now, long rest) {
        long next = left(now, nextSlotAt);
        long all = secondsToAllSlots(now);
        return next > 0 || all == 0 ? next : 1 + (all - 1) % rest;
    }

    long secondsToAllSlots(Instant now) { return left(now, allSlotsAt); }
    double costLeft() { return slotCosts.stream().mapToDouble(Long::doubleValue).sum(); }
    double nextCost() { return slotCosts.getFirst(); }

    static OptionalLong seconds(String text) {
        long sum = 0;
        int start = 0;
        try {
            while (start < text.length()) {
                int end = start;
                while (end < text.length() && Character.isDigit(text.charAt(end))) end++;
                if (end == start || end == text.length()) return OptionalLong.empty();
                long scale = switch (text.charAt(end)) {
                    case 'd' -> 86400;
                    case 'h' -> 3600;
                    case 'm' -> 60;
                    case 's' -> 1;
                    default -> 0;
                };
                if (scale == 0) return OptionalLong.empty();
                sum = Math.addExact(sum, Math.multiplyExact(Long.parseLong(text, start, end, 10), scale));
                start = end + 1;
                while (start < text.length() && text.charAt(start) == ' ') start++;
            }
            return text.isEmpty() || text.endsWith(" ") ? OptionalLong.empty() : OptionalLong.of(sum);
        } catch (ArithmeticException | NumberFormatException invalid) {
            return OptionalLong.empty();
        }
    }

    /** The factory shows no slot costs: those saved with the same slots still hold. */
    HitmanState withCosts(HitmanState saved) {
        return saved == null || !slotCosts.isEmpty() || purchased < 0 || purchased == max || purchased != saved.purchased
                || max != saved.max ? this
                : new HitmanState(eggs, purchased, max, readAt, nextSlotAt, allSlotsAt, saved.slotCosts, claims);
    }

    static HitmanState read(Menu menu, boolean factory, Instant now, HitmanState previous) {
        var old = previous == null ? new HitmanState(-1, -1, -1, now, Optional.empty(), Optional.empty(), List.of(), 0)
                : previous;
        long eggs = old.eggs, bought = old.purchased, max = old.max, claims = old.claims;
        Instant at = old.readAt;
        var next = old.nextSlotAt;
        var all = old.allSlotsAt;
        var summary = ItemMatches.named(menu, RabbitPatterns.HITMAN_TITLE);
        if (factory && summary.isEmpty()) return previous;
        if (factory) {
            next = Optional.empty();
            all = Optional.empty();
        }
        try {
            for (String raw : summary.map(i -> i.lore()).orElse(List.of())) {
                String line = raw.strip();
                var count = HITMAN_EGGS.compiled().matcher(line);
                var slots = HITMAN_SLOTS.compiled().matcher(line);
                var one = HITMAN_SLOT_COOLDOWN.compiled().matcher(line);
                var every = HITMAN_ALL_SLOTS.compiled().matcher(line);
                if (count.matches()) {
                    eggs = Long.parseLong(count.group("eggs"));
                    claims = 0;
                    at = now;
                } else if (slots.matches()) {
                    bought = Long.parseLong(slots.group("bought"));
                    max = Long.parseLong(slots.group("max"));
                } else if (one.matches()) {
                    next = Optional.of(now.plusSeconds(seconds(one.group("time")).orElseThrow()));
                } else if (every.matches()) {
                    all = Optional.of(now.plusSeconds(seconds(every.group("time")).orElseThrow()));
                }
            }
            List<Long> costs = bought == old.purchased && max == old.max ? old.slotCosts : List.of();
            if (!factory) {
                var prices = new ArrayList<Long>();
                for (var item : menu.items()) {
                    var match = SLOT_COST.compiled().matcher(joined(item.lore()));
                    if (match.matches()) prices.add(ChocolateRead.number(match.group("coins")));
                }
                costs = prices;
            }
            if (eggs < 0 && bought < 0 && costs.isEmpty()) return previous;
            return new HitmanState(eggs, bought, max, at, next, all, bought >= 0 && bought == max ? List.of() : costs, claims);
        } catch (IllegalArgumentException | ArithmeticException | DateTimeException | NoSuchElementException invalid) {
            return previous;
        }
    }

    String encode() {
        return eggs + "|" + purchased + "|" + max + "|" + readAt + "|" + nextSlotAt.map(Instant::toString).orElse("")
                + "|" + allSlotsAt.map(Instant::toString).orElse("") + "|" + claims + "|"
                + slotCosts.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    static Optional<HitmanState> decode(String label) {
        try {
            var p = label.split("\\|", -1);
            if (p.length != 8) return Optional.empty();
            return Optional.of(new HitmanState(Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2]),
                    Instant.parse(p[3]), p[4].isEmpty() ? Optional.empty() : Optional.of(Instant.parse(p[4])),
                    p[5].isEmpty() ? Optional.empty() : Optional.of(Instant.parse(p[5])),
                    p[7].isEmpty() ? List.of() : Arrays.stream(p[7].split(",", -1)).map(Long::valueOf).toList(),
                    Long.parseLong(p[6])));
        } catch (RuntimeException invalid) {
            return Optional.empty();
        }
    }
}
