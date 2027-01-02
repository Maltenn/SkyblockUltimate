package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * One display name per profile. Zero means unknown for amounts and deadlines. A countdown of days shows whole hours at
 * best, so {@code end} is the earliest end and {@code slack} how many seconds later it may be.
 */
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
    BidCopy copy;
    long end, slack, mine, top, seen;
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
        return end == 0 ? now - seen >= 14 * 86400 : now - end - slack >= 600;
    }

    /** The end has surely passed. */
    boolean over(long now) {
        return end != 0 && end + slack <= now;
    }

    /** Seconds to the end. With an unsure end first the least, then the most it can still be. */
    long left(long now) {
        return end == 0 ? 0 : end > now ? end - now : Math.max(0, end + slack - now);
    }

    private static long unit(Matcher matcher, String group) {
        return matcher.group(group) == null ? 0 : Long.parseLong(matcher.group(group));
    }

    /** What an auction's status line says, for a mark on its slot. Empty while it runs without a word on it. */
    static Optional<State> status(MenuItem slot) {
        for (String raw : slot.lore()) {
            Matcher result = STATUS.compiled().matcher(raw.strip());
            if (result.matches()) return Optional.of(state(result.group("state")));
        }
        return Optional.empty();
    }

    private static State state(String words) {
        String text = words.toLowerCase(Locale.ROOT);
        if (text.endsWith("expired")) return State.EXPIRED;
        if (text.endsWith("outbid")) return State.OUTBID;
        if (text.endsWith("leading") || text.endsWith("winning") || text.endsWith("bidder")) return State.LEADING;
        return State.ENDED;
    }

    /** What the lore of one auction says. {@code status} is null when it has none. */
    record Lore(long price, long own, String bidder, State status, long end, long slack) {
        boolean over() {
            return status == State.EXPIRED || status == State.ENDED;
        }

        static Lore read(MenuItem slot, long now) {
            String bidder = "";
            State status = null;
            long price = 0, own = 0, deadline = 0, slack = 0;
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
                    slack = ends.group("m") != null || ends.group("s") != null ? 0 : ends.group("h") != null ? 3600 : 86400;
                } else if (result.matches()) {
                    status = state(result.group("state"));
                }
            }
            return new Lore(price, own, bidder, status, deadline, slack);
        }
    }

    /** Ignore controls and unrelated lore. A viewed item alone is never evidence of our bid. */
    boolean read(MenuItem slot, String menu, long now) {
        Lore lore = Lore.read(slot, now);
        String bidder = lore.bidder;
        State status = lore.status;
        long price = lore.price, own = lore.own, deadline = lore.end;
        if (price == 0 && own == 0 && deadline == 0 && status == null) return false;
        // A fresh countdown after a completed listing belongs to a new auction of this name.
        if (deadline > now && over(now) && status != State.EXPIRED && status != State.ENDED) {
            state = State.VIEWED;
            mine = top = 0;
            id = "";
            copy = null;
            warned = false;
        }
        seen = now;
        String nextId = slot.skyblockId().orElse(id);
        if (!id.isEmpty() && !id.equals(nextId)) copy = BidCopy.MIXED;
        id = nextId;
        if (price > 0) top = price;
        if (own > 0) mine = own;
        if (status == State.EXPIRED || status == State.ENDED) {
            if (end == 0 || end + slack > now) end = now;
            slack = 0;
            state = status;
            copy = null;
            return true;
        }
        if (deadline > 0) {
            if (slack > 0 && lore.slack == 0) warned = false; // the exact end is known now
            end = deadline;
            slack = lore.slack;
        }
        if (status != null) state = status;
        else if (bidder.equalsIgnoreCase("You")) state = State.LEADING;
        else if ((price > 0 || own > 0) && mine > 0 && top >= mine) {
            state = top == mine ? State.LEADING : State.OUTBID;
        }
        else if (!active() && (menu.equals("your_bids") || own > 0)) state = State.UNKNOWN;
        if (state == State.LEADING && price > 0) mine = price;
        return true;
    }

    // Keep the original eight fields intact. Bind the extra facts to this revision in case an older
    // client has since replaced a bid of the same name without updating the second label.
    String encodeCopy() {
        return java.util.Objects.hash(encode(), copy) + "\t" + copy.key() + "\t" + copy.stars() + "\t" + copy.recombobulated()
                + "\t" + copy.count() + "\t" + copy.tier() + "\t" + copy.extra() + "\t" + copy.signature() + "\t" + item;
    }

    static void restoreCopies(String snapshot, Map<String, AuctionBid> bids) {
        for (String line : snapshot.lines().toList()) {
            String[] f = line.split("\t", 9);
            if (f.length != 9) continue;
            AuctionBid bid = bids.get(f[8]);
            if (bid == null) continue;
            try {
                BidCopy copy = new BidCopy(f[1], Integer.parseInt(f[2]), Boolean.parseBoolean(f[3]),
                        Integer.parseInt(f[4]), f[5], Boolean.parseBoolean(f[6]), Integer.parseInt(f[7]));
                if (copy.count() <= 0 || copy.stars() < 0 || copy.stars() > 10) continue;
                bid.copy = copy;
                if (!bid.encodeCopy().equals(line)) bid.copy = null;
            } catch (NumberFormatException ignored) {
                // One damaged copy cannot cost the player a bid.
            }
        }
    }

    String encode() {
        return end + (slack > 0 ? "~" + slack : "") + "\t" + mine + "\t" + top + "\t" + seen + "\t" + state + "\t" + warned + "\t" + id + "\t" + item;
    }

    static void restore(String snapshot, Map<String, AuctionBid> bids) {
        bids.clear();
        for (String line : snapshot.lines().toList()) {
            String[] fields = line.split("\t", 8);
            if (fields.length != 8) continue;
            try {
                AuctionBid bid = new AuctionBid(fields[7]);
                int unsure = fields[0].indexOf('~');
                bid.end = Long.parseLong(unsure < 0 ? fields[0] : fields[0].substring(0, unsure));
                bid.slack = unsure < 0 ? 0 : Long.parseLong(fields[0].substring(unsure + 1));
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
