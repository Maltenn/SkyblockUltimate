package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.function.Function;

final class XpRates {
    /** Samples of a rate from the bundled table, without the player's boosts. */
    static final int BASE = -1;

    /** @param samples collections it was learned from, 0 when worked out from another form of the item, or BASE */
    record Rate(String skill, double xpPerItem, int samples) {
        boolean learned() { return samples > 0; }

        boolean base() { return samples == BASE; }
    }

    /** @param base whether a part of the totals comes from the bundled table */
    record Estimate(Map<String, Double> totals, List<String> unknown, boolean derived, boolean base) {
        boolean exact() { return unknown.isEmpty() && !derived && !base; }

        double total() {
            return totals.values().stream().mapToDouble(Double::doubleValue).sum();
        }
    }

    private static final int LIMIT = 256;
    private final Map<String, Rate> rates = new LinkedHashMap<>();

    int size() {
        return rates.size();
    }

    Optional<Rate> rate(String id) {
        return Optional.ofNullable(rates.get(id));
    }

    /** The learned rate, else that of a compacted or raw form of the same item. */
    Optional<Rate> rate(String id, Function<String, RawForm> forms) {
        Rate own = rates.get(id);
        if (own != null || rates.isEmpty()) return Optional.ofNullable(own);
        RawForm form = forms.apply(id);
        return rates.entrySet().stream()
                .filter(e -> !MinionXpTable.silent(id, e.getValue().skill()))
                .flatMap(e -> form.per(forms.apply(e.getKey())).stream()
                        .mapToObj(units -> Map.entry(e.getValue().samples(), new Rate(e.getValue().skill(),
                                worth(id, e.getKey(), units) * e.getValue().xpPerItem(), 0))))
                .max(Map.Entry.comparingByKey()).map(Map.Entry::getValue);
    }

    /** How many times the XP of one form another gives: not always as many as the recipe takes. */
    private static double worth(String id, String learned, double units) {
        var one = MinionXpTable.find(id);
        var other = MinionXpTable.find(learned).filter(r -> r.xpPerItem() > 0);
        return one.isPresent() && other.isPresent() && one.get().skill().equals(other.get().skill())
                ? one.get().xpPerItem() / other.get().xpPerItem() : units;
    }

    boolean learn(String id, String skill, long items, double xp) {
        if (items <= 0 || !valid(id) || !valid(skill)) return false;
        double sample = xp / items;
        if (!Double.isFinite(sample) || sample <= 0) return false;
        Rate old = rates.get(id);
        // Another skill than before: the game changed the item, so what was learned no longer holds.
        if (old == null || !old.skill().equals(skill)) return put(id, new Rate(skill, sample, 1));
        double mean = old.xpPerItem();
        if (old.samples() >= 2 && (sample > 10 * mean || sample < mean / 10)) return false;
        int n = Math.min(5, old.samples() + 1);
        return put(id, new Rate(skill, mean + (sample - mean) / n, n));
    }

    private boolean put(String id, Rate rate) {
        rates.put(id, rate);
        if (rates.size() > LIMIT) {
            var least = rates.entrySet().stream().min(Map.Entry.comparingByValue(
                    Comparator.comparingInt(Rate::samples))).orElseThrow();
            rates.remove(least.getKey());
        }
        return rates.containsKey(id);
    }

    Estimate estimate(Map<String, Long> stored) {
        return estimate(stored, id -> new RawForm(id, 1));
    }

    Estimate estimate(Map<String, Long> stored, Function<String, RawForm> forms) {
        return estimateWith(stored, id -> rate(id, forms));
    }

    /** An item with a rate of 0 is known to give nothing, so it changes nothing. */
    static Estimate estimateWith(Map<String, Long> stored, Function<String, Optional<Rate>> rates) {
        var totals = new TreeMap<String, Double>();
        var unknown = new ArrayList<String>();
        boolean derived = false;
        boolean base = false;
        for (var entry : stored.entrySet()) {
            Rate rate = rates.apply(entry.getKey()).orElse(null);
            if (rate == null) {
                unknown.add(entry.getKey());
                continue;
            }
            if (rate.xpPerItem() == 0) continue;
            derived |= rate.samples() == 0;
            base |= rate.base();
            totals.merge(rate.skill(), entry.getValue() * rate.xpPerItem(), Double::sum);
        }
        unknown.sort(null);
        return new Estimate(Map.copyOf(totals), List.copyOf(unknown), derived, base);
    }

    String label() {
        var data = new StringJoiner(";");
        rates.forEach((id, r) -> data.add(id + "=" + r.skill() + ":" + r.xpPerItem() + ":" + r.samples()));
        return data.toString();
    }

    private static boolean valid(String text) {
        return !text.isBlank() && !text.contains("=") && !text.contains(":") && !text.contains(";");
    }

    void restore(String label) {
        rates.clear();
        for (String entry : label.split(";")) {
            int separator = entry.indexOf('=');
            if (separator <= 0) continue;
            String id = entry.substring(0, separator);
            String[] fields = entry.substring(separator + 1).split(":", -1);
            if (fields.length != 3 || !valid(id) || !valid(fields[0])) continue;
            // Learned before patch 0.28 (2026-12-08), which moved it to Farming.
            if (id.equals("ENCHANTED_SUGAR") && fields[0].equals("Alchemy")) continue;
            try {
                double mean = Double.parseDouble(fields[1]);
                int count = Integer.parseInt(fields[2]);
                if (Double.isFinite(mean) && mean > 0 && count > 0 && count <= 5) {
                    put(id, new Rate(fields[0], mean, count));
                }
            } catch (NumberFormatException ignored) {
                // A damaged entry does not invalidate other items.
            }
        }
    }
}
