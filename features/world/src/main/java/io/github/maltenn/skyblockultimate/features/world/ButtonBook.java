package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.ButtonSpots.Spot;
import io.github.maltenn.skyblockultimate.features.world.SoulCatalog.Pos;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which wooden buttons the game has counted. The number in chat is the truth: a button is ticked only when a press or a
 * shot of ours goes with a count. Whether Hypixel keeps the count after the Rift is not known, so ours stays for the
 * session and starts over as soon as the game counts lower.
 */
final class ButtonBook {
    static final int TOTAL = 56;
    /** How long the game may take to answer a press, and how much later than the count a shot button may be seen. */
    static final long REPLY = 3000, LATE = 1500;

    private record Press(long at, boolean clicked) {}

    private final Set<Pos> hit = new HashSet<>();
    private final Map<Pos, Press> pending = new LinkedHashMap<>();
    private int count;
    /** Until when a count without a button still looks for the one it was for. */
    private long owed;

    int count() { return count; }
    boolean complete() { return count >= TOTAL; }
    /** Counted by the game, but we do not know which. */
    int unknown() { return complete() ? 0 : Math.max(0, count - hit.size()); }
    boolean done(Pos button) { return complete() || hit.contains(button); }
    List<Pos> left(Spot spot) { return spot.buttons().stream().filter(b -> !done(b)).toList(); }

    /** @param clicked by hand; otherwise seen pressed in just after a shot of ours, which somebody else may have done */
    void press(Pos button, boolean clicked, long now) {
        settle(now);
        // A click on a ticked one is kept too: the game may be about to start over with it.
        if (!ButtonSpots.BUTTONS.contains(button) || !clicked && done(button)) return;
        if (!clicked && now < owed && unknown() > 0) {
            hit.add(button);
            owed = 0;
        } else pending.putIfAbsent(button, new Press(now, clicked));
    }

    void counted(long number, long now) {
        settle(now);
        int next = Math.clamp(number, 0, TOTAL);
        // The same number for a button we have not ticked, while we know all it counted: also a new start.
        boolean again = next == count && unknown() == 0
                && pending.entrySet().stream().anyMatch(e -> e.getValue().clicked() && !hit.contains(e.getKey()));
        if (next < count || again) hit.clear();
        count = next;
        owed = 0;
        if (complete()) {
            pending.clear();
            return;
        }
        if (unknown() == 0) return;
        var first = pending.keySet().stream().filter(b -> !hit.contains(b)).findFirst();
        first.ifPresentOrElse(button -> {
            pending.remove(button);
            hit.add(button);
        }, () -> owed = now + LATE);
    }

    /** A click the game says nothing to, while it has counted more than we know: that button was done before. */
    void settle(long now) {
        pending.entrySet().removeIf(entry -> {
            if (now - entry.getValue().at() < REPLY) return false;
            if (entry.getValue().clicked() && unknown() > 0) hit.add(entry.getKey());
            return true;
        });
    }
}
