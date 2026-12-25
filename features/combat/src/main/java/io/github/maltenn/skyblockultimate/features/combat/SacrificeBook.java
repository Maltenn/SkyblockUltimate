package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

/** Store event-time values so later market changes cannot rewrite past results. */
final class SacrificeBook {
    private final Tracker store;
    private final Prices prices;
    private final Map<String, String> ids = new HashMap<>();
    private long version = -1;

    SacrificeBook(Tracker store, Prices prices) {
        this.store = store;
        this.prices = prices;
    }

    // idForName picks the first duplicate. Reject ties, and never guess from a shorter suffix.
    private OptionalDouble worth(String name) {
        if (version != prices.catalogVersion()) {
            ids.clear();
            prices.itemNames().forEach((id, display) ->
                    ids.merge(display.toLowerCase(Locale.ROOT), id, (a, b) -> ""));
            version = prices.catalogVersion();
        }
        String id = ids.get(name.toLowerCase(Locale.ROOT));
        return id == null || id.isEmpty() ? OptionalDouble.empty() : prices.worthOf(id);
    }

    // Tracker enumerates session keys only. Keep an index for the all-time breakdown.
    private void remember(String index, String name) {
        String names = store.label(index).orElse("");
        if (names.lines().noneMatch(name::equals)) {
            store.setLabel(index, names.isEmpty() ? name : names + "\n" + name);
        }
    }

    void sacrifice(String item, long essence) {
        remember("items", item);
        store.setLabel("last", item);
        store.replace("last_essence", essence);
        store.removeLabel("last_missing");
        store.replace("last_net", 0);
        add(item, "count", 1);
        add(item, "essence", essence);
        var cost = worth(item);
        var unit = prices.worthOf("ESSENCE_DRAGON");
        if (cost.isEmpty()) missing(item, item);
        if (unit.isEmpty()) missing(item, "Dragon Essence");
        if (cost.isPresent() && unit.isPresent()) {
            credit(item, essence * unit.getAsDouble() - cost.getAsDouble());
        }
    }

    void bonus(String name, long amount, boolean linked) {
        remember("loot", name);
        store.add("loot:" + name, amount);
        var unit = worth(name);
        if (unit.isEmpty()) store.add("unpriced:" + name, amount);
        if (!linked) return;
        String item = last();
        if (unit.isEmpty()) missing(item, name);
        else credit(item, amount * unit.getAsDouble());
    }

    /** What the altar gave for this item so far, on average. */
    OptionalDouble average(String item) {
        double count = store.total("count:" + item);
        return count > 0 ? OptionalDouble.of(store.total("essence:" + item) / count) : OptionalDouble.empty();
    }

    private void add(String item, String key, double amount) {
        store.add(key, amount);
        store.add(key + ":" + item, amount);
    }

    private void missing(String item, String name) {
        store.setLabel("last_missing", store.label("last_missing").map(s -> s + ", ").orElse("") + name);
        add(item, "missing", 1);
        if (name.equals("Dragon Essence")) store.add("unpriced_essence", 1);
    }

    private void credit(String item, double amount) {
        add(item, "net", amount);
        store.replace("last_net", store.total("last_net") + amount);
    }

    String last() { return store.label("last").orElse(""); }
    String missing() { return store.label("last_missing").orElse(""); }
    long lastEssence() { return Math.round(store.total("last_essence")); }
    OptionalDouble lastNet() {
        return lastEssence() > 0 && missing().isEmpty()
                ? OptionalDouble.of(store.total("last_net")) : OptionalDouble.empty();
    }

    double rate() { return store.perHour("count"); }

    record Stats(String name, long count, long essence, OptionalDouble net) {}

    double read(String key, boolean session) {
        return session ? store.session(key) : store.total(key);
    }

    Stats stats(String name, boolean session) {
        String suffix = name.isEmpty() ? "" : ":" + name;
        long count = Math.round(read("count" + suffix, session));
        var net = count > 0 && read("missing" + suffix, session) == 0
                ? OptionalDouble.of(read("net" + suffix, session)) : OptionalDouble.empty();
        return new Stats(name, count, Math.round(read("essence" + suffix, session)), net);
    }

    List<String> names(String index) {
        return store.label(index).orElse("").lines().filter(s -> !s.isBlank()).toList();
    }

    List<Stats> top(boolean session) {
        return names("items").stream().map(name -> stats(name, session)).filter(s -> s.count() > 0)
                .sorted(Comparator.comparingLong(Stats::count).reversed().thenComparing(Stats::name))
                .limit(5).toList();
    }
}
