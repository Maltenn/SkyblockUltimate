package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

/** One profile's cached quotes. Persistence and the observation queue live in the feature. */
final class MotesPricer {
    static final String TRANSFERRED = "rift_transferred"; // Unverified until a hub transfer is recorded.
    private final Prices prices;
    private final Map<String, Double> bases = new HashMap<>();
    private double learned = Double.NaN;
    private double candidate = Double.NaN;
    private boolean learn = true;
    private double manual;

    MotesPricer(Prices prices) {
        this.prices = prices;
    }

    void configure(boolean enabled, double percent) {
        if (learn != enabled) candidate = Double.NaN;
        learn = enabled;
        manual = percent >= 0 && percent <= 100 ? percent / 100 : 0;
    }

    double bonus() {
        return learn && Double.isFinite(learned) ? learned : manual;
    }

    static boolean transferred(SkyblockItem item) {
        if (item == null) return false;
        Object flag = item.attributes().get(TRANSFERRED);
        return Boolean.TRUE.equals(flag) || flag instanceof Number n && n.intValue() != 0
                || "true".equalsIgnoreCase(String.valueOf(flag)) || "1".equals(flag);
    }

    double unit(String id) {
        return valid(id) ? unit(id, prices.motesSell(id)) : 0;
    }

    double unit(String id, OptionalDouble list) {
        if (!valid(id)) return 0;
        double base = list.isPresent() ? list.getAsDouble() : bases.getOrDefault(id.toUpperCase(Locale.ROOT), 0d);
        double result = base * (1 + bonus());
        return positive(result) ? result : 0;
    }

    double stack(SkyblockItem item) {
        if (item == null || item.count() <= 0 || transferred(item)) return 0;
        double result = unit(item.id()) * item.count();
        return positive(result) ? result : 0;
    }

    /** True only for a newly confirmed bonus, including a confirmed zero. */
    boolean observe(String id, int count, double shown, OptionalDouble listBase) {
        if (!valid(id) || count <= 0 || !positive(shown) || listBase == null) return false;
        if (listBase.isEmpty()) {
            double base = shown / count / (1 + bonus());
            if (positive(base)) bases.put(id.toUpperCase(Locale.ROOT), base);
            return false;
        }
        if (!learn || !positive(listBase.getAsDouble())) return false;
        double ratio = shown / (listBase.getAsDouble() * count) - 1;
        if (!(ratio >= 0 && ratio <= 1)) {
            candidate = Double.NaN;
            return false;
        }
        boolean confirmed = Math.abs(candidate - ratio) <= 0.005 + 1e-12;
        candidate = ratio;
        if (!confirmed || Math.abs(learned - ratio) < 1e-12) return false;
        learned = ratio;
        return true;
    }

    Map<String, Double> bases() {
        return Map.copyOf(bases);
    }

    void restore(String key, String value) {
        if (key == null || value == null) return;
        try {
            double number = Double.parseDouble(value);
            if ("bonus".equals(key) && number >= 0 && number <= 1) learned = number;
            if (key.startsWith("base.") && valid(key.substring(5)) && positive(number))
                bases.put(key.substring(5), number);
        } catch (NumberFormatException ignored) {
            // Leave a damaged label out of the cache.
        }
    }

    private static boolean valid(String id) {
        return id != null && !id.isBlank() && id.indexOf(',') < 0;
    }

    private static boolean positive(double value) {
        return value > 0 && Double.isFinite(value);
    }
}
