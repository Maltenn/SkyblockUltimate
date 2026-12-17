package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.TreeMap;

final class XpRates {
    record Rate(String skill, double xpPerItem, int samples) {}
    record Estimate(Map<String, Double> totals, List<String> unknown) {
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

    boolean learn(String id, String skill, long items, double xp) {
        if (items <= 0 || !valid(id) || !valid(skill)) return false;
        double sample = xp / items;
        if (!Double.isFinite(sample) || sample <= 0) return false;
        Rate old = rates.get(id);
        if (old == null) return put(id, new Rate(skill, sample, 1));
        if (!old.skill().equals(skill)) return false;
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
        var totals = new TreeMap<String, Double>();
        var unknown = new ArrayList<String>();
        stored.forEach((id, count) -> {
            Rate rate = rates.get(id);
            if (rate == null) unknown.add(id);
            else totals.merge(rate.skill(), count * rate.xpPerItem(), Double::sum);
        });
        unknown.sort(null);
        return new Estimate(Map.copyOf(totals), List.copyOf(unknown));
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
