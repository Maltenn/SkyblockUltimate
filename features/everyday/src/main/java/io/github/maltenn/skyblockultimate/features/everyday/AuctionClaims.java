package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

/**
 * Your own auctions that are over and wait at the Auction House: coins of a sale, or an item to take back. Manage
 * Auctions is the truth for the page it shows. Between two looks, chat adds a sale and takes out what was collected.
 */
final class AuctionClaims {
    /** The price is not known: its time ran out, and whether it sold only the menu says. */
    static final long UNKNOWN = -1;
    /** Not seen for this long, it may have been collected on another computer. */
    static final long OLD = 14 * 86_400;
    private static final int LIMIT = 100;

    /**
     * @param coins the price it sold for, 0 for an item that comes back, or {@link #UNKNOWN}
     * @param page of Manage Auctions, 0 while only chat told of it
     */
    record Claim(String item, long coins, int page, long seen) {}

    private final List<Claim> claims = new ArrayList<>();

    int size() {
        return claims.size();
    }

    /** What the sales bring before the tax for collecting. Empty while one price is unknown. */
    OptionalLong coins() {
        if (claims.stream().anyMatch(c -> c.coins == UNKNOWN)) return OptionalLong.empty();
        return OptionalLong.of(claims.stream().mapToLong(Claim::coins).sum());
    }

    /** Replaces what is known of this page. Returns whether anything changed. */
    boolean read(Menu menu, long now) {
        if (menu.items().isEmpty()) return false; // still filling
        int[] pages = AuctionListings.pages(menu);
        List<Claim> next = new ArrayList<>();
        for (MenuItem slot : menu.items()) {
            if (slot.slot() >= menu.slots() || slot.name().isBlank()) continue;
            var lore = AuctionBid.Lore.read(slot, now);
            if (!lore.over()) continue;
            long coins = lore.status() == AuctionBid.State.EXPIRED ? 0 : lore.price() > 0 ? lore.price() : UNKNOWN;
            next.add(new Claim(slot.name().strip(), coins, pages[0], now));
        }
        List<Claim> before = List.copyOf(claims);
        claims.removeIf(old -> old.page == pages[0] || old.page > pages[1] || old.page == 0
                && (pages[1] == 1 || next.stream().anyMatch(n -> n.item.equals(old.item))));
        next.forEach(this::add);
        return !before.equals(claims);
    }

    private void add(Claim claim) {
        if (claims.size() < LIMIT) claims.add(claim);
    }

    /** A sale from chat. The end of its time may have been noticed a moment before. */
    void sold(String item, long price, long now) {
        claims.stream().filter(c -> c.coins == UNKNOWN && c.item.equals(item)).findFirst().ifPresent(claims::remove);
        add(new Claim(item, price, 0, now));
    }

    void ended(AuctionListings.Listing listing, long now) {
        add(new Claim(listing.item(), UNKNOWN, listing.page(), now));
    }

    /** Coins collected in chat, which are less than the price: the tax is taken out. */
    boolean collected(String item, long coins) {
        return claims.stream().filter(c -> c.item.equals(item))
                .min(Comparator.comparingLong(c -> c.coins >= coins ? c.coins - coins : Long.MAX_VALUE))
                .map(claims::remove).orElse(false);
    }

    /**
     * The page of one auction of yours that ran out was opened. No text is known for taking an item back, so it counts
     * as handled. Manage Auctions lists it again if it was not. A sold one waits for the line about its coins.
     */
    boolean opened(Menu menu, long now) {
        for (MenuItem slot : menu.items()) {
            if (slot.slot() >= menu.slots() || AuctionBid.Lore.read(slot, now).status() != AuctionBid.State.EXPIRED) continue;
            String item = slot.name().strip();
            var one = claims.stream().filter(c -> c.item.equals(item) && c.coins <= 0).min(Comparator.comparingLong(Claim::coins));
            if (one.isPresent()) return claims.remove(one.get());
        }
        return false;
    }

    /**
     * Some of them for the card.
     *
     * @param coins 0 while one price is unknown
     * @param days since the last of them was seen
     */
    record Part(long count, long coins, long days) {
        static final Part NONE = new Part(0, 0, 0);
    }

    /** Those seen a day ago or more, or the others. */
    Part part(boolean old, long now) {
        var some = claims.stream().filter(c -> now - c.seen >= 86_400 == old).toList();
        return new Part(some.size(), some.stream().anyMatch(c -> c.coins == UNKNOWN) ? 0 : some.stream().mapToLong(Claim::coins).sum(),
                some.stream().mapToLong(c -> now - c.seen).min().orElse(0) / 86_400);
    }

    Part all() {
        return new Part(claims.size(), coins().orElse(0), 0);
    }

    boolean forgetOld(long now) {
        return claims.removeIf(c -> now - c.seen >= OLD);
    }

    String encode() {
        StringBuilder text = new StringBuilder();
        for (Claim c : claims) {
            text.append(c.seen).append('\t').append(c.coins).append('\t').append(c.page).append('\t')
                    .append(c.item).append('\n');
        }
        return text.toString();
    }

    void restore(String saved) {
        claims.clear();
        for (String line : saved.lines().limit(LIMIT).toList()) {
            String[] fields = line.split("\t", 4);
            if (fields.length != 4 || fields[3].isBlank()) continue;
            try {
                claims.add(new Claim(fields[3], Math.max(UNKNOWN, Long.parseLong(fields[1])), Integer.parseInt(fields[2]),
                        Long.parseLong(fields[0])));
            } catch (NumberFormatException ignored) {
                // Keep the others if one row is damaged.
            }
        }
    }
}
