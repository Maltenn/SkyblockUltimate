package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRead.*;

final class FactoryRank {
    private FactoryRank() {}

    record Row(Upgrade upgrade, double gain, double seconds, boolean overCap) {
        long payback() { return (long) Math.ceil(seconds); }
        long cost() { return upgrade.cost(); }
        String target() { return upgrade.target(); }
    }
    record Plan(Reading reading, List<Row> rows, int unread, boolean tower) {}
    record Ranking(Plan plan, Long balance, Row buyNow, long affordable, Long prestigeIn, Long fullIn,
                   long active, double rate, double permanent) {
        /** The soonest paid back, of those that do so before a prestige takes every upgrade away. */
        Row best() { return plan.rows.stream().filter(row -> !late(row)).findFirst().orElse(null); }
        /**
         * A prestige resets employees and upgrades. One that has not paid for itself by then only cost chocolate
         * (docs/game/guides/hoppity.md), which the shop would have taken.
         */
        boolean late(Row row) { return late(row, prestigeIn, until(row.cost())); }
        private static boolean late(Row row, Long prestigeIn, Long wait) {
            return prestigeIn != null && row.seconds + (wait == null ? 0 : wait) > prestigeIn;
        }
        Row savingFor() { return balance != null && best() != buyNow ? best() : null; }
        Long in(Row row) {
            return row == null || row.overCap ? null : until(row.cost());
        }
        /** Seconds until this much chocolate is there, 0 when it is already. */
        Long until(long cost) {
            return balance == null ? null : time(cost - balance, active, rate, permanent);
        }
        boolean soon() { return fullIn != null && fullIn < 3600; }
        boolean ready() { return Long.valueOf(0).equals(prestigeIn); }
    }

    static Plan plan(Reading r, boolean tower, long hours) {
        var rows = new ArrayList<Row>();
        int unread = 0;
        for (var u : r.upgrades()) {
            if (u.maxed() || u.kind() == Kind.OTHER || !tower && u.kind() == Kind.TOWER) continue;
            double gain = u.gain(r, hours);
            if (gain > 0) rows.add(new Row(u, gain, u.cost() / gain, r.cap() > 0 && u.cost() > r.cap()));
            else unread++;
        }
        rows.sort(Comparator.comparingDouble(Row::seconds).thenComparing(row -> row.upgrade.name()));
        return new Plan(r, List.copyOf(rows), unread, tower);
    }

    // A single charge can end during the wait. Never project recurring activations.
    private static Long time(long left, long active, double rate, double permanent) {
        if (left <= 0) return 0L;
        if (rate > 0 && left <= active * rate) return (long) Math.ceil(left / rate);
        if (permanent <= 0) return null;
        return (long) Math.ceil(active + (left - active * rate) / permanent);
    }

    static Ranking rank(Plan plan, ChocolateWallet wallet, Instant now, long minutes) {
        var r = plan.reading;
        var estimate = wallet.estimate(now, minutes);
        long age = estimate.age().getSeconds();
        boolean fresh = age <= minutes * 60;
        double rate = estimate.rate().orElse(r.base() * (r.multiplier() + r.temporary()));
        double permanent = r.temporary() == 0 ? rate : r.base() * r.multiplier();
        long active = Math.max(0, r.active() - age);
        long boosted = Math.min(age, r.active());
        long made = (long) (boosted * rate + (age - boosted) * permanent);
        Long balance = null;
        Long full = null, prestige = null;
        Row buy = null;
        long count = 0;
        if (fresh) {
            long start = wallet.reading().balance();
            balance = r.temporary() == 0 && estimate.rate().isPresent()
                    ? estimate.balance() : Math.min(Long.MAX_VALUE - start, made) + start;
            if (r.cap() > 0) {
                balance = Math.min(r.cap(), balance);
                full = time(r.cap() - balance, active, rate, permanent);
            }
            var p = r.prestige();
            if (p != null && !p.maxed()) {
                if (p.ready()) prestige = 0L;
                else if (p.needs() > 0 && p.made() >= 0)
                    prestige = time(p.needs() - p.made() - made, active, rate, permanent);
            }
            for (var row : plan.rows) {
                if (balance >= row.cost()) {
                    if (buy == null && !Ranking.late(row, prestige, 0L)) buy = row;
                    count++;
                }
            }
        }
        return new Ranking(plan, balance, buy, count, prestige, full, active, rate, permanent);
    }

    // Store raw steps so changing charge hours can re-price a saved tower without opening /cf.
    static String encode(Reading r) {
        var out = new StringJoiner("|").add("v1");
        append(out, r.multiplier(), r.base(), r.temporary(), r.active(), r.cap(), r.checked(), r.cookie());
        var p = r.prestige();
        out.add(Boolean.toString(p != null));
        if (p != null) append(out, p.slot(), p.level(), p.made(), p.needs(), p.ready(), p.maxed());
        out.add(Integer.toString(r.upgrades().size()));
        for (var u : r.upgrades()) append(out, u.slot(), u.name(), u.kind(), u.level(), u.cost(),
                u.current(), u.step(), u.hours(), u.mismatch());
        return out.toString();
    }

    private static void append(StringJoiner out, Object... fields) {
        for (Object field : fields) out.add(field.toString());
    }

    private record Fields(StringTokenizer tokens) {
        String next() { return tokens.nextToken(); }
        long whole(long min, long max) {
            long n = Long.parseLong(next());
            if (n < min || n > max) throw new IllegalArgumentException();
            return n;
        }
        double decimal() {
            double n = Double.parseDouble(next());
            if (!(n >= 0 && n < Long.MAX_VALUE)) throw new IllegalArgumentException();
            return n;
        }
        boolean flag() { return Boolean.parseBoolean(next()); }
        int slot() { return (int) whole(0, 53); }
        int level() { return (int) whole(0, 9999); }
    }

    static Optional<Reading> decode(String data) {
        try {
            var f = new Fields(new StringTokenizer(data, "|"));
            if (!f.next().equals("v1")) return Optional.empty();
            double m = f.decimal(), b = f.decimal(), temporary = f.decimal();
            long active = f.whole(0, 86400), cap = f.whole(0, Long.MAX_VALUE);
            boolean checked = f.flag(), cookie = f.flag();
            Prestige p = f.flag() ? new Prestige(f.slot(), f.level(), f.whole(-1, Long.MAX_VALUE),
                    f.whole(0, Long.MAX_VALUE), f.flag(), f.flag()) : null;
            var upgrades = new ArrayList<Upgrade>();
            long count = f.whole(0, 54);
            for (int i = 0; i < count; i++) {
                int slot = f.slot();
                String name = f.next();
                if (name.isBlank() || name.length() > 80 || name.chars().anyMatch(Character::isISOControl))
                    return Optional.empty();
                upgrades.add(new Upgrade(slot, name, Kind.valueOf(f.next()), f.level(), f.whole(0, Long.MAX_VALUE),
                        f.decimal(), f.decimal(), f.decimal(), f.flag()));
            }
            var r = new Reading(List.copyOf(upgrades), m, b, temporary, active, cap, p, checked, cookie);
            return encode(r).equals(data) ? Optional.of(r) : Optional.empty();
        } catch (RuntimeException malformed) {
            return Optional.empty();
        }
    }
}
