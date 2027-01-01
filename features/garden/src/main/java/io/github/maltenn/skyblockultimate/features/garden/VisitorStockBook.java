package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.RecipePlan;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import java.util.*;
import java.util.stream.Collectors;

/** Session offers, allocated afresh in the last known queue order on each input change. */
final class VisitorStockBook {
    record Row(String name, long need, long have, String flag, String shared, double cost,
               boolean trusted, RecipePlan plan, String requirement) {
        Row(String name, long need, long have, String flag, String shared, double cost) {
            this(name, need, have, flag, shared, cost, true, null, "");
        }

        boolean crafting() { return plan != null && !plan.crafts().isEmpty(); }
        Row planned(RecipePlan value, String reason) {
            return new Row(name, need, have, flag, shared, cost, trusted, value, reason);
        }
        long missing() { return Math.max(0, need - have); }
    }
    record Visitor(String name, List<Row> rows, boolean stale, boolean skipped) {
        boolean craftable() {
            return !stale && rows.stream().anyMatch(Row::crafting)
                    && rows.stream().allMatch(r -> r.trusted && (r.missing() == 0 || r.crafting() && r.plan.craftableNow()));
        }
        boolean ready() { return !skipped && rows.stream().allMatch(r -> r.missing() == 0); }
    }
    /** @param unopened the waiting visitors whose offer has not been read, by name */
    record Result(Map<String, Visitor> visitors, List<Row> shopping, List<String> skipped,
                  List<String> unopened, List<String> alerts, boolean allCovered, Map<String, Long> raw) {
        int unread() { return unopened.size(); }

        double craftCost() {
            if (unread() > 0) return -1;
            double total = 0;
            boolean crafting = false;
            for (var visitor : visitors.values()) {
                if (visitor.stale) return -1;
                for (var row : visitor.rows) {
                    if (row.missing() == 0) continue;
                    if (row.plan == null || row.plan.craftCost() < 0) return -1;
                    crafting |= row.crafting();
                    total += row.plan.craftCost();
                }
            }
            return crafting ? total : -1;
        }
        long covered() { return visitors.values().stream().filter(Visitor::ready).count(); }
        long items() { return shopping.stream().mapToLong(Row::missing).sum(); }
        double cost() { return shopping.stream().mapToDouble(Row::cost).filter(c -> c >= 0).sum(); }
        boolean complete() { return unread() == 0 && shopping.stream().noneMatch(r -> r.cost < 0); }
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

    /** Takes the next stock reading as given, without an alert. */
    void baseline() { offers.values().forEach(offer -> offer.first = true); }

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

    static String byName(String name) { return "name:" + name.toLowerCase(Locale.ROOT); }

    private static final int SLOTS = 36;

    /** Whether both snapshots {@link #count} the same, slot by slot. */
    static boolean sameCounts(InventorySnapshot a, InventorySnapshot b) {
        for (int slot = 0; slot < SLOTS; slot++) {
            var old = a.slots().get(slot);
            var item = b.slots().get(slot);
            if (old == item) continue;
            if (old == null || item == null || old.count() != item.count() || !old.id().equals(item.id())
                    || !old.name().equals(item.name())) return false;
        }
        return true;
    }

    /** @param names gives {@link #byName} */
    static Map<String, Long> count(InventorySnapshot snapshot, TextMemo<String> names) {
        Map<String, Long> counts = new HashMap<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            var item = snapshot.slots().get(slot);
            if (item == null || item.count() <= 0) continue;
            if (!item.id().isBlank()) counts.merge(item.id(), (long) item.count(), Math::addExact);
            if (!item.name().isBlank()) {
                String key = names.get(item.name());
                counts.merge(key, (long) item.count(), Math::addExact);
                if (item.id().isBlank()) counts.merge("unresolved:" + key,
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
            if (entry == null || entry.readMillis() < 0) flag = VisitorStockCard.NO_SACKS;
            else if (now - entry.readMillis() > hours * 3600000L)
                flag = "Sacks " + (now - entry.readMillis()) / 3600000L + "h old";
            else flag = entry.exact() ? "" : "Sack count is an estimate";
            price = key.startsWith("name:") ? -1 : cost(prices, key, order);
        }

        Row row(long requested, long reserved) {
            long left = Math.max(0, have - reserved);
            return new Row(name, requested, left, flag, reserved == 0 ? "" : first,
                    price > 0 ? price * Math.max(0, requested - left) : -1,
                    flag.isEmpty() || Math.max(0, inventory - reserved) >= Math.min(requested, left), null, "");
        }
    }

    Result calculate(Map<String, Long> inventory, SackStock sacks, Prices prices, boolean order,
                     long now, long hours, String skip) {
        return calculate(inventory, sacks, prices, order, now, hours, skip, null, 0);
    }

    Result calculate(Map<String, Long> inventory, SackStock sacks, Prices prices, boolean order,
                     long now, long hours, String skip, Recipes recipes, int depth) {
        return calculate(inventory, sacks, prices, order, now, hours, skip, recipes, depth, PlayerProgress.NONE);
    }

    Result calculate(Map<String, Long> inventory, SackStock sacks, Prices prices, boolean order,
                     long now, long hours, String skip, Recipes recipes, int depth, PlayerProgress progress) {
        freshUntil = nextHour(sacks, now);
        var excluded = Arrays.stream(skip.split(",")).map(VisitorStockBook::clean)
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        var names = new LinkedHashSet<>(queue);
        names.addAll(offers.keySet());
        var supplies = new LinkedHashMap<String, Supply>();
        var visitors = new LinkedHashMap<String, Visitor>();
        var alerts = new ArrayList<String>();
        var skipped = new ArrayList<String>();
        var unopened = new ArrayList<String>();
        boolean reliable = true;
        for (String name : names) {
            var offer = offers.get(name);
            if (excluded.contains(name.toLowerCase(Locale.ROOT))) {
                skipped.add(name);
                if (offer != null) visitors.put(name, new Visitor(name, List.of(), false, true));
                continue;
            }
            if (offer == null) {
                unopened.add(name);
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
        boolean all = hadMissing && reliable && unopened.isEmpty() && !alerts.isEmpty();
        hadMissing = !shopping.isEmpty();
        Map<String, Long> raw = Map.of();
        if (depth > 0 && !shopping.isEmpty() && recipes.size() > 0) {
            // Reserve finished goods first. Only fresh, exact sack balances can back a Craft chip.
            var stock = new HashMap<String, Long>();
            inventory.forEach((key, count) -> {
                if (key.startsWith("unresolved:name:"))
                    prices.idForName(key.substring("unresolved:name:".length()))
                            .ifPresent(id -> stock.merge(id, count, VisitorStockBook::add));
                else if (!key.startsWith("name:")) stock.merge(key, count, VisitorStockBook::add);
            });
            for (var entry : sacks.entries()) {
                if (!entry.exact() || entry.amount() <= 0 || entry.readMillis() < 0
                        || now - entry.readMillis() > hours * 3600000L) continue;
                entry.itemId().or(() -> prices.idForName(entry.name())).ifPresent(key ->
                        stock.merge(key, entry.amount(), VisitorStockBook::add));
            }
            supplies.forEach((key, supply) -> stock.computeIfPresent(key,
                    (ignored, amount) -> Math.max(0, amount - supply.need)));
            var input = new Inputs(List.copyOf(visitors.values()), stock, recipes.version(), order, depth, progress);
            if (!input.equals(cached)) {
                planned = plan(input, new VisitorRecipes(recipes, progress), prices);
                cached = input;
            }
            visitors.putAll(planned.visitors);
            raw = planned.raw;
        }
        return new Result(Map.copyOf(visitors), shopping, List.copyOf(skipped), List.copyOf(unopened), List.copyOf(alerts), all, raw);
    }

    private record Inputs(List<Visitor> visitors, Map<String, Long> stock, long version, boolean order, int depth,
                          PlayerProgress progress) {}
    private record Planned(Map<String, Visitor> visitors, Map<String, Long> raw) {}
    private Inputs cached;
    private Planned planned;

    private static final long HOUR = 3_600_000L;
    private long freshUntil = Long.MAX_VALUE;

    /** When the last result starts to read differently without news: a sack reading is an hour older then. */
    long freshUntil() { return freshUntil; }

    private static long nextHour(SackStock sacks, long now) {
        long next = Long.MAX_VALUE;
        for (var entry : sacks.entries()) {
            // One more millisecond, as a reading is too old only beyond its last hour.
            if (entry.readMillis() >= 0) next = Math.min(next, entry.readMillis()
                    + (Math.max(0, now - entry.readMillis()) / HOUR + 1) * HOUR + 1);
        }
        return next;
    }

    void pricesChanged() { cached = null; }

    /** Coins to buy one, or -1 when unknown. Where the Bazaar is closed nothing can be bought, only crafted. */
    private static double cost(Prices prices, String id, boolean order) {
        if (prices.valuation() == Valuation.NPC) return -1;
        return (order ? prices.bazaarSell(id) : prices.bazaarBuy(id)).orElse(-1);
    }

    /**
     * Where nothing can be bought, everything is made from raw items. NPC prices only choose between two ways to the
     * same thing, so that wheat stays wheat and is not taken out of Hay Bales. They are no costs, so the plan has none.
     */
    private static RecipePlan harvest(VisitorRecipes recipes, String key, long count, Map<String, Long> stock,
                                      Prices prices, int depth) {
        var plan = RecipePlan.plan(recipes, key, count, stock, id -> id.equals(key) || id.startsWith("ENCHANTED_") ? -1
                : prices.npcSell(id).orElse(-1), depth);
        // Two unpriced routes tie. If the first needs an unobtainable part, rank alternatives by
        // plain crops still to grow. A locked part already in stock still costs zero in RecipePlan.
        if (!plan.crafts().isEmpty() && !recipes.blocker(plan).isEmpty()) {
            var other = RecipePlan.plan(recipes, key, count, stock,
                    id -> !key.equals(id) && FarmTime.isCrop(id) ? 1 : -1, depth);
            if (!other.crafts().isEmpty() && recipes.blocker(other).isEmpty()) plan = other;
        }
        return new RecipePlan(plan.crafts(), plan.rawMissing(), plan.reserved(), -1, plan.rawMissing().isEmpty() ? 0 : -1);
    }

    private static long add(long a, long b) {
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }

    private static Planned plan(Inputs input, VisitorRecipes recipes, Prices prices) {
        var stock = new HashMap<>(input.stock);
        var visitors = new LinkedHashMap<String, Visitor>();
        var raw = new LinkedHashMap<String, Long>();
        boolean crafting = false;
        for (var visitor : input.visitors) {
            if (visitor.stale || visitor.skipped || visitor.rows.stream().anyMatch(r -> !r.trusted)) continue;
            var rows = new ArrayList<Row>();
            for (var row : visitor.rows) {
                if (row.missing() == 0) {
                    rows.add(row);
                    continue;
                }
                String key = prices.idForName(row.name).orElse(byName(row.name));
                var plan = prices.valuation() == Valuation.NPC ? harvest(recipes, key, row.missing(), stock, prices, input.depth)
                        : RecipePlan.plan(recipes, key, row.missing(), stock, id -> cost(prices, id, input.order), input.depth);
                String reason = recipes.blocker(plan);
                if (!reason.isEmpty() && prices.valuation() == Valuation.NPC) {
                    // No way to buy this part. Leave even the open siblings for the next visitor.
                    rows.add(row.planned(null, reason));
                    continue;
                }
                plan.reserved().forEach((id, count) -> stock.merge(id, -count, Long::sum));
                plan.rawMissing().forEach((id, count) -> raw.merge(id.equals(key) ? row.name
                        : prices.nameForId(id).orElse(id.replace('_', ' ')), count, VisitorStockBook::add));
                crafting |= !plan.crafts().isEmpty();
                rows.add(row.planned(plan, reason));
            }
            visitors.put(visitor.name, new Visitor(visitor.name, List.copyOf(rows), false, false));
        }
        return new Planned(visitors, crafting ? Collections.unmodifiableMap(raw) : Map.of());
    }
}
