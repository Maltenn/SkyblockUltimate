package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * What came in beside the shards while a hunting tool was in hand. No line says that an item came from a hunt, so the
 * tool decides. The counters live in the shard tracker, which carries them over a warp.
 */
final class HuntLoot {
    /** How long after the tool was put away an item still counts. */
    static final long PICKUP_MILLIS = 10_000;
    /** A sack message can come this many seconds after what it sums up. */
    private static final long SACK_LAG = 5;
    private static final String COUNT = "i_";
    private static final String NAME = "iname_";
    /** The five huntaxes and the Black Holes, as {@code combat.catch_ready} knows them. Lassos and nets go by their ending. */
    private static final Set<String> TOOLS = Set.of("VENATOR_GENESIS", "SILVA_DOMINUS", "CURSUS_FERAE", "APEX_PRAEDATOR",
            "NEX_TITANUM", "SMALL_POCKET_BLACK_HOLE", "MEDIUM_POCKET_BLACK_HOLE", "LARGE_POCKET_BLACK_HOLE");
    /** How the type of a tool ends that brings in items of its own; a pickaxe ends like an axe. */
    private static final Set<String> GATHERING = Set.of("AXE", "DRILL", "GAUNTLET", "SHOVEL", "HOE", "FISHING ROD");

    record Item(String name, long count, double coins) {}

    /** Coins are 0 for what has no price. */
    record Total(List<Item> items, long count, double coins) {
        static final Total NONE = new Total(List.of(), 0, 0);
    }

    private enum Held { HUNTING, GATHERING, OTHER }

    private final Tracker tracker;
    private final Prices prices;
    private Held held = Held.OTHER;
    private long hunted = Long.MIN_VALUE;
    private long gathered = Long.MIN_VALUE;
    private long menu = Long.MIN_VALUE;
    private boolean menuOpen;

    HuntLoot(Tracker tracker, Prices prices) {
        this.tracker = tracker;
        this.prices = prices;
    }

    static boolean tool(String id) {
        return TOOLS.contains(id) || id.endsWith("_LASSO") || id.endsWith("_FISHING_NET");
    }

    void hold(Optional<SkyblockItem> item, long now) {
        seen(now);
        held = item.isEmpty() ? Held.OTHER : tool(item.get().id()) ? Held.HUNTING
                : GATHERING.stream().anyMatch(item.get().type()::endsWith) ? Held.GATHERING : Held.OTHER;
        seen(now);
    }

    /** A menu opened, changed or closed. */
    void menu(boolean open, long now) {
        menuOpen = open;
        menu = now;
    }

    private void seen(long now) {
        if (held == Held.HUNTING) hunted = now;
        else if (held == Held.GATHERING) gathered = now;
    }

    /** A weapon between two throws is fine, an axe or a drill is not. */
    private boolean pickup(long now) {
        seen(now);
        return hunted != Long.MIN_VALUE && now - hunted <= PICKUP_MILLIS && (held == Held.HUNTING || gathered < hunted);
    }

    /** A sack message sums up its last seconds: nothing else may have been gathered in all of them. */
    private boolean window(long now, long seconds) {
        seen(now);
        long start = now - seconds * 1000;
        return hunted != Long.MIN_VALUE && hunted >= start && (gathered == Long.MIN_VALUE || gathered < start);
    }

    boolean gained(String id, String priceKey, String name, long count, long now) {
        return pickup(now) && add(id, priceKey, name, count);
    }

    /** Dropped, used up or made into something else by a compactor. */
    boolean lost(String priceKey, long count) {
        return take(priceKey, count);
    }

    /**
     * What came out of a sack is in the inventory now, or became part of something else. Around a menu a row says
     * nothing: storing what was picked up, Bazaar claims, taking out and selling look just like loot found and lost.
     */
    boolean sacks(ChatReceived chat, long now) {
        if (chat.hover().isEmpty()) return false;
        var summary = SackPatterns.SUMMARY.compiled().matcher(chat.text());
        if (!summary.matches()) return false;
        long seconds = Long.parseLong(summary.group("seconds"));
        if (menuOpen || menu != Long.MIN_VALUE && now - menu <= (seconds + SACK_LAG) * 1000) return false;
        boolean hunting = window(now, seconds);
        boolean changed = false;
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var row = SackPatterns.ROW.compiled().matcher(line);
                if (!row.matches()) continue;
                String name = row.group("item").strip();
                String id = prices.idForName(name).orElse(null);
                if (id == null) continue;
                long delta = Long.parseLong(row.group("delta").replace(",", ""));
                if (delta < 0) changed |= take(id, -delta);
                else if (hunting) changed |= add(id, id, name, delta);
            }
        }
        return changed;
    }

    private boolean add(String id, String priceKey, String name, long count) {
        if (count <= 0 || tool(id) || id.equals("ATTRIBUTE_SHARD") || priceKey.startsWith("SHARD_")) return false;
        String suffix = priceKey.toLowerCase(Locale.ROOT);
        tracker.setLabel(NAME + suffix, name);
        tracker.add(COUNT + suffix, count);
        return true;
    }

    private boolean take(String priceKey, long count) {
        String counter = COUNT + priceKey.toLowerCase(Locale.ROOT);
        double taken = Math.min(count, tracker.session(counter));
        if (taken <= 0) return false;
        tracker.add(counter, -taken);
        return true;
    }

    /** The whole session at today's prices, dearest first. */
    Total total(String source) {
        List<Item> items = new ArrayList<>();
        long count = 0;
        double coins = 0;
        for (String counter : tracker.sessionCounters()) {
            if (!counter.startsWith(COUNT)) continue;
            long n = Math.round(tracker.session(counter));
            if (n <= 0) continue;
            String suffix = counter.substring(COUNT.length());
            String key = suffix.toUpperCase(Locale.ROOT);
            double worth = n * price(key, source).orElse(0);
            items.add(new Item(tracker.label(NAME + suffix).orElse(key), n, worth));
            count += n;
            coins += worth;
        }
        if (items.isEmpty()) return Total.NONE;
        items.sort(Comparator.comparingDouble(Item::coins).thenComparingLong(Item::count).reversed()
                .thenComparing(Item::name));
        return new Total(List.copyOf(items), count, coins);
    }

    private OptionalDouble price(String id, String source) {
        if (source.equals("none")) return OptionalDouble.empty();
        if (source.equals("npc")) return SellSource.npc(prices, id);
        var bazaar = SellSource.shard(prices, id, source);
        return bazaar.isPresent() ? bazaar : prices.valueOf(id);
    }
}
