package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import java.util.function.BooleanSupplier;

final class PracticeMenu implements ClientMenus.Model {
    private static final int MARKS = 18, RANDOM = 20, SECTION = 22, RESET = 24;
    private static final List<String> ICONS = List.of("red_stained_glass_pane", "lime_stained_glass_pane",
            "book", "red_dye", "orange_stained_glass_pane", "note_block");
    private final PracticeSession session;
    private final PracticeBook book;
    private final PracticeMarks marks = new PracticeMarks();
    private final BooleanSupplier marked;
    private final Runnable toggle;
    private final Runnable reset;
    private final Runnable close;
    private long confirmUntil;
    private long revision;

    PracticeMenu(PracticeSession session, PracticeBook book, BooleanSupplier marked, Runnable toggle,
                 Runnable reset, Runnable close) {
        this.session = session;
        this.book = book;
        this.marked = marked;
        this.toggle = toggle;
        this.reset = reset;
        this.close = close;
    }

    @Override public String title() { return session.board() == null ? "Terminal practice" : session.board().title(); }
    @Override public int rows() { return session.board() == null ? 3 : session.board().rows(); }
    @Override public long version() { return revision + session.version(); }

    @Override
    public List<MenuItem> items() {
        if (session.board() != null) return session.board().items();
        var slots = PracticeBoards.empty(3);
        for (var kind : PracticeKind.values()) {
            int slot = 10 + kind.ordinal();
            slots.set(slot, button(slot, ICONS.get(kind.ordinal()), kind.label(), kind.id()));
        }
        slots.set(RANDOM, button(RANDOM, "ender_pearl", "Random", ""));
        slots.set(SECTION, button(SECTION, "clock", "Section", "section"));
        slots.set(MARKS, button(MARKS, marked.getAsBoolean() ? "lime_dye" : "gray_dye",
                marked.getAsBoolean() ? "Marks on" : "Marks off", ""));
        slots.set(RESET, button(RESET, "barrier", confirmUntil == 0 ? "Reset bests" : "Click again to reset", ""));
        return List.copyOf(slots);
    }

    @Override
    public Optional<SlotDecoration> hint(int slot) {
        return session.board() == null || !marked.getAsBoolean() ? Optional.empty()
                : marks.at(session.board(), session.version(), slot);
    }

    @Override public boolean rapidClicks() { return session.board() != null; }

    static String duration(double ms) { return String.format(Locale.ROOT, "%.2f s", ms / 1000); }

    private MenuItem button(int slot, String icon, String label, String id) {
        var lore = new ArrayList<String>();
        var history = book.history(id);
        if (history.best() > 0) {
            lore.add("Best " + duration(history.best()));
            lore.add("Median " + duration(history.median()));
            lore.add("Last " + duration(book.last(id)));
            if (book.clicks(id) != null) lore.add("Clicks " + book.clicks(id).replace("/", ", fewest possible "));
        }
        return new MenuItem(slot, "minecraft:" + icon, Optional.empty(), 1, label, lore);
    }

    @Override
    public void click(int slot, int button) {
        if (session.board() != null) {
            if (session.click(slot, button)) marks.click(slot, button, session.now());
        } else if (slot == RESET) {
            long now = session.now();
            if (now < confirmUntil) {
                reset.run();
                confirmUntil = 0;
            } else confirmUntil = now + 3000;
            revision++;
        } else {
            if (confirmUntil != 0) revision++;
            confirmUntil = 0;
            if (slot >= 10 && slot < 16) session.start(PracticeKind.values()[slot - 10].id());
            if (slot == MARKS) {
                toggle.run();
                revision++;
            }
            if (slot == RANDOM) session.start("random");
            if (slot == SECTION) session.start("section");
        }
    }

    @Override
    public void tick() {
        session.tick();
        if (session.board() == null) marks.clear();
        else marks.tick(session.now());
        if (confirmUntil != 0 && session.now() >= confirmUntil) {
            confirmUntil = 0;
            revision++;
        }
    }

    @Override
    public void closed() {
        session.close();
        close.run();
    }
}
