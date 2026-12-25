package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;

/** The player's own running auctions, as Manage Auctions last showed them. */
final class AuctionShelf {
    private record Listing(String page, long end, String item) {}

    private final List<Listing> listings = new ArrayList<>();

    static AuctionShelf decode(String saved) {
        var shelf = new AuctionShelf();
        for (String line : saved.lines().toList()) {
            String[] f = line.split("\t", 3);
            if (f.length != 3) continue;
            try {
                shelf.listings.add(new Listing(f[0], Long.parseLong(f[1]), f[2]));
            } catch (NumberFormatException ignored) {
                // Keep the other auctions if one entry is damaged.
            }
        }
        return shelf;
    }

    String encode() {
        var out = new StringBuilder();
        for (var l : listings) out.append(l.page).append('\t').append(l.end).append('\t').append(l.item).append('\n');
        return out.toString();
    }

    /** Replaces what is known of this page. */
    void read(Menu menu, long now) {
        String page = menu.title();
        // "(1/2)" and "(2/2)" stand beside each other. Any other count means the pages were dealt out anew.
        listings.removeIf(l -> l.page.equals(page) || !pages(l.page).equals(pages(page)));
        for (MenuItem slot : menu.items()) {
            if (slot.slot() >= menu.slots()) continue;
            long left = AuctionBid.secondsLeft(slot);
            if (left > 0) listings.add(new Listing(page, now + left, slot.name().strip()));
        }
    }

    private static String pages(String title) {
        int slash = title.indexOf('/');
        int end = title.indexOf(')', slash + 1);
        return slash < 0 || end < 0 ? "" : title.substring(slash, end);
    }

    boolean sold(String item) {
        for (int i = 0; i < listings.size(); i++) {
            if (listings.get(i).item.equals(item)) {
                listings.remove(i);
                return true;
            }
        }
        return false;
    }

    long running(long now) {
        return listings.stream().filter(l -> l.end > now).count();
    }
}
