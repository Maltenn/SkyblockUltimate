package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Estimates from team deltas. A teammate's find just after our click can look like ours.
 * Item pickups have no signal and normally count for others until the summary.
 */
final class SecretLedger {
    static final long EVIDENCE_WINDOW_MS = 3000;
    record Addition(int team, boolean mine, String kind) {}
    private record Evidence(String kind, long atMillis) {}

    private final ArrayDeque<Evidence> pending = new ArrayDeque<>();
    private int baseline = -1;
    private int team;
    private int mine;
    private int others;
    private int estimate;
    private String source = "estimate";
    private boolean alone;

    int team() { return team; }
    int mine() { return mine; }
    int others() { return others; }
    String source() { return source; }
    int error() { return mine - estimate; }
    /** In a party of one nobody else can have found it. */
    void alone(boolean alone) { this.alone = alone; }
    boolean known() { return baseline >= 0; }

    private void expire(long now) {
        while (!pending.isEmpty() && now - pending.getFirst().atMillis() > EVIDENCE_WINDOW_MS) {
            pending.removeFirst();
        }
    }

    void evidence(String kind, long now) {
        expire(now);
        if (pending.size() == 16) pending.removeFirst();
        pending.addLast(new Evidence(kind, now));
    }

    void cancelLatest(String... kinds) {
        var accepted = List.of(kinds);
        var it = pending.descendingIterator();
        while (it.hasNext()) {
            if (accepted.contains(it.next().kind())) {
                it.remove();
                return;
            }
        }
    }

    List<Addition> team(int count, long now) {
        expire(now);
        if (!known() || count < team) {
            baseline = count;
            team = count;
            pending.clear();
            return List.of();
        }
        List<Addition> additions = new ArrayList<>();
        while (team < count) {
            Evidence signal = pending.pollFirst();
            if (signal == null && !alone) others++;
            else mine++;
            additions.add(new Addition(++team, signal != null || alone, signal == null ? "unknown" : signal.kind()));
        }
        return additions;
    }

    /** The game's own number wins: a tab list that was late or unreadable at the end knows of fewer secrets. */
    void settle(int exact) {
        estimate = mine;
        mine = exact;
        team = Math.max(team, exact);
        others = team - mine;
        source = "hypixel";
        pending.clear();
    }
}
