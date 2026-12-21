package io.github.maltenn.skyblockultimate.features.items;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** One UTC ledger. Keep fractional prices until publishing whole-coin values. */
final class BazaarLimitDay {
    enum Crossing { NONE, NEAR, REACHED }

    record Snapshot(double bought, double sold, long trades, double uncounted, long seconds) {
        double total() {
            return bought + sold;
        }
    }

    private LocalDate day;
    private double bought, sold, uncounted;
    private long trades;
    private boolean warned, reached;

    boolean roll(Instant now) {
        LocalDate today = LocalDate.ofInstant(now, ZoneOffset.UTC);
        if (day != null && !today.isAfter(day)) return false;
        day = today;
        bought = sold = uncounted = 0;
        trades = 0;
        warned = reached = false;
        return true;
    }

    Snapshot read(Instant now) {
        roll(now);
        long reset = day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        return new Snapshot(bought, sold, trades, uncounted, reset - now.getEpochSecond());
    }

    double add(Instant now, boolean buy, double coins) {
        roll(now);
        if (!Double.isFinite(coins) || coins <= 0) return 0;
        double counted = Math.min(coins, Integer.MAX_VALUE);
        if (buy) bought += counted;
        else sold += counted;
        trades++;
        uncounted += coins - counted;
        return counted;
    }

    void include(Instant now, Snapshot pending) {
        roll(now);
        bought += pending.bought();
        sold += pending.sold();
        trades += pending.trades();
        uncounted += pending.uncounted();
    }

    Crossing check(Instant now, long limit, long warning, boolean raised) {
        roll(now);
        double total = bought + sold;
        boolean near = warning > 0 && total >= limit * warning / 100.0;
        if (raised) {
            if (total < limit) reached = false;
            if (!near) warned = false;
        }
        if (total >= limit && !reached) {
            reached = warned = true;
            return Crossing.REACHED;
        }
        if (near && !warned) {
            warned = true;
            return Crossing.NEAR;
        }
        return Crossing.NONE;
    }

    String encode(Instant now) {
        roll(now);
        return day + "|" + bought + "|" + sold + "|" + trades + "|" + uncounted + "|"
                + (reached ? 2 : warned ? 1 : 0);
    }

    static BazaarLimitDay load(Instant now, String label) {
        var result = new BazaarLimitDay();
        result.roll(now);
        String[] fields = label.split("\\|", 7);
        if (fields.length < 6 || !result.day.toString().equals(fields[0])) return result;
        try {
            double buy = Double.parseDouble(fields[1]);
            double sell = Double.parseDouble(fields[2]);
            long count = Long.parseLong(fields[3]);
            double excess = Double.parseDouble(fields[4]);
            int stage = Integer.parseInt(fields[5]);
            if (!Double.isFinite(buy + sell + excess) || buy < 0 || sell < 0 || excess < 0
                    || count <= 0 || buy + sell <= 0 || buy + sell > count * (double) Integer.MAX_VALUE
                    || stage < 0 || stage > 2) return result;
            result.include(now, new Snapshot(buy, sell, count, excess, 0));
            result.warned = stage >= 1;
            result.reached = stage == 2;
        } catch (NumberFormatException ignored) {
            // A damaged field invalidates the entire day.
        }
        return result;
    }
}
