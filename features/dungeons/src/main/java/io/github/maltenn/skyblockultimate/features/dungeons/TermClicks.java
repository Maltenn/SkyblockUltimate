package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Your clicks in one terminal that the server has not answered yet, laid over its last board. Only for
 * drawing: nothing is sent, held back or repeated.
 */
final class TermClicks {
    /** After this long without an answer a click counts as lost. Odin waits as long by default. */
    static final long WAIT = 600;
    /** With nothing else left to click, a click we cannot see confirmed may have been lost. */
    static final long DOUBT = 1500;

    /** After a later click was answered: two pictures of one answer can come a moment apart. */
    static final long PASSED = 100;

    private record Click(int number, int slot, int button, MenuItem before) {}

    /** {@code answered}: the server opened the screen again and nothing else had changed. */
    private record Shiny(int number, MenuItem item, boolean answered) {}

    /** Hears of every click the terminal did not take. {@code late}: no answer came in time, so a slow line looks the same. */
    @FunctionalInterface
    interface Wasted { void click(int slot, boolean late); }

    private final TermKind kind;
    private final Wasted wasted;
    private final List<Click> waiting = new ArrayList<>();
    /** Items that always glint look the same after a click, so the click itself is all we know. */
    private final Map<Integer, Shiny> shiny = new HashMap<>();
    private Menu server;
    /** The board before the server opened the screen again, until the new one is whole. */
    private Menu asked;
    private long last;
    private int number;
    /** Highest number of an answered click. The server answers in order, so an older one still waiting is lost. */
    private int answered = -1;
    private long passed = -1;

    TermClicks(TermKind kind) {
        this(kind, (slot, late) -> {});
    }

    TermClicks(TermKind kind, Wasted wasted) {
        this.kind = kind;
        this.wasted = wasted;
    }

    void clear() {
        waiting.clear();
        shiny.clear();
        passed = -1;
        asked = null;
    }

    /** The server opened the same terminal again, which is how it answers a click it took. */
    void reopened() {
        if (asked == null) asked = server;
    }

    /** The board is the server's own, with nothing of ours in it. */
    boolean settled() { return waiting.isEmpty() && shiny.values().stream().allMatch(Shiny::answered); }

    /** No click is left that could still turn out to be lost. */
    boolean idle() { return waiting.isEmpty() && shiny.isEmpty(); }

    /** A board as the server has it. One without items is a menu that is still opening. */
    void server(Menu menu) {
        if (menu.items().isEmpty()) return;
        var seen = new HashMap<Integer, MenuItem>();
        for (var item : menu.items()) seen.put(item.slot(), item);
        for (int slot : waiting.stream().map(Click::slot).distinct().toList()) answer(slot, seen.get(slot));
        if (waiting.stream().noneMatch(this::lost)) passed = -1;
        shiny.entrySet().removeIf(e -> {
            var now = seen.get(e.getKey());
            return now != null && !now.itemId().equals(e.getValue().item().itemId());
        });
        if (asked != null && whole(menu)) {
            answer(asked, menu);
            asked = null;
        }
        // A clicked item without its mark: the terminal went back to its start.
        if (server != null && server.items().stream().filter(TerminalMenu::clicked).map(i -> seen.get(i.slot()))
                .anyMatch(now -> now != null && !TerminalMenu.clicked(now))) shiny.clear();
        server = menu;
    }

    /** One answer is one click: another item's new mark, or else the oldest one whose mark cannot show. */
    private void answer(Menu before, Menu now) {
        boolean other = now.items().stream().filter(TerminalMenu::clicked)
                .anyMatch(item -> before.item(item.slot()).filter(old -> !TerminalMenu.clicked(old)).isPresent());
        if (other) shiny.values().removeIf(click -> !click.answered());
        else shiny.entrySet().stream().filter(e -> !e.getValue().answered())
                .min(Comparator.comparingInt(e -> e.getValue().number()))
                .ifPresent(e -> e.setValue(new Shiny(e.getValue().number(), e.getValue().item(), true)));
    }

    /**
     * False while the items still arrive from the top, which our live recordings show for a tick in some menus. Terminals
     * are framed with black panes, so without the last one a part is missing, and it would look like a lost or a
     * finished one.
     */
    static boolean whole(Menu menu) {
        return menu.item(0).filter(i -> i.itemId().equals("minecraft:black_stained_glass_pane")).isEmpty()
                || menu.item(menu.slots() - 1).isPresent();
    }

    private void answer(int slot, MenuItem now) {
        var mine = waiting.stream().filter(c -> c.slot() == slot).toList();
        // The game lifts a clicked item until the server puts it back. That says nothing yet.
        if (now == null || same(now, mine.getFirst().before())) return;
        MenuItem item = mine.getFirst().before();
        int done = mine.size();
        for (int i = 0; i < mine.size(); i++) {
            item = turned(item, mine.get(i).button());
            if (same(now, item)) {
                done = i + 1;
                break;
            }
        }
        var gone = mine.subList(0, done);
        waiting.removeAll(gone);
        answered = Math.max(answered, gone.getLast().number());
        waiting.replaceAll(c -> c.slot() == slot ? new Click(c.number(), slot, c.button(), now) : c);
    }

    private boolean lost(Click click) {
        return click.number() < answered;
    }

    private static boolean same(MenuItem a, MenuItem b) {
        return a.itemId().equals(b.itemId()) && a.count() == b.count() && a.glint() == b.glint();
    }

    /** True when the click is one the terminal takes, going by the board with your earlier clicks in. */
    boolean click(int slot, int button, boolean predict, long now) {
        if (server == null || button < 0 || button > 1) return false;
        var view = view();
        if (!accepts(view, slot)) {
            if (refuses(view, slot)) wasted.click(slot, false);
            return false;
        }
        MenuItem item = view.item(slot).orElse(null);
        if (item == null) return false;
        if (kind == TermKind.STARTS_WITH && TerminalMenu.NATIVE_GLINT.contains(item.itemId())) {
            shiny.put(slot, new Shiny(number++, item, false));
        } else if (predict) {
            waiting.add(new Click(number++, slot, button, server.item(slot).orElse(item)));
        } else return false;
        last = now;
        return true;
    }

    /** True when something ran out and the board looks different now. */
    boolean expire(long now) {
        if (!waiting.isEmpty() && now - last >= WAIT) {
            var late = List.copyOf(waiting);
            waiting.clear();
            for (var click : late) wasted.click(click.slot(), !lost(click));
            return true;
        }
        if (waiting.stream().anyMatch(this::lost)) {
            if (passed < 0) {
                passed = now;
            } else if (now - passed >= PASSED) {
                var lost = waiting.stream().filter(this::lost).toList();
                waiting.removeAll(lost);
                passed = -1;
                for (var click : lost) wasted.click(click.slot(), false);
                return true;
            }
        }
        if (!shiny.isEmpty() && waiting.isEmpty() && now - last >= DOUBT
                && StartsWith.read(view()).filter(b -> b.targets().isEmpty()).isPresent()) {
            shiny.clear();
            return true;
        }
        return false;
    }

    private boolean accepts(Menu view, int slot) {
        return switch (kind) {
            case ORDER -> OrderBoard.read(view, 0).filter(b -> b.nextSlots().contains(slot)).isPresent();
            case PANES -> PaneBoard.read(view).filter(b -> b.cells().stream().anyMatch(c -> c.slot() == slot)).isPresent();
            case STARTS_WITH -> StartsWith.read(view).filter(b -> b.targets().contains(slot)).isPresent();
            case COLOR -> ColorBoard.read(view).filter(b -> b.targets().contains(slot)).isPresent();
            case SAME_COLOR -> SameColorBoard.read(view).filter(b -> b.steps().containsKey(slot)).isPresent();
            case MELODY -> false;
        };
    }

    /**
     * True when the board can be read and this slot is certainly none of its targets: the frame, a wrong item or one that
     * is done already.
     */
    private boolean refuses(Menu view, int slot) {
        if (slot < 0 || slot >= view.slots() || !whole(view)) return false;
        return switch (kind) {
            case ORDER -> OrderBoard.read(view, 0).filter(b -> b.next().isPresent()).isPresent();
            case PANES -> PaneBoard.read(view).isPresent();
            case STARTS_WITH -> StartsWith.read(view).filter(b -> !b.targets().isEmpty()).isPresent();
            case COLOR -> ColorBoard.read(view).filter(b -> b.unknown() == 0 && !b.targets().isEmpty()).isPresent();
            case SAME_COLOR -> SameColorBoard.read(view).filter(b -> b.unknown() == 0).isPresent();
            case MELODY -> false;
        };
    }

    /** The item after one accepted click. */
    private MenuItem turned(MenuItem item, int button) {
        return switch (kind) {
            case ORDER -> as(item, "minecraft:lime_stained_glass_pane", item.glint());
            case PANES -> as(item, item.itemId().equals("minecraft:lime_stained_glass_pane") || item.glint()
                    ? "minecraft:red_stained_glass_pane" : "minecraft:lime_stained_glass_pane", false);
            case STARTS_WITH, COLOR -> as(item, item.itemId(), true);
            case SAME_COLOR -> ColorCycle.turn(item.itemId(), button == 0 ? 1 : -1)
                    .map(id -> as(item, id, item.glint())).orElse(item);
            case MELODY -> item;
        };
    }

    private static MenuItem as(MenuItem item, String id, boolean glint) {
        return new MenuItem(item.slot(), id, item.skyblockId(), item.count(), item.name(), item.lore(), glint,
                item.nameColor());
    }

    /** The server's board with your waiting clicks done. */
    Menu view() {
        if (waiting.isEmpty() && shiny.isEmpty()) return server;
        var items = new HashMap<Integer, MenuItem>();
        for (var item : server.items()) items.put(item.slot(), item);
        for (var click : waiting) items.putIfAbsent(click.slot(), click.before());
        for (var click : waiting) items.computeIfPresent(click.slot(), (slot, item) -> turned(item, click.button()));
        // Readers cannot tell a clicked item that always glints, so it stands in as a plain one that does.
        shiny.forEach((slot, click) -> items.put(slot, as(click.item(), "minecraft:book", true)));
        return new Menu(server.type(), server.title(), server.titleDetail(), server.slots(),
                items.values().stream().sorted(Comparator.comparingInt(MenuItem::slot)).toList());
    }
}
