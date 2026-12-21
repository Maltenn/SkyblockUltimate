package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;
import java.util.stream.Collectors;

/** Session offers, allocated afresh in the last known queue order on each input change. */
final class VisitorStockBook {
    record Row(String name, long need, long have, String flag, String shared, double cost) {
        long missing() { return Math.max(0, need - have); }
    }
    record Visitor(String name, List<Row> rows, boolean stale, boolean skipped) {
        boolean ready() { return !skipped && rows.stream().allMatch(r -> r.missing() == 0); }
    }
    record Result(Map<String, Visitor> visitors, List<Row> shopping, List<String> skipped,
                  int unread, List<String> alerts, boolean allCovered) {
        long covered() { return visitors.values().stream().filter(Visitor::ready).count(); }
        long items() { return shopping.stream().mapToLong(Row::missing).sum(); }
        double cost() { return shopping.stream().mapToDouble(Row::cost).filter(c -> c >= 0).sum(); }
        boolean complete() { return unread == 0 && shopping.stream().noneMatch(r -> r.cost < 0); }
    }

    private static final class Offer {
        final VisitorOffer value;
        boolean stale;
        boolean first = true;
        boolean reliable;
        long lastAlert = -1;

        Offer(VisitorOffer value) { this.value = value; }
    }

    private final Map<String, Offer> offers = new LinkedHashMap<>();
    private final Set<String> queue = new LinkedHashSet<>();
    private String last;
    private boolean hadMissing;

    boolean empty() { return offers.isEmpty(); }

    void names(Optional<String> names) {
        if (names.isEmpty()) return;
        queue.clear();
        for (String part : names.get().split(",")) {
            String name = clean(part);
            if (!name.isBlank()) queue.add(name);
        }
        offers.keySet().retainAll(queue);
        if (!offers.containsKey(last)) last = null;
        if (empty()) hadMissing = false;
    }

    private static String clean(String name) {
        return GardenTab.name(VisitorOffer.uncharm(name.strip()));
    }

    void partial() {
        if (last != null) offers.get(last).stale = true;
    }

    String read(VisitorOffer value) {
        String name = clean(value.name());
        var requests = value.requests().stream().filter(i -> i.count() > 0 && !i.name().isBlank()).toList();
        if (name.isBlank() || requests.isEmpty()) return null;
        var next = new VisitorOffer(name, requests, value.rewards(), value.brass());
        // Bound the whole queue so every subset, alias group and missing total also fits.
        try {
            long total = 0;
            for (var entry : offers.entrySet()) {
                if (!entry.getKey().equals(name)) {
                    for (var item : entry.getValue().value.requests()) total = Math.addExact(total, item.count());
                }
            }
            for (var item : requests) total = Math.addExact(total, item.count());
        } catch (ArithmeticException overflow) {
            offers.remove(name);
            last = null;
            return null;
        }
        Offer old = offers.get(name);
        if (old == null || !old.value.equals(next)) offers.put(name, new Offer(next));
        else old.stale = false;
        last = name;
        return name;
    }

    private static String byName(String name) { return "name:" + name.toLowerCase(Locale.ROOT); }

    static Map<String, Long> count(InventorySnapshot snapshot) {
        Map<String, Long> counts = new HashMap<>();
        for (var item : snapshot.slots().values()) {
            if (item.count() <= 0) continue;
            if (!item.id().isBlank()) counts.merge(item.id(), (long) item.count(), Math::addExact);
            if (!item.name().isBlank()) {
                counts.merge(byName(item.name()), (long) item.count(), Math::addExact);
                if (item.id().isBlank()) counts.merge("unresolved:" + byName(item.name()),
                        (long) item.count(), Math::addExact);
            }
        }
        return counts;
    }

    private static final class Supply {
        final String name;
        final long inventory;
        final long have;
        final String flag;
        final double price;
        long need;
        String first = "";

        Supply(String key, String name, Map<String, Long> counts, SackStock sacks, long now,
               long hours, Prices prices, boolean order) {
            this.name = name;
            String fallback = byName(name);
            inventory = counts.containsKey(key) && !key.equals(fallback)
                    ? counts.get(key) + counts.getOrDefault("unresolved:" + fallback, 0L)
                    : counts.getOrDefault(fallback, 0L);
            var entry = sacks.forItem(key).or(() -> sacks.forName(name)).orElse(null);
            long amount = entry == null ? 0 : Math.max(0, entry.amount());
            have = amount > Long.MAX_VALUE - inventory ? Long.MAX_VALUE : inventory + amount;
            if (entry == null || entry.readMillis() < 0) flag = "Sacks not read";
            else if (now - entry.readMillis() > hours * 3600000L)
                flag = "Sacks " + (now - entry.readMillis()) / 3600000L + "h old";
            else flag = entry.exact() ? "" : "Sacks estimated";
            price = key.startsWith("name:") ? -1
                    : (order ? prices.bazaarSell(key) : prices.bazaarBuy(key)).orElse(-1);
        }

        Row row(long requested, long reserved) {
            long left = Math.max(0, have - reserved);
            return new Row(name, requested, left, flag, reserved == 0 ? "" : first,
                    price > 0 ? price * Math.max(0, requested - left) : -1);
        }
    }

    Result calculate(Map<String, Long> inventory, SackStock sacks, Prices prices, boolean order,
                     long now, long hours, String skip) {
        var excluded = Arrays.stream(skip.split(",")).map(VisitorStockBook::clean)
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        var names = new LinkedHashSet<>(queue);
        names.addAll(offers.keySet());
        var supplies = new LinkedHashMap<String, Supply>();
        var visitors = new LinkedHashMap<String, Visitor>();
        var alerts = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        int unread = 0;
        boolean reliable = true;
        for (String name : names) {
            var offer = offers.get(name);
            if (excluded.contains(name.toLowerCase(Locale.ROOT))) {
                skipped.add(name);
                if (offer != null) visitors.put(name, new Visitor(name, List.of(), false, true));
                continue;
            }
            if (offer == null) {
                unread++;
                continue;
            }
            var requests = new LinkedHashMap<Supply, Long>();
            for (var item : offer.value.requests()) {
                String key = prices.idForName(item.name()).orElseGet(() -> byName(item.name()));
                var supply = supplies.computeIfAbsent(key, id ->
                        new Supply(id, item.name(), inventory, sacks, now, hours, prices, order));
                requests.merge(supply, item.count(), Math::addExact);
            }
            var rows = new ArrayList<Row>();
            boolean certain = !offer.stale;
            for (var request : requests.entrySet()) {
                var supply = request.getKey();
                rows.add(supply.row(request.getValue(), supply.need));
                if (supply.need == 0) supply.first = name;
                supply.need = Math.addExact(supply.need, request.getValue());
                certain &= supply.inventory >= supply.need || supply.flag.isEmpty();
            }
            var visitor = new Visitor(name, List.copyOf(rows), offer.stale, false);
            visitors.put(name, visitor);
            certain &= visitor.ready();
            reliable &= certain;
            if (certain && !offer.reliable && !offer.first
                    && (offer.lastAlert < 0 || now - offer.lastAlert >= 5000)) {
                alerts.add(name);
                offer.lastAlert = now;
            }
            offer.first = false;
            offer.reliable = certain;
        }
        var shopping = supplies.values().stream().map(s -> s.row(s.need, 0)).filter(r -> r.missing() > 0)
                .sorted(Comparator.comparingDouble(Row::cost).reversed().thenComparing(Row::name)).toList();
        boolean all = hadMissing && reliable && unread == 0 && !alerts.isEmpty();
        hadMissing = !shopping.isEmpty();
        return new Result(Map.copyOf(visitors), shopping, List.copyOf(skipped), unread, List.copyOf(alerts), all);
    }
}
