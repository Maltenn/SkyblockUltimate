package io.github.maltenn.skyblockultimate.features.garden;

import java.util.*;

/** The queue can change without ending the Garden session. */
final class VisitorBook {
    enum State {
        NEW("New", 0xffffff55), WAITING("Waiting", 0xffaaaaaa),
        READY("Ready", 0xff55ff55), PARTIAL("Partial", 0xffffaa00);

        final String label;
        final int color;

        State(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    record Rare(String item, String reason, OptionalDouble value) {}

    static final class Entry {
        State state = State.NEW;
        List<Rare> rares = List.of();
        boolean firstOffer;
        VisitorOffer offer;
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Set<String> waiting = new LinkedHashSet<>();
    private Map<String, Set<String>> announced = told();
    private String last;

    /** Rewards already announced per visitor. The owner keeps them while the player is away. */
    static Map<String, Set<String>> told() {
        return new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }

    void announced(Map<String, Set<String>> told) {
        announced = told;
    }

    /** Forgets visitors who left while the player was away: they may come back with the same reward. */
    void onlyStill(List<String> names) {
        announced.keySet().removeIf(name -> names.stream().noneMatch(name::equalsIgnoreCase));
    }

    void waiting(List<String> names) {
        for (String previous : waiting) {
            if (!names.contains(previous)) entries.remove(previous);
        }
        waiting.retainAll(names);
        for (String name : names) arrived(name);
        if (!waiting.contains(last)) last = null;
    }

    void arrived(String name) {
        waiting.add(name);
        entry(name);
    }

    Set<String> names() {
        return Collections.unmodifiableSet(waiting);
    }

    Entry entry(String name) {
        return entries.computeIfAbsent(name, ignored -> new Entry());
    }

    List<VisitorOffer> offers() {
        return entries.values().stream().map(e -> e.offer).filter(Objects::nonNull).toList();
    }

    List<Rare> offer(String name, boolean ready, boolean missing, OptionalInt accepted, List<Rare> rares) {
        last = name;
        Entry e = entry(name);
        if (ready) e.state = State.READY;
        else if (missing || e.state != State.PARTIAL) e.state = State.WAITING;
        accepted.ifPresent(count -> e.firstOffer = count == 0);
        return rewards(name, rares);
    }

    List<Rare> rewards(String name, List<Rare> rares) {
        entry(name).rares = List.copyOf(rares);
        var seen = announced.computeIfAbsent(name, ignored -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
        return rares.stream().filter(r -> seen.add(r.item())).toList();
    }

    void partial() {
        if (last != null) entry(last).state = State.PARTIAL;
    }

    void clear() {
        waiting.clear();
        entries.clear();
        last = null;
    }
}
