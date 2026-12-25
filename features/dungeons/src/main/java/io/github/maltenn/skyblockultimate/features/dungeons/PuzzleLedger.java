package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

import io.github.maltenn.skyblockultimate.features.dungeons.PuzzleEntry.State;

/** Run-local history. Only terminal tab states can correct a result received in chat. */
final class PuzzleLedger {
    private final SequencedMap<String, PuzzleEntry> entries = new LinkedHashMap<>();
    private final Set<String> fromChat = new HashSet<>();
    private final Set<String> failed = new HashSet<>();
    private final Set<String> visible = new HashSet<>();
    private final Map<String, EnumSet<State>> reported = new HashMap<>();
    private int declared;
    private boolean cleared;

    List<PuzzleEntry> entries() {
        // Chat-only results have no tab position yet.
        return entries.values().stream().sorted(Comparator.comparing(e -> fromChat(e.key()))).toList();
    }
    int declared() { return declared; }
    int read() { return visible.size(); }
    boolean stale(String key) { return !visible.contains(key) && !fromChat.contains(key); }
    boolean fromChat(String key) { return fromChat.contains(key); }

    List<PuzzleEntry> board(List<PuzzleEntry> rows, OptionalInt count, long seconds) {
        boolean first = entries.isEmpty();
        declared = count.orElse(declared);
        visible.clear();
        for (var row : rows) visible.add(row.key());
        var changes = new ArrayList<PuzzleEntry>();
        // Assign first tab positions in the order in which the rooms actually appear.
        for (var row : rows) {
            // Retire one missing placeholder when a new room is revealed.
            if (!entries.containsKey(row.key()) || fromChat.contains(row.key())) {
                var placeholder = entries.values().stream()
                        .filter(e -> e.name().equals("???") && !e.state().finished() && stale(e.key())).findFirst();
                placeholder.ifPresent(e -> {
                    entries.remove(e.key());
                    reported.remove(e.key());
                });
            }
            var old = entries.get(row.key());
            if (fromChat.remove(row.key())) entries.putLast(row.key(), old);
            State state = row.state();
            if (state == State.FAILED) {
                failed.add(row.key());
            } else if (failed.remove(row.key()) && state == State.OPEN) {
                // The tab itself showed the failure and now an open room: Architect's First Draft.
                reported.remove(row.key());
                update(row.name(), row.key(), state, "", seconds, changes);
                continue;
            }
            if (old != null && old.state().finished() && !state.finished()) state = old.state();
            String who = row.who().isEmpty() && old != null ? old.who() : row.who();
            update(row.name(), row.key(), state, who, seconds, changes);
        }
        // Everything solved at first sight happened before we (re)joined.
        if (first && solved()) cleared = true;
        return changes;
    }

    List<PuzzleEntry> chat(String name, State state, String player, long seconds) {
        String key = PuzzleNaming.key(name);
        var old = entries.get(key);
        if (old == null) fromChat.add(key);
        if (old != null && old.state().finished()) {
            if (old.state() != state || !old.who().isEmpty()) return List.of();
        }
        var changes = new ArrayList<PuzzleEntry>();
        update(old == null ? name : old.name(), key, state, player, seconds, changes);
        return changes;
    }

    private void update(String name, String key, State state, String who, long seconds, List<PuzzleEntry> changes) {
        var old = entries.get(key);
        var next = new PuzzleEntry(name, key, state, who, old == null ? seconds : old.firstSeen(),
                old == null || old.state() != state ? seconds : old.changedAt());
        entries.put(key, next);
        // Joining mid-run must not replay the history of already completed rooms.
        if (state.finished() && reported.computeIfAbsent(key, k -> EnumSet.noneOf(State.class)).add(state)
                && (old != null || fromChat(key))) changes.add(next);
    }

    boolean takeCleared() {
        if (cleared || !solved()) return false;
        cleared = true;
        return true;
    }

    private boolean solved() {
        return !entries.isEmpty() && entries.size() >= declared
                && entries.values().stream().allMatch(e -> e.state() == State.SOLVED);
    }

    void reset() {
        entries.clear();
        visible.clear();
        fromChat.clear();
        reported.clear();
        failed.clear();
        declared = 0;
        cleared = false;
    }
}
