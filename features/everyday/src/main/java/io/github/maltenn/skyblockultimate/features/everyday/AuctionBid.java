package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;

/** One display name per profile. Zero means unknown for amounts and deadlines. */
final class AuctionBid {
    enum State { VIEWED, LEADING, OUTBID, UNKNOWN, ENDED, EXPIRED }

    /** Source: SkyHanni AuctionsHighlighter.kt; OBSERVED */
    private static final TextPattern PRICE = TextPattern.of("menu.auction.price",
            "(?<kind>Starting bid|Top bid|Highest bid|Your bid|Your highest bid|Buy it now|BIN Price): "
                    + "(?<coins>\\d[\\d,]{0,17}) coins?(?: by (?:\\[[^]]+] )?(?<bidder>\\w{1,16}))?",
            "Top bid: 1,000 coins", "Your bid: 500 coins", "Highest bid: 500 coins by [VIP] Alex",
            "Buy it now: 2,599,999,999 coins",
            "Starting bid: 985,000,000 coins",
            "Top bid: 67 coins",
            "Buy it now: 1,000,000,000 coins",
            "Starting bid: 200,000,000 coins",
            "Top bid: 220,000 coins",
            "Buy it now: 14,500,000 coins", "Buy it now: 21,000,000 coins", "Buy it now: 839,500,000 coins",
            "Buy it now: 870,000,000 coins", "Buy it now: 190,000,000 coins");
    /** Source: no reference; UNVERIFIED */
    private static final TextPattern BIDDER = TextPattern.of("menu.auction.bidder",
            "(?:Bidder|Top bidder|Highest bidder): (?:\\[[^]]+] )?(?<name>\\w{1,16})",
            "Bidder: [VIP+] Alex", "Top bidder: You");
    /** Source: Skyblocker ItemUtilsTest.java; OBSERVED */
    private static final TextPattern ENDS = TextPattern.of("menu.auction.ends",
            "Ends in: (?=\\d)(?:(?<d>\\d{1,3})d *)?(?:(?<h>\\d{1,3})h *)?"
                    + "(?:(?<m>\\d{1,3})m *)?(?:(?<s>\\d{1,3})s)?",
            "Ends in: 1d 3h", "Ends in: 1m 10s", "Ends in: 59s",
            "Ends in: 06h 26m 28s", "Ends in: 4d", "Ends in: 10d", "Ends in: 3d", "Ends in: 7d");
    /** Source: SkyHanni AuctionsHighlighter.kt; OBSERVED */
    private static final TextPattern STATUS = TextPattern.of("menu.auction.status",
            "(?i)(?:Status: )?(?<state>leading|winning|you are (?:the top bidder|leading|winning)|"
                    + "outbid|you (?:have been|were|are) outbid|expired|ended|sold|won|lost|auction expired)[!.]?",
            "Status: Expired!", "You have been outbid!", "Status: Leading",
            "Status: Sold!",
            "Status: Ended!");

    final String item;
    String id = "";
    long end, mine, top, seen;
    State state = State.VIEWED;
    boolean warned;

    AuctionBid(String item) {
        this.item = item;
    }

    boolean active() {
        return state == State.LEADING || state == State.OUTBID || state == State.UNKNOWN;
    }

    boolean stale(long now) {
        // An expired auction stays in the menu until it is claimed. Forgetting it would announce it again.
        if (state == State.EXPIRED) return now - seen >= 86400;
        // Chat alone has no deadline. Bound how long an unseen bid can affect a later auction.
        return end == 0 ? now - seen >= 14 * 86400 : now - end >= 600;
    }

    private static long unit(Matcher matcher, String group) {
        return matcher.group(group) == null ? 0 : Long.parseLong(matcher.group(group));
    }

    /** What an auction's status line says, for a mark on its slot. Empty while it runs without a word on it. */
    static java.util.Optional<State> status(MenuItem slot) {
        for (String raw : slot.lore()) {
            Matcher result = STATUS.compiled().matcher(raw.strip());
            if (result.matches()) return java.util.Optional.of(state(result.group("state")));
        }
        return java.util.Optional.empty();
    }

    private static State state(String words) {
        String text = words.toLowerCase(Locale.ROOT);
        if (text.endsWith("expired")) return State.EXPIRED;
        if (text.endsWith("outbid")) return State.OUTBID;
        if (text.endsWith("leading") || text.endsWith("winning") || text.endsWith("bidder")) return State.LEADING;
        return State.ENDED;
    }

    /** Ignore controls and unrelated lore. A viewed item alone is never evidence of our bid. */
    boolean read(MenuItem slot, String menu, long now) {
        String bidder = "";
        State status = null;
        long price = 0, own = 0, deadline = 0;
        for (String raw : slot.lore()) {
            String line = raw.strip();
            Matcher amount = PRICE.compiled().matcher(line);
            Matcher name = BIDDER.compiled().matcher(line);
            Matcher ends = ENDS.compiled().matcher(line);
            Matcher result = STATUS.compiled().matcher(line);
            if (amount.matches()) {
                long coins = Long.parseLong(amount.group("coins").replace(",", ""));
                if (amount.group("kind").startsWith("Your")) {
                    own = coins;
                } else {
                    price = coins;
                    if (amount.group("bidder") != null) bidder = amount.group("bidder");
                }
            } else if (name.matches()) {
                bidder = name.group("name");
            } else if (ends.matches()) {
                deadline = now + unit(ends, "d") * 86400 + unit(ends, "h") * 3600
                        + unit(ends, "m") * 60 + unit(ends, "s");
            } else if (result.matches()) {
                status = state(result.group("state"));
            }
        }
        if (price == 0 && own == 0 && deadline == 0 && status == null) return false;
        // A fresh countdown after a completed listing belongs to a new auction of this name.
        if (deadline > now && end != 0 && end <= now && status != State.EXPIRED && status != State.ENDED) {
            state = State.VIEWED;
            mine = top = 0;
            id = "";
            warned = false;
        }
        seen = now;
        id = slot.skyblockId().orElse(id);
        if (price > 0) top = price;
        if (own > 0) mine = own;
        if (status == State.EXPIRED || status == State.ENDED) {
            if (end == 0 || end > now) end = now;
            state = status;
            return true;
        }
        if (deadline > 0) end = deadline;
        if (status != null) state = status;
        else if (bidder.equalsIgnoreCase("You")) state = State.LEADING;
        else if ((price > 0 || own > 0) && mine > 0 && top >= mine) {
            state = top == mine ? State.LEADING : State.OUTBID;
        }
        else if (!active() && (menu.equals("your_bids") || own > 0)) state = State.UNKNOWN;
        if (state == State.LEADING && price > 0) mine = price;
        return true;
    }

    String encode() {
        return end + "\t" + mine + "\t" + top + "\t" + seen + "\t" + state + "\t" + warned + "\t" + id + "\t" + item;
    }

    static void restore(String snapshot, Map<String, AuctionBid> bids) {
        bids.clear();
        for (String line : snapshot.lines().toList()) {
            String[] fields = line.split("\t", 8);
            if (fields.length != 8) continue;
            try {
                AuctionBid bid = new AuctionBid(fields[7]);
                bid.end = Long.parseLong(fields[0]);
                bid.mine = Long.parseLong(fields[1]);
                bid.top = Long.parseLong(fields[2]);
                bid.seen = Long.parseLong(fields[3]);
                bid.state = State.valueOf(fields[4]);
                bid.warned = Boolean.parseBoolean(fields[5]);
                bid.id = fields[6];
                bids.put(bid.item, bid);
            } catch (IllegalArgumentException ignored) {
                // Keep other entries if one row is damaged.
            }
        }
    }
}
