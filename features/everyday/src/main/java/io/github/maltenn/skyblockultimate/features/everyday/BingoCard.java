package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * What the HUD says about the card.
 *
 * @param open goals still to do, the next one first
 * @param how what helps with the first of them
 * @param bonus the nearest row, column or diagonal, empty for none
 * @param craft a new minion the player can craft from what they hold, empty for none
 * @param hintMinutes until a secret goal gets its next hint, below 0 if unknown
 */
record BingoCard(long done, long total, List<Open> open, String how, String bonus, long hintMinutes, String craft) {
    /** @param progress "342/500" where the mod knows it, else empty */
    record Open(String text, String progress, boolean pinned) {}

    static final BingoCard UNREAD = new BingoCard(0, 0, List.of(), "", "", -1, "");
    private static final int WIDTH = 38;
    private static final int SHORT = 2;
    private static final int LONG = 6;

    BingoCard {
        open = List.copyOf(open);
    }

    static Element content(ValueReader values) {
        BingoCard card = values.get(Bingo.CARD).orElse(null);
        if (card == null) return Element.EMPTY;
        if (card.total == 0) return Ui.card("Bingo", Ui.hint("Open /bingo to list your goals"));
        return card.draw(values.get(HudWidget.EXPANDED).orElse(false));
    }

    private Element draw(boolean all) {
        var lines = new ArrayList<Element>();
        for (int i = 0; i < Math.min(open.size(), all ? LONG : SHORT); i++) {
            Open goal = open.get(i);
            String text = (goal.pinned() ? "★ " : "") + goal.text();
            String shown = BingoGuides.wrap(text, WIDTH, 1).getFirst();
            lines.add(goal.progress().isEmpty() ? Ui.line(shown) : Ui.row(shown, goal.progress()));
            if (i == 0 && all) BingoGuides.wrap(how, WIDTH, 4).forEach(line -> lines.add(Ui.hint(line)));
        }
        if (!craft.isEmpty()) lines.add(Ui.row("Craft", craft, Tone.SUCCESS));
        if (all) {
            if (open.size() > LONG) lines.add(Ui.hint("+" + (open.size() - LONG) + " more in /bingo"));
            if (!bonus.isEmpty()) lines.add(Ui.row("Next bonus", bonus, Tone.INFO));
            if (hintMinutes >= 0) {
                lines.add(Ui.row("Next hint", "in " + SkyblockCalendar.countdown(Duration.ofMinutes(hintMinutes))));
            }
        }
        // One column, so the HUD never folds goals into a "+n more" that counts lines.
        return Ui.card(Ui.header("Bingo", Ui.value(done + "/" + total)), List.of(Element.column(Ui.ROW_GAP, lines)));
    }
}
