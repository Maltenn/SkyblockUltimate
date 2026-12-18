package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.ChronoFrame.Phase.*;

import java.util.*;

final class ChronoBoard {
    private ChronoFrame.Phase phase = NONE;
    private Set<ChronoColor> lit = Set.of();
    private final List<ChronoColor> heard = new ArrayList<>();
    private List<ChronoColor> known = List.of();
    private List<ChronoColor> sequence = List.of();
    private int round;
    private int position;
    private int[] runs = new int[0];
    private boolean clicked;
    private boolean ambiguous;
    private boolean repaired;
    private boolean trusted;
    private boolean previous;

    void accept(ChronoFrame frame) {
        if (frame.phase() == NONE) return;
        if (frame.phase() == WATCH && phase != WATCH) {
            previous = phase == REPEAT && trusted;
            known = previous ? sequence : List.of();
            heard.clear();
            position = 0;
            clicked = ambiguous = repaired = trusted = false;
            round = 0;
            lit = Set.of();
        }
        phase = frame.phase();
        round = frame.round().orElse(round);
        if (phase == WATCH || (!clicked && heard.size() < round)) {
            var fresh = EnumSet.noneOf(ChronoColor.class);
            fresh.addAll(frame.lit());
            fresh.removeAll(lit);
            if (!fresh.isEmpty()) {
                ambiguous = fresh.size() > 1;
                if (!ambiguous) heard.add(fresh.iterator().next());
            }
        }
        lit = frame.lit();
        if (!clicked) {
            check();
            if (trusted) {
                runs = new int[sequence.size()];
                for (int i = runs.length - 1; i >= 0; i--) {
                    runs[i] = i + 1 < runs.length && sequence.get(i) == sequence.get(i + 1)
                            ? runs[i + 1] + 1 : 1;
                }
            }
        }
    }

    private void check() {
        sequence = List.copyOf(heard);
        repaired = trusted = false;
        if (phase != REPEAT) return;
        if ((previous && heard.size() == known.size() + 1 && heard.subList(0, known.size()).equals(known))
                || (round > 0 && heard.size() == round)) {
            trusted = true;
        } else if (!ambiguous && !heard.isEmpty() && heard.size() < round && known.size() + 1 == round) {
            // The final observation supplies the new beat. Earlier ones must fit the old prefix.
            int matched = 0;
            for (var color : known) {
                if (matched < heard.size() - 1 && heard.get(matched) == color) matched++;
            }
            if (matched == heard.size() - 1) {
                var restored = new ArrayList<>(known);
                restored.add(heard.getLast());
                sequence = List.copyOf(restored);
                repaired = trusted = true;
            }
        }
    }

    void clicked(ChronoColor color) {
        if (phase != REPEAT) return;
        clicked = true;
        if (next().orElse(null) == color) position++;
    }

    List<ChronoColor> sequence() { return sequence; }
    int position() { return position; }
    int round() { return round; }
    ChronoFrame.Phase phase() { return phase; }
    boolean trusted() { return trusted; }
    boolean repaired() { return repaired; }
    boolean done() { return trusted && position == sequence.size(); }

    Optional<ChronoColor> next() {
        return trusted && !done() ? Optional.of(sequence.get(position)) : Optional.empty();
    }

    int nextRun() {
        return trusted && !done() ? runs[position] : 0;
    }

    Optional<ChronoColor> after() {
        int index = position + nextRun();
        return trusted && index < sequence.size() ? Optional.of(sequence.get(index)) : Optional.empty();
    }
}
