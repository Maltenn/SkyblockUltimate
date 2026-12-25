package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.OptionalLong;

/**
 * Pairs a bank line in chat with the purse change it caused. The sidebar may follow the chat or come first, and the chat
 * shortens the amount, so both sides wait a few seconds for a partner that fits.
 */
final class BankMoves {
    static final long WINDOW_MILLIS = 5_000;

    private record Move(double coins, double slack, long at) {
        boolean fits(long change) {
            return Math.abs(change - coins) <= slack;
        }
    }

    private record Change(long coins, long at) {}

    private final Deque<Move> moves = new ArrayDeque<>();
    private final Deque<Change> changes = new ArrayDeque<>();

    /** Whether this purse change is a transfer that chat already told us about. */
    boolean purse(long change, long now) {
        forget(now);
        for (Iterator<Move> it = moves.iterator(); it.hasNext(); ) {
            if (it.next().fits(change)) {
                it.remove();
                return true;
            }
        }
        changes.addLast(new Change(change, now));
        return false;
    }

    /** A transfer from chat, positive into the purse. Returns the purse change counted before it, if there was one. */
    OptionalLong moved(double coins, double slack, long now) {
        forget(now);
        Move move = new Move(coins, slack, now);
        for (Iterator<Change> it = changes.descendingIterator(); it.hasNext(); ) {
            Change change = it.next();
            if (move.fits(change.coins)) {
                it.remove();
                return OptionalLong.of(change.coins);
            }
        }
        moves.addLast(move);
        return OptionalLong.empty();
    }

    void clear() {
        moves.clear();
        changes.clear();
    }

    private void forget(long now) {
        moves.removeIf(m -> now - m.at > WINDOW_MILLIS);
        changes.removeIf(c -> now - c.at > WINDOW_MILLIS);
    }
}
