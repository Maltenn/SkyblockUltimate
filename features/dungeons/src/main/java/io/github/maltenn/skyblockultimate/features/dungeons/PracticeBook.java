package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;
import java.util.stream.Collectors;

/** TermBook's best,ticks,newest,... format, keyed locally so sections can have history too. */
final class PracticeBook {
    private static final TermBook.History EMPTY = new TermBook.History(0, null, List.of());
    private final Map<String, TermBook.History> times = new TreeMap<>();
    private final Map<String, String> efficiency = new HashMap<>();

    PracticeBook(String stored) {
        if (stored.isEmpty()) return;
        try {
            for (String entry : stored.split(";", -1)) {
                String[] pair = entry.split("=", -1);
                if (pair.length != 2 || !PracticeCommand.WORDS.contains(pair[0]) || pair[0].equals("random")
                        || times.containsKey(pair[0])) throw new IllegalArgumentException();
                String[] fields = pair[1].split(",", -1);
                if (fields.length < 3 || fields.length > 22 || !fields[1].isEmpty()) throw new IllegalArgumentException();
                long best = Long.parseLong(fields[0]);
                var recent = Arrays.stream(fields, 2, fields.length).map(Long::valueOf).toList();
                if (best <= 0 || recent.stream().anyMatch(t -> t < best)) throw new IllegalArgumentException();
                times.put(pair[0], new TermBook.History(best, null, recent));
            }
        } catch (IllegalArgumentException broken) {
            reset();
        }
    }

    TermBook.History history(String id) { return times.getOrDefault(id, EMPTY); }
    long last(String id) { return history(id).recent().isEmpty() ? 0 : history(id).recent().getFirst(); }
    String clicks(String id) { return efficiency.get(id); }

    TermBook.Result record(String id, long ms, int used, int optimal) {
        var old = history(id);
        var recent = new ArrayList<>(old.recent());
        recent.addFirst(ms);
        if (recent.size() > 20) recent.removeLast();
        long best = old.best() == 0 ? ms : Math.min(ms, old.best());
        var history = new TermBook.History(best, null, List.copyOf(recent));
        times.put(id, history);
        efficiency.put(id, used + "/" + optimal);
        return new TermBook.Result(old.best(), best, history.median());
    }

    String save() {
        var result = new StringJoiner(";");
        times.forEach((id, h) -> result.add(id + "=" + h.best() + ",,"
                + h.recent().stream().map(Object::toString).collect(Collectors.joining(","))));
        return result.toString();
    }

    void reset() {
        times.clear();
        efficiency.clear();
    }
}
