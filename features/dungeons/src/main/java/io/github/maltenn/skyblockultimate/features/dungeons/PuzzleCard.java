package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

import io.github.maltenn.skyblockultimate.features.dungeons.PuzzleEntry.State;

final class PuzzleCard {
    private PuzzleCard() {}

    record View(List<PuzzleEntry> entries, int declared, int read, boolean who, boolean hideDone, long seconds) {
        long count(State state) {
            return entries.stream().filter(e -> e.state() == state).count();
        }

        String status() {
            if (entries.isEmpty()) return "none";
            if (count(State.FAILED) > 0) return "has_failed";
            return count(State.SOLVED) == entries.size() && entries.size() >= declared ? "all_done" : "open";
        }

        List<PuzzleEntry> rows() {
            return entries.stream()
                    .filter(e -> !hideDone || e.state() != State.SOLVED || seconds - e.changedAt() < 30)
                    .sorted(Comparator.comparing(PuzzleEntry::state)).toList();
        }

        Element render() {
            var puzzles = rows();
            var body = new ArrayList<Element>();
            int limit = read < declared ? 7 : 8;
            if (puzzles.size() > limit) limit--;
            for (var entry : puzzles.subList(0, Math.min(limit, puzzles.size()))) {
                String player = who ? entry.who() : "";
                body.add(switch (entry.state()) {
                    case OPEN -> Ui.row(entry.name(), "Open");
                    case SOLVED -> Ui.row(entry.name(), player.isEmpty() ? "Done" : "Done · " + player, Tone.SUCCESS);
                    case FAILED -> Ui.row(entry.name(), player.isEmpty() ? "Failed" : "Failed · " + player, Tone.DANGER);
                    case UNKNOWN -> Ui.row(entry.name(), "Not known", Tone.NEUTRAL);
                });
            }
            if (read < declared) body.add(Ui.hint(read + " of " + declared + " puzzles read"));
            if (puzzles.size() > limit) body.add(Ui.hint("+" + (puzzles.size() - limit) + " more"));
            String open = count(State.OPEN) + " open" + (count(State.FAILED) > 0 ? " · " + count(State.FAILED) + " failed" : "");
            return Ui.card(Ui.header("Puzzles", switch (status()) {
                case "all_done" -> Ui.value("All done", Tone.SUCCESS);
                case "has_failed" -> Ui.value(count(State.FAILED) + " failed", Tone.DANGER);
                default -> Ui.value(open);
            }), body);
        }
    }

    static Element preview() {
        return new View(PuzzleBoard.read(List.of("Water Board: [✦]", "Blaze: [✔] (Alex)",
                "Tic Tac Toe: [✖] (Player1)")), 3, 3, true, false, 0).render();
    }
}
