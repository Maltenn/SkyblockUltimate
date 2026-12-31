package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.List;
import java.util.Set;

/** One profile's transient evidence. Only the tracker holds the actual counts. */
final class ProfitBasket {
    record Move(String key, String name, long delta) {}

    // Travel gates inventory upstream. Keep pending matches across travel for delayed sack chat.
    private final PickupBook book = new PickupBook(-PickupBook.WARMUP_MS);
    long lastMatch = Long.MIN_VALUE;
    long lastGain = Long.MIN_VALUE;
    boolean partial;

    boolean inWindow(long now, long seconds) {
        return lastMatch >= now - seconds * 1000;
    }

    /** A gain for a rate: held while the player pauses the trackers. */
    long apply(Tracker tracker, long now, Move move, PickupBook.Source source, boolean credit, boolean compact) {
        return apply(tracker, now, move, source, credit, compact, false);
    }

    /** @param state what the player owns, which a pause of the trackers does not stop */
    long apply(Tracker tracker, long now, Move move, PickupBook.Source source, boolean credit, boolean compact,
            boolean state) {
        String key = move.key();
        var change = new PickupBook.Change(key, key, move.name(), move.delta(),
                compact ? PickupBook.Source.SACK : source, 0);
        var result = book.accept(now, change, 0, Set.of(), credit && !compact);
        long count = (long) tracker.session(key);
        long delta = Math.max(-count, compact ? move.delta() : result.gainedDelta());
        if (delta != 0) {
            if (state) tracker.add(key, delta);
            else if (!tracker.count(key, delta)) return 0;
        }
        if (delta > 0) lastGain = now;
        return delta;
    }

    /** Return the product only for an exact, single-material craft. */
    static String product(Move raw, List<Move> batch, Recipes recipes) {
        if (raw.delta() >= 0) return null;
        for (Move gain : batch) {
            if (gain.delta() <= 0) continue;
            if (recipes.size() == 0) {
                if (("Enchanted " + raw.name()).equalsIgnoreCase(gain.name())) return gain.key();
                continue;
            }
            for (Recipe recipe : recipes.producing(gain.key())) {
                if (recipe.kind() != RecipeKind.CRAFTING || recipe.outputs().size() != 1) continue;
                long input = 0;
                for (var part : recipe.inputs()) {
                    if (!part.key().equals(raw.key())) {
                        input = 0;
                        break;
                    }
                    input += part.count();
                }
                long output = recipe.outputs().getFirst().count();
                if (input > 0 && gain.delta() % output == 0 && -raw.delta() % input == 0
                        && -raw.delta() / input == gain.delta() / output) return gain.key();
            }
        }
        return null;
    }
}
