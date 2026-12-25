package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.features.world.ButtonCatalog.Button;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * One profile's wooden buttons. The game only says how many are hit, never which. Which ones follows from the clicks,
 * and a count that does not fit them wins: nobody knows whether Hypixel starts over on a new server.
 */
final class ButtonBook {
    /** How long the line of a click may take. */
    static final long ANSWER_MS = 3000;

    private final TreeSet<Integer> hit = new TreeSet<>();
    /** Hit because a click brought no line: the game had that one already. */
    private final Set<Integer> silent = new HashSet<>();
    private final Map<Integer, Long> clicked = new LinkedHashMap<>();
    private int count;
    private int total = ButtonCatalog.COUNT;

    int count() { return count; }
    int total() { return total; }
    boolean done() { return count >= total; }
    /** A click counts at once. */
    boolean hit(Button button) { return done() || hit.contains(button.index()) || clicked.containsKey(button.index()); }
    /** Buttons the game counts and we have no place for. */
    int unknown() { return done() ? 0 : Math.max(0, count - hit.size()); }

    void click(Button button, long now) {
        if (!hit(button)) clicked.put(button.index(), now);
    }

    /** The game's count after a new one. @return the button that was clicked for it, or 0 */
    int line(int count, int total) {
        int button = 0;
        if (!clicked.isEmpty()) {
            button = clicked.keySet().iterator().next();
            clicked.remove(button);
            hit.add(button);
        }
        boolean over = count < this.count;
        if (hit.size() > count) {
            hit.removeAll(silent);
            silent.clear();
            over |= hit.size() > count;
        }
        if (over) {
            silent.clear();
            hit.clear();
            if (button > 0) hit.add(button);
        }
        this.count = count;
        this.total = total;
        return button;
    }

    /** A button that is pressed in now, while the game counts one that nobody clicked: a shot. */
    boolean shot(Button button) { return unknown() > clicked.size() && !hit(button) && hit.add(button.index()); }

    /** Clicks without a line were hit before. @return whether there was one */
    boolean settle(long now) {
        var late = clicked.entrySet().stream().filter(e -> now - e.getValue() > ANSWER_MS).map(Map.Entry::getKey).toList();
        late.forEach(clicked::remove);
        hit.addAll(late);
        silent.addAll(late);
        return !late.isEmpty();
    }

    /** Clicks that nobody waits for a line of. */
    void drop(long now) { clicked.values().removeIf(at -> now - at > ANSWER_MS); }

    void all(int total) {
        clicked.clear();
        count = this.total = total;
    }

    String places() { return hit.stream().map(String::valueOf).collect(Collectors.joining(",")); }
    String counted() { return count + "/" + total; }

    static ButtonBook restore(Optional<String> places, Optional<String> counted) {
        var book = new ButtonBook();
        try {
            String[] pair = counted.orElse("").split("/", -1);
            if (pair.length != 2) return book;
            int count = Integer.parseInt(pair[0]), total = Integer.parseInt(pair[1]);
            if (count < 0 || count > total || total < 1 || total > 999) return book;
            var hit = new TreeSet<Integer>();
            for (String index : places.orElse("").split(",")) if (!index.isEmpty()) hit.add(Integer.parseInt(index));
            if (!hit.isEmpty() && (hit.first() < 1 || hit.last() > ButtonCatalog.COUNT)) return book;
            book.hit.addAll(hit);
            book.count = count;
            book.total = total;
            return book;
        } catch (NumberFormatException damaged) {
            return book;
        }
    }
}
