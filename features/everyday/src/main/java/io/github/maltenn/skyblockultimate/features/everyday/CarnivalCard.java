package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record CarnivalCard(CarnivalRun run, CarnivalBook book, FruitBoard board, FruitSolver.Result advice,
                    FishMarks fish, ShootoutMarks shoot, int finished, boolean record, boolean goals, long today) {
    private static String format(long n) { return String.format(Locale.US,"%,d",n); }

    Element content(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (run.score > 0) rows.add(Ui.row("Score",format(run.score)
                + (run.earned() > 0 ? " · " + format(run.earned()) + " tokens" : "")));
        if (run.playing()) {
            if (run.time > 0) rows.add(Ui.row("Time left",run.time + "s"));
            switch (run.game) {
                case FRUIT -> {
                    if (board.digs > 0) rows.add(Ui.row("Digs",board.digs + "/15 · next ×" + board.multiplier()
                            + (board.previous() == FruitBoard.Fruit.Coconut ? ", bombs are safe" : "")));
                    if (advice != null && advice.pick() >= 0) {
                        rows.add(Ui.row("Use " + advice.mode(),"~" + advice.expected() + " points"
                                + (advice.low() ? " · a guess" : "")));
                    }
                    if (!run.fruits.isEmpty()) {
                        String observed = board.unique() + "/" + FruitBoard.Fruit.values().length;
                        // The sidebar's denominator is unconfirmed. Never use it to change the deck.
                        rows.add(Ui.row("Fruits",run.fruits + (observed.equals(run.fruits) || board.unique() == 0
                                ? "" : " · " + board.unique() + " kinds dug")));
                    }
                }
                case FISH -> {
                    if (run.streak > 0) rows.add(Ui.row("Streak",format(run.streak)));
                    if (fish.count() > 0) rows.add(Ui.row("Yellow Fish seen",format(fish.count())));
                }
                case SHOOT -> {
                    boolean accuracy = !run.accuracy.isEmpty() && Double.parseDouble(run.accuracy) > 0;
                    if (run.kills > 0) rows.add(Ui.row("Kills",format(run.kills) + (accuracy ? " · " + run.accuracy + "% hit" : "")));
                    else if (accuracy) rows.add(Ui.row("Accuracy",run.accuracy + "%"));
                }
            }
            if (goals) progress(rows);
        } else {
            if (record) rows.add(Ui.hint("New best"));
            if (finished > 0) rows.add(Ui.row("Goals finished",format(finished),Tone.SUCCESS));
        }
        var live = List.copyOf(rows);
        rows.clear();
        if (expanded) {
            if (run.tokens > 0) rows.add(Ui.symbolRow("Carnival Tokens",format(run.tokens)));
            rows.add(Ui.row("Daily tickets",book.claimed == today ? "Claimed" : "Unclaimed"));
            for (var g : CarnivalGame.values()) {
                long best = book.best.getOrDefault(g,0L);
                if (best > 0) rows.add(Ui.row(g.title + " best",format(best)));
            }
            if (book.goals.read && book.goals.done.size() < 15) rows.add(Ui.row("Goals left",format(15-book.goals.done.size())));
            if (run.game == CarnivalGame.FRUIT && run.playing()) {
                for (var f : FruitBoard.Fruit.values()) {
                    int left = f.count-board.count(f,false);
                    if (left > 0) rows.add(Ui.row(f.name(),left + " not dug up"));
                }
            }
        }
        // Keep each game's live readings together when the HUD folds extra sections.
        var sections = new ArrayList<Element>();
        if (!live.isEmpty()) sections.add(Element.column(Ui.ROW_GAP, live));
        if (!rows.isEmpty()) sections.add(Element.column(Ui.ROW_GAP, rows));
        return Ui.card(Ui.header(run.game.title),sections);
    }

    private void progress(List<Element> rows) {
        int count = 0;
        for (var g : CarnivalGoals.Goal.values()) {
            if (g.game != run.game || book.goals.done.contains(g)) continue;
            long current = switch (g.measure) {
                case GAMES -> book.goals.read ? book.goals.games.getOrDefault(g.game,0) : 0;
                case SCORE -> run.score;
                case APPLES -> board.count(FruitBoard.Fruit.Apple,true);
                case UNIQUE -> board.unique();
                case DRAGON -> board.count(FruitBoard.Fruit.Dragonfruit,true);
                case FISH -> run.fish;
                case YELLOW -> 0; // Seeing a head does not mean the player caught it.
                case STREAK -> run.streak;
                case KILLS -> run.kills;
                case DIAMOND -> run.diamonds;
                case LAMPS -> shoot.earlyExtinctions;
            };
            if (current <= 0) continue;
            boolean estimate = switch (g.measure) {
                case FISH, DIAMOND, LAMPS -> true;
                default -> false;
            };
            boolean reached = current >= g.target && !estimate;
            rows.add(Ui.row("Goal " + g.measure.name().toLowerCase(Locale.ROOT),
                    (estimate ? "~" : "") + format(current) + "/" + format(g.target) + (reached ? " done" : ""),
                    reached ? Tone.SUCCESS : Tone.NEUTRAL));
            if (++count == 3) break;
        }
    }
}
