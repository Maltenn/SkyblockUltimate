package io.github.maltenn.skyblockultimate.features.combat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

record DragonLedger(Store store) {
    interface Store {
        long total(String key);
        long session(String key);
        void add(String key, long amount);
        Optional<String> label(String key);
        void setLabel(String key, String text);
    }

    record Result(DragonKind kind, long place, double damage, long weight, long eyes,
                  long cost, long loot, boolean partial, boolean late, boolean unpriced) {
        long profit() { return loot - cost; }

        String encode() {
            return "1," + kind + "," + place + "," + damage + "," + weight + "," + eyes + "," + cost
                    + "," + loot + "," + (partial ? 1 : 0) + (late ? 1 : 0) + (unpriced ? 1 : 0);
        }

        static Optional<Result> decode(String text) {
            String[] p = text.split(",", -1);
            if (p.length != 9 || !p[0].equals("1") || p[8].length() != 3
                    || !p[8].chars().allMatch(c -> c == '0' || c == '1')) return Optional.empty();
            try {
                var r = new Result(DragonKind.valueOf(p[1]), Long.parseLong(p[2]), Double.parseDouble(p[3]),
                        Long.parseLong(p[4]), Long.parseLong(p[5]), Long.parseLong(p[6]), Long.parseLong(p[7]),
                        p[8].charAt(0) == '1', p[8].charAt(1) == '1', p[8].charAt(2) == '1');
                if (!Double.isFinite(r.damage) || r.damage < 0 || r.place < 0 || r.weight < 0
                        || r.eyes < 0 || r.eyes > 8 || r.cost < 0 || r.loot < 0) return Optional.empty();
                return Optional.of(r);
            } catch (IllegalArgumentException bad) {
                return Optional.empty();
            }
        }
    }

    List<Result> recent() {
        var list = new ArrayList<Result>();
        for (String entry : store.label("recent").orElse("").split(";")) {
            Result.decode(entry).ifPresent(list::add);
            if (list.size() == 10) break;
        }
        return list;
    }

    /** The middle place of the last fights, or 0 with fewer than three of them. The worse one of two middles. */
    long usualPlace() {
        long[] places = recent().stream().mapToLong(Result::place).filter(place -> place > 0).sorted().toArray();
        return places.length < 3 ? 0 : places[places.length / 2];
    }

    long best(String key, long fallback) {
        try {
            return store.label(key).map(Long::parseLong).orElse(fallback);
        } catch (NumberFormatException bad) {
            return fallback;
        }
    }

    record Stats(long fights, long profit, long counted, long seconds, long paid, long paidProfit) {
        long average() { return counted == 0 ? 0 : Math.round((double) profit / counted); }
        long rate() { return seconds < 20 ? 0 : Math.round(profit * 3600.0 / seconds); }
    }

    Stats stats(boolean session) {
        java.util.function.ToLongFunction<String> read = session ? store::session : store::total;
        return new Stats(read.applyAsLong("fights"), read.applyAsLong("profit"), read.applyAsLong("counted"),
                read.applyAsLong("counted_seconds"), read.applyAsLong("fights_eyes"), read.applyAsLong("profit_eyes"));
    }

    Result book(DragonFight f, boolean countFree) {
        if (f.booked || !f.participant()) return null;
        f.booked = true;
        var r = new Result(f.kind, f.place, f.damage, f.weight().minimum() ? 0 : f.weight().total(),
                f.eyes, f.cost(), f.loot(), !f.reasons().isEmpty(), f.late, f.unpriced());
        String bucket = "kind." + f.kind.id();
        long seconds = f.down == null ? 0 : Math.max(0, Duration.between(f.start, f.down).toSeconds());
        store.add("fights", 1);
        store.add(bucket, 1);
        store.add("seconds", seconds);
        store.add("eyes", f.eyes);
        store.add("eye_coins", f.cost());
        for (var item : f.entries) {
            store.add("item." + item.id(), item.count());
            String part = switch (item.id()) {
                case "ESSENCE_DRAGON" -> "essence_coins";
                case "CRYSTAL_FRAGMENT", "REMNANT_OF_THE_EYE" -> "fight_coins";
                default -> "loot_coins";
            };
            store.add(part, item.coins());
        }
        if (f.eyes > 0) {
            store.add("fights_eyes", 1);
            store.add("profit_eyes", r.profit());
        }
        if (countFree || f.eyes > 0) {
            store.add("counted", 1);
            store.add("counted_seconds", seconds);
            store.add("profit", r.profit());
            store.add(bucket + ".profit", r.profit());
            if (r.profit() > best("best_profit", Long.MIN_VALUE))
                store.setLabel("best_profit", Long.toString(r.profit()));
        }
        if (r.place > 0 && r.place < best("best_place", Long.MAX_VALUE))
            store.setLabel("best_place", Long.toString(r.place));
        if (r.weight > best("best_weight", 0)) store.setLabel("best_weight", Long.toString(r.weight));
        var list = recent();
        list.addFirst(r);
        store.setLabel("recent", list.stream().limit(10).map(Result::encode).collect(Collectors.joining(";")));
        return r;
    }
}
