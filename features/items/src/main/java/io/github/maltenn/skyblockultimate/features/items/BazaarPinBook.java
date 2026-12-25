package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalDouble;

/** The pinned Bazaar products, product ids with commas between, also as the list behind the editor. */
final class BazaarPinBook implements EditList {
    static final int LIMIT = 12;
    private final Settings settings;
    private final Prices prices;

    BazaarPinBook(Settings settings, Prices prices) {
        this.settings = settings;
        this.prices = prices;
    }

    static List<String> parse(String text) {
        var ids = new LinkedHashSet<String>();
        for (String part : text.split(",")) {
            String id = part.strip();
            if (id.matches("[A-Z0-9_:;]{1,80}") && ids.size() < LIMIT) ids.add(id);
        }
        return List.copyOf(ids);
    }

    List<String> ids() { return parse(settings.get(BazaarPins.LIST)); }

    private void save(List<String> ids) { settings.set(BazaarPins.LIST, String.join(",", ids)); }

    boolean pinned(String id) { return ids().contains(id); }

    /** Pins it, or takes the pin away. False when the list is full. */
    boolean toggle(String id) {
        var ids = new ArrayList<>(ids());
        if (!ids.remove(id)) {
            if (ids.size() >= LIMIT) return false;
            ids.add(id);
        }
        save(ids);
        return true;
    }

    /** How far today's price is from the first one we saw in the last day, in percent; empty with too few samples. */
    static OptionalDouble change(List<PricePoint> day, double now) {
        if (day.size() < 6 || !(now > 0)) return OptionalDouble.empty();
        for (PricePoint point : day) {
            if (point.buy() > 0) return OptionalDouble.of((now - point.buy()) / point.buy() * 100);
        }
        return OptionalDouble.empty();
    }

    static String percent(double change) {
        long whole = Math.round(change);
        return whole == 0 ? "±0%" : (whole > 0 ? "+" : "−") + Math.abs(whole) + "%";
    }

    static OptionalDouble change(String id, Prices prices) {
        return change(prices.bazaarHistory(id, Duration.ofDays(1)), prices.bazaarBuy(id).orElse(0));
    }

    /** The time {@link #change} speaks of: we only have samples from while the player was on, so it can be one hour. */
    String since(String id, Instant now) {
        long minutes = prices.bazaarHistory(id, Duration.ofDays(1)).stream().filter(point -> point.buy() > 0).findFirst()
                .map(point -> Duration.between(point.at(), now).toMinutes()).orElse(0L);
        if (minutes >= 18 * 60) return "Since yesterday";
        return "In the last " + (minutes >= 60 ? minutes / 60 + "h" : Math.max(1, minutes) + "m");
    }

    @Override public String title() { return "Pinned products"; }
    @Override public String hint() { return "Open a product in the Bazaar and click Pin."; }

    @Override public List<Entry> entries() {
        return ids().stream().map(id -> {
            var buy = prices.bazaarBuy(id);
            return new Entry(id, AlertList.name(id, prices), buy.isPresent() ? "Buy now " + Format.coins(buy.getAsDouble())
                    : "No price yet", "", true, 0, id, true, List.of());
        }).toList();
    }

    @Override public void set(String id, String field, String value) {}

    @Override public void remove(String id) {
        var ids = new ArrayList<>(ids());
        if (ids.remove(id)) save(ids);
    }

    @Override public boolean ordered() { return true; }

    @Override public String move(String id, int by) {
        var ids = new ArrayList<>(ids());
        int at = ids.indexOf(id);
        int to = at + Integer.signum(by);
        if (at < 0 || to < 0 || to >= ids.size()) return id;
        ids.set(at, ids.get(to));
        ids.set(to, id);
        save(ids);
        return id;
    }
}
