package io.github.maltenn.skyblockultimate.core.track;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * What every tracker counted today, this week, this month and under this mayor. Only the current one of each is kept,
 * so a profile file can never hold more than four extra numbers for a counter, however long somebody plays.
 */
final class PeriodTotals {
    /** One day, week, month or term: named by its first day, so that a trip to another time zone keeps the month. */
    private static final class Bucket {
        String name = "";
        long from;
        long until;
        final Map<String, Map<String, Double>> amounts = new HashMap<>();
        final Map<String, Long> activeMillis = new HashMap<>();
    }

    private final InstantSource clock;
    private final Map<TrackPeriod, Bucket> buckets = new EnumMap<>(TrackPeriod.class);

    PeriodTotals(InstantSource clock) {
        this.clock = clock;
        for (TrackPeriod period : TrackPeriod.values()) {
            if (period != TrackPeriod.SESSION && period != TrackPeriod.TOTAL) {
                buckets.put(period, new Bucket());
            }
        }
    }

    void clear() {
        for (Bucket bucket : buckets.values()) {
            bucket.name = "";
            bucket.from = bucket.until = 0;
            bucket.amounts.clear();
            bucket.activeMillis.clear();
        }
    }

    void add(String tracker, String counter, double amount, Duration active) {
        long now = clock.millis();
        for (var entry : buckets.entrySet()) {
            Bucket bucket = current(entry.getKey(), entry.getValue(), now);
            bucket.amounts.computeIfAbsent(tracker, k -> new HashMap<>()).merge(counter, amount, Double::sum);
            if (!active.isZero()) {
                bucket.activeMillis.merge(tracker, active.toMillis(), Long::sum);
            }
        }
    }

    /** Active time without a gain. */
    void active(String tracker, Duration active) {
        long now = clock.millis();
        for (var entry : buckets.entrySet()) {
            current(entry.getKey(), entry.getValue(), now).activeMillis.merge(tracker, active.toMillis(), Long::sum);
        }
    }

    boolean remove(String tracker, String counter) {
        boolean removed = false;
        for (Bucket bucket : buckets.values()) {
            Map<String, Double> counters = bucket.amounts.get(tracker);
            removed |= counters != null && counters.remove(counter) != null;
        }
        return removed;
    }

    double amount(TrackPeriod period, String tracker, String counter) {
        Map<String, Double> counters = current(period, buckets.get(period), clock.millis()).amounts.get(tracker);
        return counters == null ? 0 : counters.getOrDefault(counter, 0.0);
    }

    Duration active(TrackPeriod period, String tracker) {
        return Duration.ofMillis(current(period, buckets.get(period), clock.millis())
                .activeMillis.getOrDefault(tracker, 0L));
    }

    /** The bucket, emptied when its time is over. */
    private static Bucket current(TrackPeriod period, Bucket bucket, long now) {
        if (now >= bucket.from && now < bucket.until) {
            return bucket;
        }
        Instant moment = Instant.ofEpochMilli(now);
        LocalDate first;
        if (period == TrackPeriod.MAYOR) {
            var term = Election.Term.at(moment);
            bucket.from = term.start().toEpochMilli();
            bucket.until = term.end().toEpochMilli();
            rename(bucket, "year " + term.year());
            return bucket;
        }
        ZoneId zone = ZoneId.systemDefault();
        LocalDate day = moment.atZone(zone).toLocalDate();
        LocalDate next;
        switch (period) {
            case WEEK -> {
                first = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                next = first.plusWeeks(1);
            }
            case MONTH -> {
                first = day.withDayOfMonth(1);
                next = first.plusMonths(1);
            }
            default -> {
                first = day;
                next = day.plusDays(1);
            }
        }
        bucket.from = first.atStartOfDay(zone).toInstant().toEpochMilli();
        bucket.until = next.atStartOfDay(zone).toInstant().toEpochMilli();
        rename(bucket, first.toString());
        return bucket;
    }

    private static void rename(Bucket bucket, String name) {
        if (!name.equals(bucket.name)) {
            bucket.name = name;
            bucket.amounts.clear();
            bucket.activeMillis.clear();
        }
    }

    JsonObject save() {
        JsonObject root = new JsonObject();
        long now = clock.millis();
        buckets.forEach((period, bucket) -> {
            current(period, bucket, now);
            JsonObject amounts = new JsonObject();
            bucket.amounts.forEach((tracker, counters) -> {
                JsonObject group = new JsonObject();
                counters.forEach(group::addProperty);
                if (!group.isEmpty()) amounts.add(tracker, group);
            });
            if (amounts.isEmpty()) {
                return;
            }
            JsonObject active = new JsonObject();
            bucket.activeMillis.forEach(active::addProperty);
            JsonObject saved = new JsonObject();
            saved.addProperty("from", bucket.name);
            saved.add("amounts", amounts);
            saved.add("active", active);
            root.add(period.id(), saved);
        });
        return root;
    }

    /** Reads what {@link #save} wrote. Anything damaged is left out; a period that is over is dropped on first use. */
    void load(JsonElement saved) {
        if (saved == null || !saved.isJsonObject()) {
            return;
        }
        buckets.forEach((period, bucket) -> {
            if (!(saved.getAsJsonObject().get(period.id()) instanceof JsonObject from)
                    || !(from.get("from") instanceof JsonPrimitive name)) {
                return;
            }
            bucket.name = name.getAsString();
            if (from.get("amounts") instanceof JsonObject amounts) {
                for (var tracker : amounts.entrySet()) {
                    if (!(tracker.getValue() instanceof JsonObject counters)) {
                        continue;
                    }
                    Map<String, Double> group = new HashMap<>();
                    for (var counter : counters.entrySet()) {
                        double value = TrackerStore.number(counter.getValue());
                        if (Double.isFinite(value)) {
                            group.put(counter.getKey(), value);
                        }
                    }
                    bucket.amounts.put(tracker.getKey(), group);
                }
            }
            if (from.get("active") instanceof JsonObject active) {
                for (var tracker : active.entrySet()) {
                    double millis = TrackerStore.number(tracker.getValue());
                    if (millis > 0 && Double.isFinite(millis)) {
                        bucket.activeMillis.put(tracker.getKey(), (long) millis);
                    }
                }
            }
        });
    }
}
