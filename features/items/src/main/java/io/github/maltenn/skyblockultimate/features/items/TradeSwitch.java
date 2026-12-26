package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.features.items.TradeQuote.Entry;
import java.time.Instant;
import java.util.*;

/** The current difference from the last unfinished trade. Both sides use the same price data. */
record TradeSwitch(TradeWatch.Change change, boolean alert) {
    static TradeSwitch compare(TradeQuote.Side before, TradeQuote.Side after, Instant now, long minimum) {
        if (after.empty()) return null;
        var missing = new ArrayList<>(before.entries());
        var added = new ArrayList<>(after.entries());
        // Match exact stacks first, then allow larger stacks. Consume each copy just once.
        match(missing, added, false);
        match(missing, added, true);
        long coins = after.coins() - before.coins();
        // A strict subset can still be filling. Judge the money only once all items are back.
        if (missing.isEmpty() && coins >= 0) return null;
        if (!missing.isEmpty() && added.isEmpty()) return null;
        // Items often go back in before the coins. No coins at all is still a refill, a smaller sum is not.
        if (added.isEmpty() && after.coins() == 0) return null;

        double delta = coins + (after.total() - before.total());
        // An unchanged unpriced item cancels out and can't turn a clear improvement into a loss.
        if (delta > 0 && missing.stream().noneMatch(e -> e.unpriced() || e.unknownExtra())) return null;
        var change = new TradeWatch.Change(TradeSlots.Side.THEM, List.copyOf(added), List.copyOf(missing),
                coins, delta, now);
        boolean risky = delta < 0 && -delta >= minimum
                || missing.stream().anyMatch(Entry::unpriced)
                || added.stream().anyMatch(e -> e.unpriced() || missing.stream().anyMatch(old -> similar(old, e)));
        return new TradeSwitch(change, risky);
    }

    /** What a refill still lacks, named as the player saw it. */
    static List<String> lacking(TradeQuote.Side before, TradeQuote.Side after) {
        if (after.empty()) return List.of();
        var missing = new ArrayList<>(before.entries());
        var added = new ArrayList<>(after.entries());
        match(missing, added, false);
        match(missing, added, true);
        var names = new ArrayList<String>();
        for (var entry : missing) names.add(entry.label());
        if (before.coins() > 0 && after.coins() == 0) names.add(Format.coins(before.coins()) + " coins");
        return List.copyOf(names);
    }

    private static void match(List<Entry> missing, List<Entry> added, boolean larger) {
        for (var it = added.iterator(); it.hasNext();) {
            var entry = it.next();
            var old = missing.stream()
                    .filter(e -> larger ? e.count() < entry.count() : e.count() == entry.count())
                    .filter(e -> sameItem(e, entry))
                    .max(Comparator.comparingLong(Entry::count));
            if (old.isPresent()) {
                missing.remove(old.get());
                it.remove();
            }
        }
    }

    private static boolean sameItem(Entry old, Entry fresh) {
        if (!old.id().equals(fresh.id())) return false;
        var a = old.item();
        var b = fresh.item();
        if (a.equals(b)) return true;
        // Ignore changing lore. Check stable evidence even when an upgrade has no market price.
        return a.id().equals(b.id()) && a.uuid().equals(b.uuid()) && a.reforge().equals(b.reforge())
                && a.stars() == b.stars() && a.enchantments().equals(b.enchantments())
                && a.hotPotatoBooks() == b.hotPotatoBooks() && a.artOfWar() == b.artOfWar()
                && a.recombobulated() == b.recombobulated() && a.gems().equals(b.gems())
                && a.unlockedGemSlots().equals(b.unlockedGemSlots()) && a.pet().equals(b.pet())
                && (old.unpriced() || fresh.unpriced() || old.count() != fresh.count() || old.value() == fresh.value());
    }

    // A different id hiding behind the same name, possibly with a prefix or suffix.
    private static boolean similar(Entry old, Entry fresh) {
        if (old.item().id().equals(fresh.item().id())) return false;
        String a = old.name().strip().toLowerCase(Locale.ROOT);
        String b = fresh.name().strip().toLowerCase(Locale.ROOT);
        return !a.isEmpty() && !b.isEmpty() && (a.contains(b) || b.contains(a));
    }
}
