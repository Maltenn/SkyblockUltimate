package io.github.maltenn.skyblockultimate.features.items;

import java.time.InstantSource;
import java.util.*;
import java.util.regex.Matcher;
import static io.github.maltenn.skyblockultimate.features.items.AuctionBrowserPatterns.*;

final class BrowseMemory {
    record Entry(AuctionListing listing, int page, String seller, long end, String bids, String buyIn) {
        String id() {
            var item = listing.item();
            return item.uuid().orElseGet(() -> item.name() + ":" + listing.price() + ":" + seller);
        }

        static Entry read(AuctionListing listing, int page, long now) {
            String seller = "", bids = "", buyIn = "";
            long end = Long.MAX_VALUE;
            for (String raw : listing.item().lore()) {
                String line = raw.strip();
                var owner = SELLER.compiled().matcher(line);
                if (owner.matches()) seller = Objects.toString(owner.group("name"), "");
                var timer = ENDS.compiled().matcher(line);
                if (timer.matches()) end = now + unit(timer, "d") * 86400 + unit(timer, "h") * 3600
                        + unit(timer, "m") * 60 + unit(timer, "s");
                var count = BIDS.compiled().matcher(line);
                if (count.matches() && !count.group("n").equals("0")) bids = count.group("n");
                var wait = BUY_IN.compiled().matcher(line);
                if (wait.matches()) buyIn = wait.group("time");
            }
            return new Entry(listing, page, seller, end, bids, buyIn);
        }

        private static long unit(Matcher m, String name) {
            return m.group(name) == null ? 0 : Long.parseLong(m.group(name));
        }
    }

    record Rated(Entry entry, FairPrice.Verdict verdict, double typical) {
        long price() { return entry.listing.price(); }

        static Comparator<Rated> order(String rank) {
            return switch (rank) {
                case "price" -> Comparator.comparingLong(Rated::price);
                case "ending" -> Comparator.comparingLong(r -> r.entry.end);
                case "gap" -> Comparator.comparingDouble((Rated r) -> r.typical - r.price()).reversed();
                default -> Comparator.comparingLong(r -> r.verdict.percent());
            };
        }
    }

    private final InstantSource clock;
    private final LinkedHashMap<Integer, Map<String, Entry>> pages = new LinkedHashMap<>();
    private final Set<String> notified = new HashSet<>();
    private BrowseState.Key key;

    BrowseMemory(InstantSource clock) { this.clock = clock; }

    void clear() {
        pages.clear();
        notified.clear();
        key = null;
    }

    void remember(BrowseState state, List<Entry> entries, long limit) {
        if (!state.key().equals(key)) clear();
        key = state.key();
        var latest = new LinkedHashMap<String, Entry>();
        for (var entry : entries) latest.put(entry.id(), entry);
        pages.remove(state.page());
        // A moved listing must not reappear on its old page after the newer copy expires.
        for (var other : pages.values()) other.keySet().removeAll(latest.keySet());
        pages.put(state.page(), latest);
        trim(limit);
    }

    void trim(long limit) {
        while (pages.size() > limit) pages.pollFirstEntry();
    }

    int pages() { return pages.size(); }
    boolean first(Entry entry) { return notified.add(entry.id()); }

    List<Entry> listings() {
        long now = clock.instant().getEpochSecond();
        var result = new ArrayList<Entry>();
        for (var page : pages.values()) {
            page.values().removeIf(e -> e.end <= now);
            result.addAll(page.values());
        }
        return result;
    }
}
