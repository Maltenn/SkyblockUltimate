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
    /** Seconds of this session already added to the saved activity. */
    long counted;

    /** @param counted the session outlives this basket: its seconds so far are already in the saved activity */
    ProfitBasket(long counted) {
        this.counted = counted;
    }

    boolean inWindow(long now, long seconds) {
        return lastMatch >= now - seconds * 1000;
    }

    long apply(Tracker tracker, long now, Move move, PickupBook.Source source, boolean credit, boolean compact) {
        String key = move.key();
        var change = new PickupBook.Change(key, key, move.name(), move.delta(),
                compact ? PickupBook.Source.SACK : source, 0);
        var result = book.accept(now, change, 0, Set.of(), credit && !compact);
        long count = (long) tracker.session(key);
        long delta = Math.max(-count, compact ? move.delta() : result.gainedDelta());
        if (delta != 0) tracker.add(key, delta);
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
