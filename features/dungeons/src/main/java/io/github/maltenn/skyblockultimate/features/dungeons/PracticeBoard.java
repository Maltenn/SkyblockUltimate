package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;

final class PracticeBoard {
    enum Result { HIT, MISS, IGNORED }

    private final PracticeKind kind;
    private final String title;
    private final String letter;
    private final PracticeMelody melody;
    private final List<MenuItem> slots;
    private final int best;
    private Map<Integer, Integer> moves;
    private int target = -1;
    private int clicks;
    private int misses;

    PracticeBoard(PracticeKind kind, String title, String letter, List<MenuItem> slots, PracticeMelody melody) {
        this.kind = kind;
        this.title = title;
        this.letter = letter;
        this.slots = slots;
        this.melody = melody;
        if (melody != null) drawMelody();
        best = read();
    }

    PracticeKind kind() { return kind; }
    String title() { return title; }
    int rows() { return slots.size() / 9; }
    List<MenuItem> items() { return List.copyOf(slots); }
    int bestClicks() { return best; }
    int clicks() { return clicks; }
    int misses() { return misses; }
    boolean solved() { return melody == null ? moves.isEmpty() : melody.solved(); }
    Map<Integer, Integer> moves() { return Collections.unmodifiableMap(moves); }

    Menu asMenu() {
        return new Menu(letter == null ? Menu.UNKNOWN : "terminal_starts_with", title,
                Optional.ofNullable(letter), slots.size(), items());
    }

    private Map<Integer, Integer> steps() {
        return SameColorBoard.read(asMenu()).orElseThrow().steps();
    }

    // Signed clicks remaining. Order exposes just the next number.
    private int read() {
        moves = new HashMap<>();
        Menu menu = asMenu();
        return switch (kind) {
            case ORDER -> {
                var order = OrderBoard.read(menu, 0).orElseThrow();
                order.nextSlots().forEach(slot -> moves.put(slot, 1));
                yield order.clear() ? order.left() : -1;
            }
            case PANES -> {
                var plan = PaneSolver.solve(PaneBoard.read(menu).orElseThrow(), PaneRule.SINGLE);
                if (plan.isEmpty()) yield -1;
                plan.get().forEach(slot -> moves.put(slot, 1));
                yield moves.size();
            }
            case STARTS_WITH -> {
                StartsWith.read(menu).orElseThrow().targets().forEach(slot -> moves.put(slot, 1));
                yield moves.size();
            }
            case COLOR -> {
                ColorBoard.read(menu).orElseThrow().targets().forEach(slot -> moves.put(slot, 1));
                yield moves.size();
            }
            case SAME_COLOR -> {
                var plan = ColorCycle.plan(steps(), true, target);
                target = plan.target();
                plan.clicks().forEach((slot, n) -> { if (n != 0) moves.put(slot, n); });
                yield plan.total();
            }
            case MELODY -> {
                if (!melody.solved() && melody.column() == melody.target()) moves.put(melody.button(), 1);
                yield PracticeMelody.ROWS + 1 - melody.row();
            }
        };
    }

    boolean accepts(int slot, int button) {
        return !solved() && button >= 0 && button <= 1 && slot >= 0 && slot < slots.size()
                && !slots.get(slot).name().isEmpty();
    }

    Result click(int slot, int button) {
        if (!accepts(slot, button)) return Result.IGNORED;
        MenuItem item = slots.get(slot);
        clicks++;
        int move = moves.getOrDefault(slot, 0);
        boolean hit = move != 0;
        switch (kind) {
            case ORDER, PANES -> {
                if (hit || kind == PracticeKind.PANES) {
                    slots.set(slot, PracticeBoards.pane(slot, hit ? "lime" : "red", item.count()));
                }
            }
            case SAME_COLOR -> {
                int step = ColorCycle.step(item.itemId()).orElseThrow();
                int direction = button == 0 ? 1 : -1;
                var before = steps();
                slots.set(slot, PracticeBoards.cycle(slot, step + direction));
                hit = ColorCycle.closer(before, steps());
            }
            case COLOR, STARTS_WITH -> {
                if (hit) {
                    // A naturally shiny item needs a distinct selected icon for TerminalMenu.clicked.
                    String id = TerminalMenu.NATIVE_GLINT.contains(item.itemId()) ? "minecraft:book" : item.itemId();
                    slots.set(slot, new MenuItem(slot, id, Optional.empty(), 1, item.name(), item.lore(), true));
                }
            }
            case MELODY -> {
                hit = melody.click(slot);
                if (hit) drawMelody();
            }
        }
        if (!hit) misses++;
        if (hit || kind == PracticeKind.PANES || kind == PracticeKind.SAME_COLOR) read();
        return hit ? Result.HIT : Result.MISS;
    }

    boolean tick() {
        if (melody == null || !melody.tick()) return false;
        drawMelody();
        read();
        return true;
    }

    private void drawMelody() {
        for (int row = 0; row <= PracticeMelody.ROWS + 1; row++) {
            boolean border = row == 0 || row > PracticeMelody.ROWS;
            for (int col = 1; col <= 5; col++) {
                int slot = row * 9 + col;
                String colour = border ? (col == melody.target() ? "magenta" : "black")
                        : row == melody.row() && col == melody.column() ? "lime" : "white";
                slots.set(slot, PracticeBoards.pane(slot, colour, 1));
            }
            if (!border) {
                int slot = row * 9 + 7;
                slots.set(slot, PracticeBoards.item(slot, row == melody.row() ? "lime_terracotta" : "red_terracotta"));
            }
        }
    }
}
