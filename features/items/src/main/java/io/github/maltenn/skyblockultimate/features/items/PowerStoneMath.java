package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.*;

import java.util.*;

final class PowerStoneMath {
    private PowerStoneMath() {}

    record Change(String key, String name, String icon, double delta, boolean unique) {}

    static double multiplier(long mp) {
        return mp <= 0 ? 0 : 29.97 * Math.pow(Math.log1p(0.0019 * mp), 1.2);
    }

    static Power rescale(Power power, long readMp, long nowMp) {
        if (readMp <= 0 || nowMp < 0 || nowMp == readMp) return power;
        return scale(power, multiplier(nowMp) / multiplier(readMp));
    }

    static Power scale(Power power, double ratio) {
        Map<String, Stat> scaled = new TreeMap<>();
        power.stats().forEach((key, s) -> scaled.put(key, new Stat(key, s.name(), s.icon(), s.amount() * ratio)));
        return new Power(power.name(), power.tier(), scaled, power.unique(), power.selectable(),
                power.locked(), power.slot());
    }

    static double amount(Power power, String key) {
        if (power == null) return 0;
        var normal = power.stats().get(key);
        var bonus = power.unique().get(key);
        return (normal == null ? 0 : normal.amount()) + (bonus == null ? 0 : bonus.amount());
    }

    // A null baseline gives the absolute list. Combine overlapping bonuses before ranking or subtracting.
    static List<Change> diff(Power a, Power b) {
        Map<String, Stat> all = new TreeMap<>();
        for (var power : new Power[]{b, a}) {
            if (power == null) continue;
            all.putAll(power.unique());
            all.putAll(power.stats());
        }
        List<Change> result = new ArrayList<>();
        all.forEach((key, stat) -> {
            double delta = amount(a, key) - amount(b, key);
            if (Math.abs(delta) > 1e-9) result.add(new Change(key, stat.name(), stat.icon(), delta,
                    a.unique().containsKey(key) || b != null && b.unique().containsKey(key)));
        });
        result.sort(Comparator.comparingDouble((Change c) -> Math.abs(c.delta())).reversed());
        return result;
    }

    static String focus(String choice, Power selected) {
        if (!choice.equals("auto")) return choice;
        if (selected == null) return "";
        return selected.stats().values().stream().max(Comparator.comparingDouble(Stat::amount))
                .map(Stat::key).orElse("");
    }

    static Optional<Power> best(Collection<Power> powers, String focus, Set<String> learned) {
        return powers.stream().filter(p -> !p.locked() && learned.contains(key(p.name())))
                .filter(p -> p.stats().containsKey(focus) || p.unique().containsKey(focus))
                .max(Comparator.comparingDouble(p -> amount(p, focus)));
    }
}
