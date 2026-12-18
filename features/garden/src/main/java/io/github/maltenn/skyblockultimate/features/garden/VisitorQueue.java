package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

final class VisitorQueue {
    // UNVERIFIED until a recording shows the tab lag and the refusal sequence.
    static final long GRACE_MS = 3_000;
    static final long REFUSE_MS = 15_000;
    enum Outcome { ACCEPTED, REFUSED, LEFT }
    record Result(VisitorStay stay, Outcome outcome, String rarity) {}

    private final Map<String, VisitorStay> stays = new LinkedHashMap<>();
    private record Departure(long time, Outcome outcome) {}
    private final Map<String, Departure> gone = new LinkedHashMap<>();
    private final Set<String> confirmed = new HashSet<>();
    // A confirmation can arrive after tab already dropped the name.
    private final Set<String> settled = new HashSet<>();
    private String open;

    void widget(Optional<Set<String>> widget, long now) {
        if (widget.isEmpty()) return;
        var names = widget.get();
        confirmed.retainAll(names);
        for (String name : names) {
            gone.remove(name);
            if (!confirmed.contains(name)) {
                settled.remove(name);
                stays.computeIfAbsent(name, VisitorStay::new);
            }
        }
        for (String name : stays.keySet()) {
            if (names.contains(name) || gone.containsKey(name)) continue;
            var seen = stays.get(name).lastOpen;
            boolean recent = name.equals(open) || (seen.isPresent() && now - seen.getAsLong() <= REFUSE_MS);
            gone.put(name, new Departure(now, recent ? Outcome.REFUSED : Outcome.LEFT));
        }
    }

    void menu(Optional<VisitorOffer> offer, Menu menu, long now) {
        if (open != null && stays.containsKey(open)) stays.get(open).lastOpen = OptionalLong.of(now);
        String previous = open;
        open = offer.map(VisitorOffer::name).orElse(null);
        if (open != null && !confirmed.contains(open)) {
            if (!open.equals(previous)) settled.remove(open);
            if (settled.contains(open)) return;
            stays.computeIfAbsent(open, VisitorStay::new).observe(offer.orElseThrow(), menu, now);
        }
    }

    Optional<Result> accepted(String name, String rarity) {
        if (!settled.add(name)) return Optional.empty();
        if (gone.remove(name) == null) confirmed.add(name);
        var stay = stays.remove(name);
        return Optional.of(new Result(stay == null ? new VisitorStay(name) : stay,
                Outcome.ACCEPTED, rarity.toLowerCase(Locale.ROOT)));
    }

    Set<String> waiting() {
        Set<String> names = new HashSet<>(stays.keySet());
        names.removeAll(gone.keySet());
        return names;
    }

    boolean pending() {
        return !gone.isEmpty();
    }

    List<Result> settle(long now) {
        List<Result> results = new ArrayList<>();
        gone.entrySet().removeIf(entry -> {
            var departure = entry.getValue();
            if (now - departure.time() < GRACE_MS) return false;
            var stay = stays.remove(entry.getKey());
            settled.add(stay.name);
            results.add(new Result(stay, departure.outcome(), ""));
            return true;
        });
        return results;
    }
}
