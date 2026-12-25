package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.Optional;

/** All timestamps are epoch seconds. A zero end means no countdown has been read. */
record StonksRound(long early, long late, Long bid, Long position, boolean opened,
                   boolean reminded, boolean told, long lastBidAt) {
    static final StonksRound EMPTY = new StonksRound(0, 0, null, null, false, false, false, 0);
    private static final long MONTH = 37_200;

    boolean ended(long now) { return late != 0 && now >= late; }
    boolean hasBid() { return bid != null && bid > 0; }

    StonksRound read(StonksReading reading, long now) {
        var left = reading.left();
        long from = left == null ? 0 : now + left.seconds();
        long until = left == null ? 0 : from + left.unit();
        return merge(new StonksRound(from, until, reading.bid(), reading.position(), true, false, false, 0));
    }

    /** Also used when a profile arrives after the paper. Preserve this round's saved alert flags. */
    StonksRound merge(StonksRound newer) {
        long from = early;
        long until = late;
        if (newer.late != 0) {
            if (late != 0 && (newer.early > late + 300 || early > newer.late + 300)) return newer;
            from = Math.max(early, newer.early);
            until = Math.min(late, newer.late);
            if (until <= from) {
                from = newer.early;
                until = newer.late;
            }
        }
        Long amount = newer.bid == null ? bid : newer.bid;
        Long rank = newer.position == null ? position : newer.position;
        if (amount != null && amount == 0) rank = null;
        return new StonksRound(from, until, amount, rank, opened || newer.opened,
                reminded || newer.reminded, told || newer.told, Math.max(lastBidAt, newer.lastBidAt));
    }

    StonksRound bid(long amount, boolean increase, long now) {
        if (amount <= 0) return this;
        if (ended(now)) return increase ? this : EMPTY.bid(amount, false, now);
        if (increase && (!hasBid() || bid > Long.MAX_VALUE - amount)) return this;
        return new StonksRound(early, late, increase ? bid + amount : amount, position, opened, reminded, told, now);
    }

    StonksRound markReminder() {
        return new StonksRound(early, late, bid, position, opened, true, told, lastBidAt);
    }

    StonksRound markResult() {
        return new StonksRound(early, late, bid, position, opened, reminded, true, lastBidAt);
    }

    long guess(long now, Optional<Election.Snapshot> election) {
        if (!ended(now) || now >= late + MONTH || election.isEmpty()) return 0;
        var snapshot = election.get();
        if (!exchange(snapshot)) return 0;
        var term = Election.Term.at(Instant.ofEpochSecond(now));
        if (early < term.start().getEpochSecond()) return 0;
        return Math.min(late + MONTH, term.end().getEpochSecond());
    }

    /**
     * When the round nobody has read ends, 0 without the perk. A round lasts a SkyBlock month and is taken to end
     * with it, as SkyHanni's StonksAuctionTimer does; an estimate either way.
     */
    static long unread(long now, Optional<Election.Snapshot> election) {
        if (election.isEmpty() || !exchange(election.get())) return 0;
        long into = Math.floorMod(now - SkyblockCalendar.EPOCH_SECOND, MONTH);
        return Math.min(now - into + MONTH, Election.Term.at(Instant.ofEpochSecond(now)).end().getEpochSecond());
    }

    private static boolean exchange(Election.Snapshot snapshot) {
        return snapshot.perks().stream().anyMatch(StonksRound::exchange)
                || snapshot.minister().map(Election.Minister::perk).filter(StonksRound::exchange).isPresent();
    }

    private static boolean exchange(Election.Perk perk) { return perk.name().equals("Stock Exchange"); }
}
