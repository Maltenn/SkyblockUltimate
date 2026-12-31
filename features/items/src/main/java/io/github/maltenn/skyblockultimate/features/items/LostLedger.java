package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.LostItem.Why;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** The valuable items of one profile with their last place, also after they are gone, and the last sales to NPCs. */
final class LostLedger {
    static final int MOST = 400;
    private static final int MOST_SALES = 40;
    private static final long DAY = 86_400_000L;
    /** Nobody asks for an item that has been gone for longer. */
    static final long FORGET_GONE = 90 * DAY;
    static final long FORGET_THERE = 365 * DAY;
    /** Hypixel support: the last ten items sold to an NPC can be bought back for an hour. */
    static final long BUY_BACK = 3_600_000L;
    static final int BUY_BACK_ITEMS = 10;
    /** A place that is looked at all the time gets a new time only this often. */
    private static final long STEP = 300_000;

    /** @param told whether an item was found that this sale took */
    private record Sale(String name, long amount, long coins, long at, boolean told) {}

    private final Map<String, LostItem> items = new HashMap<>();
    private final List<Sale> sales = new ArrayList<>();
    private boolean changed;

    static LostLedger load(String saved, String sold, long now) {
        var ledger = new LostLedger();
        saved.lines().limit(MOST).forEach(line -> LostItem.decode(line).filter(item -> item.seen() <= now + DAY && item.at() <= now + DAY)
                .ifPresent(item -> ledger.items.put(item.print(), item)));
        sold.lines().limit(MOST_SALES).forEach(line -> {
            String[] f = line.split("\t", -1);
            if (f.length != 5 || f[4].isBlank()) return;
            try {
                var sale = new Sale(f[4], Long.parseLong(f[2]), Long.parseLong(f[1]), Long.parseLong(f[0]), f[3].equals("1"));
                if (sale.at > 0 && sale.at <= now && sale.coins >= 0 && sale.amount > 0) ledger.sales.add(sale);
            } catch (NumberFormatException damaged) {
                // One sale less to buy back.
            }
        });
        ledger.prune(now);
        ledger.changed = false;
        return ledger;
    }

    String items(long now) {
        prune(now);
        return items.values().stream().map(LostItem::encode).collect(Collectors.joining("\n"));
    }

    String sales() {
        return sales.stream().map(sale -> String.join("\t", Long.toString(sale.at), Long.toString(sale.coins),
                Long.toString(sale.amount), sale.told ? "1" : "0", LostItem.safe(sale.name))).collect(Collectors.joining("\n"));
    }

    private void prune(long now) {
        items.values().removeIf(item -> item.there() ? now - item.seen() > FORGET_THERE : now - item.at() > FORGET_GONE);
        if (items.size() > MOST) {
            List.copyOf(items.values()).stream().sorted(Comparator.comparingLong(item -> Math.max(item.seen(), item.at())))
                    .limit(items.size() - MOST).forEach(item -> items.remove(item.print()));
        }
        sales.removeIf(sale -> now - sale.at > BUY_BACK);
        while (sales.size() > MOST_SALES) sales.removeFirst();
    }

    /** Whether anything is new since the last call. */
    boolean changed() {
        boolean was = changed;
        changed = false;
        return was;
    }

    boolean knows(String print) { return items.containsKey(print); }

    Collection<LostItem> all() { return items.values(); }

    /** Those that are still there as far as anybody knows. */
    List<LostItem> in(String place) {
        return items.values().stream().filter(item -> item.there() && item.place().equals(place)).toList();
    }

    /** The item is there now, whatever was thought of it before. {@code seen} says what it is called and worth today. */
    void see(LostItem seen) {
        var old = items.get(seen.print());
        if (old != null && old.there() && old.place().equals(seen.place()) && old.name().equals(seen.name())
                && old.worth() == seen.worth() && seen.seen() - old.seen() < STEP) return;
        // What was carried all along was not written down each time.
        items.put(seen.print(), seen);
        changed = true;
    }

    /** Moves an item to a place it was put into, although nobody saw it lie there. */
    void put(String print, String place, long now) {
        items.computeIfPresent(print, (id, item) -> item.seenAt(place, now));
        changed = true;
    }

    /** @param seen when it was still there, @param place where that was */
    void gone(String print, Why why, String place, long seen, long now) {
        var item = items.get(print);
        if (item == null) return;
        items.put(print, item.seenAt(place, Math.max(seen, item.seen())).gone(why, now, 0));
        changed = true;
    }

    /** In the Auction House. */
    void listed(String print, long now) {
        var item = items.get(print);
        if (item == null || item.why() == Why.LISTED && now - item.seen() < STEP) return;
        items.put(print, item.seenAt(LostPlace.AUCTIONS, now).gone(Why.LISTED, now, 0));
        changed = true;
    }

    /** Somebody bought an item of this name. Two that are called the same cannot be told apart, so neither is named. */
    void auctioned(String name, long coins, long now) {
        var same = items.values().stream().filter(item -> item.why() == Why.LISTED && item.name().strip().equals(name)).toList();
        if (same.size() != 1) return;
        items.put(same.getFirst().print(), same.getFirst().gone(Why.AUCTIONED, now, coins));
        changed = true;
    }

    void sold(String name, long amount, long coins, long now) {
        sales.add(new Sale(name, amount, coins, now, false));
        prune(now);
        changed = true;
    }

    void boughtBack(String name, long amount) {
        for (int i = sales.size() - 1; i >= 0; i--) {
            if (!sales.get(i).name.equals(name) || sales.get(i).amount != amount) continue;
            sales.remove(i);
            changed = true;
            return;
        }
    }

    /**
     * Gives the sale as the reason for those of the missing items that one names. Three missing and two sold of the same
     * name leave open which ones went to the NPC, so then nothing is said.
     *
     * @return the ones that were sold
     */
    Set<String> sell(Collection<LostItem> missing, long seen) {
        var byName = missing.stream().collect(Collectors.groupingBy(item -> item.name().strip()));
        var sold = new HashSet<String>();
        byName.forEach((name, same) -> {
            var open = new ArrayList<Integer>();
            for (int i = 0; i < sales.size(); i++) {
                var sale = sales.get(i);
                if (!sale.told && sale.amount == 1 && sale.name.equals(name) && sale.at >= same.getFirst().seen()) open.add(i);
            }
            if (open.size() < same.size()) return;
            for (var item : same) {
                int at = open.removeLast();
                var sale = sales.get(at);
                sales.set(at, new Sale(sale.name, 1, sale.coins, sale.at, true));
                items.put(item.print(), item.seenAt(item.place(), Math.max(item.seen(), Math.min(seen, sale.at)))
                        .gone(Why.SOLD, sale.at, sale.coins));
                sold.add(item.print());
                changed = true;
            }
        });
        return sold;
    }

    /** How long an NPC still gives a sold item back, 0 when it is over or ten others were sold since. */
    long buyBack(LostItem item, long now) {
        if (item.why() != Why.SOLD || sales.stream().noneMatch(sale -> sale.at == item.at())) return 0;
        long since = sales.stream().filter(sale -> sale.at > item.at()).count();
        return since >= BUY_BACK_ITEMS ? 0 : Math.max(0, item.at() + BUY_BACK - now);
    }

    /** What an item the player carries is worth, the least of those with this name. */
    Optional<Long> carried(String name) {
        return in(LostPlace.CARRIED).stream().filter(item -> Objects.equals(item.name().strip(), name)).map(LostItem::worth)
                .filter(worth -> worth > 0).min(Long::compare);
    }

    void clear() {
        items.clear();
        sales.clear();
        changed = true;
    }
}
