package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** What we add to one look at the Bingo Card menu, built once per change. */
final class BingoMenu {
    private static final int TIP_WIDTH = 44;
    private static final int TIP_LINES = 4;
    private static final int PANEL_GOALS = 10;
    private static final int PANEL_WIDTH = 24;

    final Menu menu;
    private final Map<Integer, SlotDecoration> marks = new HashMap<>();
    private final Map<Integer, List<MenuLine>> tips = new HashMap<>();
    private final Map<Element, String> buttons = new IdentityHashMap<>();
    private final Element panel;

    BingoMenu(Menu menu, BingoSheet sheet, List<BingoGoal> open, Set<String> pins) {
        this.menu = menu;
        for (var item : menu.items()) {
            var goal = sheet.at(item.slot()).orElse(null);
            if (goal == null) continue;
            var guide = BingoGuides.find(goal);
            mark(goal, guide.filter(g -> !g.otherAmount()).map(BingoGuides.Guide::difficulty)).ifPresent(m -> marks.put(goal.slot(), m));
            if (!goal.done()) guide.ifPresent(g -> tips.put(goal.slot(), tips(goal, g, BingoSheet.textEnd(item.lore()))));
        }
        panel = panel(sheet, open, pins);
    }

    private static Optional<SlotDecoration> mark(BingoGoal goal, Optional<BingoGuides.Difficulty> difficulty) {
        // Only the corner: the slot text may already say which place the player finished in.
        if (goal.done()) return Optional.of(SlotDecoration.corner("✔", TooltipLine.GREEN));
        if (goal.community()) {
            return goal.top() < 0 ? Optional.empty()
                    : Optional.of(SlotDecoration.text(BingoGoal.percent(goal.top()), TooltipLine.GOLD));
        }
        return difficulty.map(d -> SlotDecoration.highlight(0x60000000 | rgb(d)));
    }

    private static int rgb(BingoGuides.Difficulty difficulty) {
        return switch (difficulty) {
            case EASY -> TooltipLine.GREEN;
            case MEDIUM -> TooltipLine.YELLOW;
            case HARD -> TooltipLine.RED;
        };
    }

    private static List<MenuLine> tips(BingoGoal goal, BingoGuides.Guide guide, int after) {
        var lines = new ArrayList<MenuLine>();
        String name = guide.difficulty().name();
        // Written for another amount: how hard this one is, nobody said.
        if (guide.otherAmount()) add(lines, after, "Tip from " + guide.month() + ", for: " + guide.was(), TooltipLine.AQUA);
        else lines.add(new MenuLine(after, new TooltipLine(name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT)
                + " · tip from " + guide.month(), rgb(guide.difficulty()))));
        if (goal.hidden()) add(lines, after, "Back then: " + guide.was(), TooltipLine.AQUA);
        add(lines, after, guide.how(), TooltipLine.GRAY);
        return List.copyOf(lines);
    }

    private static void add(List<MenuLine> lines, int after, String text, int rgb) {
        for (String part : BingoGuides.wrap(text, TIP_WIDTH, Integer.MAX_VALUE)) {
            var line = new TooltipLine(part, rgb);
            lines.add(new MenuLine(after, lines.size() > TIP_LINES ? line.asDetail() : line));
        }
    }

    private Element panel(BingoSheet sheet, List<BingoGoal> open, Set<String> pins) {
        var rows = new ArrayList<Element>();
        sheet.nearest().ifPresent(near -> rows.add(Ui.row(near.line().label(), Bingo.bonus(near), Tone.INFO)));
        for (var goal : sheet.goals()) {
            if (!goal.community() || goal.top() < 0) continue;
            rows.add(Ui.row(shorten(goal.name()), "Top " + BingoGoal.percent(goal.top())
                    + (goal.topBefore() < 0 ? "" : ", was " + BingoGoal.percent(goal.topBefore()))));
        }
        if (!open.isEmpty()) rows.add(Ui.hint("Click a goal to pin it"));
        for (var goal : open.subList(0, Math.min(PANEL_GOALS, open.size()))) {
            Element row = Ui.line((pins.contains(goal.name()) ? "★ " : "☆ ") + shorten(goal.name()));
            buttons.put(row, goal.name());
            rows.add(row);
        }
        if (open.size() > PANEL_GOALS) rows.add(Ui.hint("+" + (open.size() - PANEL_GOALS) + " more"));
        return rows.isEmpty() ? Element.EMPTY
                : Ui.card(Ui.header("Bingo", Ui.value(sheet.done() + "/" + sheet.total())), rows);
    }

    private static String shorten(String name) {
        return name.length() <= PANEL_WIDTH ? name : name.substring(0, PANEL_WIDTH - 1).stripTrailing() + "…";
    }

    Optional<SlotDecoration> mark(int slot) {
        return Optional.ofNullable(marks.get(slot));
    }

    List<MenuLine> tips(int slot) {
        return tips.getOrDefault(slot, List.of());
    }

    Element panel() {
        return panel;
    }

    Optional<PanelPart> part(Element element, Consumer<String> pin) {
        return Optional.ofNullable(buttons.get(element)).map(name -> PanelPart.local(() -> pin.accept(name)));
    }
}
