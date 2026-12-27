package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Your running auctions from Manage Auctions, so an end can be told, or a closing warned of, without opening the menu. */
final class AuctionListings {
    /** {@code end} is the latest moment the shown countdown allows, so "over" is never said early. */
    record Listing(String item, long price, long end, int page) {}

    private static final int LIMIT = 100;
    private static final Pattern PAGE = Pattern.compile("\\((\\d{1,2})/(\\d{1,2})\\)");
    /** Two readings of one auction differ by less than this: a long countdown shows whole hours only. */
    private static final long SAME_SECONDS = 3_600;

    private final List<Listing> listings = new ArrayList<>();

    int size() {
        return listings.size();
    }

    /** The page of Manage Auctions and how many there are. */
    static int[] pages(Menu menu) {
        Matcher title = PAGE.matcher(menu.title());
        return title.find() ? new int[] {Integer.parseInt(title.group(1)), Integer.parseInt(title.group(2))} : new int[] {1, 1};
    }

    /** Replaces what is known of this page. Returns whether anything changed. */
    boolean read(Menu menu, long now) {
        if (menu.items().isEmpty()) return false; // still filling
        int page = pages(menu)[0];
        int pages = pages(menu)[1];
        List<Listing> next = new ArrayList<>();
        for (MenuItem slot : menu.items()) {
            if (slot.slot() >= menu.slots() || slot.name().isBlank()) continue;
            var lore = AuctionBid.Lore.read(slot, now);
            if (lore.end() <= now || lore.over()) continue;
            next.add(new Listing(slot.name().strip(), lore.price(), lore.end() + lore.slack(), page));
        }
        List<Listing> before = List.copyOf(listings);
        listings.removeIf(old -> old.page == page || old.page > pages
                || next.stream().anyMatch(n -> n.item.equals(old.item) && n.price == old.price
                        && Math.abs(n.end - old.end) <= SAME_SECONDS));
        listings.addAll(next.subList(0, Math.min(next.size(), Math.max(0, LIMIT - listings.size()))));
        return !before.equals(listings);
    }

    /** A sale from chat. Without the exact price it only counts when one listing has the name. */
    boolean sold(String item, long price) {
        List<Listing> named = listings.stream().filter(l -> l.item.equals(item)).toList();
        for (Listing listing : named) {
            if (listing.price == price) return listings.remove(listing);
        }
        return named.size() == 1 && listings.remove(named.getFirst());
    }

    /** How many still run. */
    long running(long now) {
        return listings.stream().filter(l -> l.end > now).count();
    }

    /** Takes out the listings whose time is up. */
    List<Listing> ended(long now) {
        List<Listing> over = listings.stream().filter(l -> l.end <= now).toList();
        listings.removeAll(over);
        return over;
    }

    String encode() {
        StringBuilder text = new StringBuilder();
        for (Listing l : listings) {
            text.append(l.end).append('\t').append(l.price).append('\t').append(l.page).append('\t')
                    .append(l.item).append('\n');
        }
        return text.toString();
    }

    void restore(String saved) {
        listings.clear();
        for (String line : saved.lines().limit(LIMIT).toList()) {
            String[] fields = line.split("\t", 4);
            if (fields.length != 4 || fields[3].isBlank()) continue;
            try {
                listings.add(new Listing(fields[3], Long.parseLong(fields[1]), Long.parseLong(fields[0]),
                        Integer.parseInt(fields[2])));
            } catch (NumberFormatException ignored) {
                // Keep the other listings if one row is damaged.
            }
        }
    }
}
