package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.OrderBook.HOUR;

import io.github.maltenn.skyblockultimate.features.items.DepthBook.Depth;
import java.util.Optional;
import java.util.OptionalDouble;

/** The caller selects depth by product id. All times are milliseconds. */
final class FillModel {
    private FillModel() {}

    enum Status { READ, LIKELY_FILLED, FILLING, QUEUED, UNKNOWN }
    record Input(boolean buy, double price, long amount, long knownFilled, long knownAt, OptionalDouble best,
                 long bestAt, long placedAt, Optional<Depth> depth, OptionalDouble ratePerHour, long tiedSince,
                 Tuning tuning) {}
    record Tuning(long freshMillis, double rateLow, double rateHigh, long depthMaxMillis) {}
    record Estimate(Status status, long low, long high, long aheadLow, long aheadHigh,
                    long etaLowMillis, long etaHighMillis) {
        Estimate(Status status, long value) { this(status, value, value, -1, -1, -1, -1); }
    }

    static Estimate estimate(Input in, long now) {
        long known = in.knownFilled;
        double rate = in.ratePerHour.orElse(0);
        var unknown = new Estimate(Status.UNKNOWN, known);
        if (in.amount <= 0 || known < 0 || in.price <= 0 || !Double.isFinite(in.price)
                || !Double.isFinite(rate) || rate < 0 || now < in.placedAt || now < in.knownAt
                || now < in.bestAt || now < in.tiedSince) return unknown;
        if (known >= in.amount || in.knownAt > 0 && now - in.knownAt <= in.tuning.freshMillis
                && in.knownAt >= in.bestAt) return new Estimate(Status.READ, known);
        double best = in.best.orElse(0);
        if (!Double.isFinite(best) || best <= 0 || in.bestAt <= Math.max(in.placedAt, in.knownAt)) return unknown;
        double gap = in.buy ? best - in.price : in.price - best;
        if (gap < -1e-9) return new Estimate(Status.LIKELY_FILLED, in.amount);

        boolean tied = gap <= 1e-9;
        var depth = in.depth.filter(d -> d.buySide() == in.buy && d.at() > in.placedAt
                && d.at() <= now && now - d.at() <= in.tuning.depthMaxMillis);
        long aheadLow = tied ? (depth.isPresent() ? 0 : -1)
                : depth.map(d -> d.amountBetter(in.price)).orElse(1L);
        long remaining = in.amount - known;
        long aheadHigh = depth.filter(d -> tied || d.covers(in.price))
                .map(d -> DepthBook.sum(aheadLow, Math.max(0, d.amountAt(in.price) - remaining))).orElse(-1L);
        Status status = tied ? Status.FILLING : Status.QUEUED;
        if (rate == 0) return new Estimate(status, known, in.amount, aheadLow, aheadHigh, -1, -1);

        double hours = (now - Math.max(in.knownAt, tied ? in.tiedSince : in.placedAt)) / (double) HOUR;
        double slow = rate * in.tuning.rateLow;
        double fast = rate * in.tuning.rateHigh;
        long high = known + Math.clamp((long) (fast * hours - Math.max(0, aheadLow)), 0L, remaining);
        long low = !tied || aheadHigh < 0 ? known
                : known + Math.clamp((long) (slow * hours - aheadHigh), 0L, high - known);
        long soon = Math.round((Math.max(0, aheadLow) + (double) (in.amount - high)) * HOUR / fast);
        long late = aheadHigh < 0 ? -1 : Math.round((aheadHigh + (double) (in.amount - low)) * HOUR / slow);
        return new Estimate(status, low, high, aheadLow, aheadHigh, soon, late);
    }
}
