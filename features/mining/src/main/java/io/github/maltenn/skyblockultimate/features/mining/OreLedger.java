package io.github.maltenn.skyblockultimate.features.mining;

import java.util.ArrayDeque;

/** Evidence for one visit, in raw units. A sale never reduces what the player earned. */
final class OreLedger {
    private static final long HISTORY = 65_000;
    private record Batch(long at, long units) {}

    private final ArrayDeque<Batch> gifts = new ArrayDeque<>();
    private final ArrayDeque<Batch> moved = new ArrayDeque<>();
    private final ArrayDeque<Batch> withdrawals = new ArrayDeque<>();
    record Credit(long at, long units, double coins) {}
    private final ArrayDeque<Credit> credits = new ArrayDeque<>();
    private long mined = Long.MIN_VALUE;

    void mined(long now) {
        mined = now;
    }

    void credited(long now, long units, double coins) {
        while (!credits.isEmpty() && credits.getFirst().at < now - HISTORY) credits.removeFirst();
        credits.addLast(new Credit(now, units, coins));
    }

    /** An inventory packet can precede its loot line or /gfs summary. Only undo an exact outstanding pickup. */
    Credit matching(long since, long units) {
        var it = credits.descendingIterator();
        while (it.hasNext()) {
            Credit credit = it.next();
            if (credit.at < since) break;
            if (credit.units == units) {
                it.remove();
                return credit;
            }
        }
        return null;
    }

    void gift(long now, long units) {
        remember(gifts, now, units);
    }

    long inventory(long now, long delta, boolean menu) {
        if (delta < 0) {
            credits.clear();
            remember(moved, now, -delta);
            return 0;
        }
        long fresh = take(moved, now - HISTORY, delta);
        fresh = take(withdrawals, now - 2000, fresh);
        fresh = take(gifts, now - HISTORY, fresh);
        return menu || mined < now - 2000 ? 0 : fresh;
    }

    long sack(long now, long since, long delta) {
        if (delta < 0) {
            remember(withdrawals, now, -delta);
            return 0;
        }
        long fresh = take(moved, since, delta);
        fresh = take(gifts, now - HISTORY, fresh);
        return mined < since ? 0 : fresh;
    }

    private static void remember(ArrayDeque<Batch> queue, long now, long units) {
        take(queue, now - HISTORY, 0);
        queue.addLast(new Batch(now, units));
    }

    private static long take(ArrayDeque<Batch> queue, long since, long units) {
        while (!queue.isEmpty() && queue.getFirst().at < since) queue.removeFirst();
        while (units > 0 && !queue.isEmpty()) {
            Batch batch = queue.removeFirst();
            if (batch.units > units) {
                queue.addFirst(new Batch(batch.at, batch.units - units));
                return 0;
            }
            units -= batch.units;
        }
        return units;
    }
}
