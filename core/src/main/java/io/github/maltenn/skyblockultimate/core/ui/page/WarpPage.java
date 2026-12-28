package io.github.maltenn.skyblockultimate.core.ui.page;

import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Island;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Model;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Warp;
import io.github.maltenn.skyblockultimate.api.ui.Pointers;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.board.IslandLook;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.CloseButton;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.Marks;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiSound;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * The islands of SkyBlock as a picture, each one the button of its own warp, with its other warps beside it
 * ({@code /sbu warps}). It shows no other players and no mobs: a menu
 * more than a map. A dot says which island the player is on.
 */
public final class WarpPage extends Component implements CloseButton.Host {
    private static final float MAX_W = 720;
    private static final float MAX_H = 400;
    private static final float PAD = 10;
    private static final float HEADER = 30;
    private static final float FOOTER = 28;
    private static final float GAP = 2;
    /** Between an island and its other warps. */
    private static final float SIDE = 4;
    private static final float MIN_GAP = 6;
    private static final int QUICK = 8;
    /** Half the width of the rock from its rim down, and how tall each step is, on an island 32 wide. */
    private static final int[][] ROCK = {{16, 4}, {15, 1}, {13, 2}, {10, 2}, {7, 2}, {4, 1}, {2, 1}};
    private static final int[] GRASS = {4, 8, 12, 16, 16, 12, 8, 4};
    private static final float ART_H = 21 / 32f;

    /** How large everything is. The first one that fits the screen is used. */
    private record Level(float art, float icon, TextStyle name, TextStyle chip, float chipH, int lines, boolean brief,
            boolean words) {}

    private static final List<Level> LEVELS = List.of(
            new Level(64, 32, TextStyle.CARD_TITLE, TextStyle.MEDIUM, 15, 4, false, true),
            new Level(48, 24, TextStyle.CARD_TITLE, TextStyle.MEDIUM, 14, 3, false, true),
            new Level(32, 16, TextStyle.MEDIUM, TextStyle.CHIP, 12, 3, false, true),
            new Level(32, 16, TextStyle.MEDIUM, TextStyle.CHIP, 12, 3, true, true),
            new Level(32, 16, TextStyle.CHIP, TextStyle.CHIP, 11, 3, true, true),
            new Level(24, 16, TextStyle.CHIP, TextStyle.CHIP, 11, 3, true, true),
            new Level(24, 16, TextStyle.CHIP, TextStyle.CHIP, 12, 3, true, false));

    private final Model model;
    private final BiPredicate<String, Consumer<String>> sender;
    private final TextField search;
    private final CloseButton close = adopt(new CloseButton());
    private final List<Isle> isles = new ArrayList<>();
    private final List<Spot> spots = new ArrayList<>();
    private List<Quick> quick = List.of();
    private Rect sheet = Rect.EMPTY;
    private Level level = LEVELS.getLast();
    private Spot best;
    /** A locked warp that was pressed once: the lock may be old news, so a second press goes. */
    private String armed = "";
    private String refused = "";
    /** Why it did not go, in words for the player. */
    private String reason = "";
    /** The one that was pressed last without going, and what the pointer was on then: its answer stands until that changes. */
    private Spot pressed;
    private Component under;
    private Component from;
    private boolean gone;
    private Runnable sent = () -> { };

    /**
     * @param sender sends {@code /warp <word>} once and says whether it left. When it wants something from the player
     *     first, it gives the line that says so
     */
    public WarpPage(Model model, BiPredicate<String, Consumer<String>> sender) {
        this.model = model;
        this.sender = sender;
        for (Island island : model.islands()) {
            var isle = new Isle(island);
            isles.add(isle);
            spots.add(isle);
            spots.addAll(isle.chips);
        }
        spots.forEach(this::adopt);
        var state = new TextEditState();
        state.setText(model.search());
        search = adopt(new TextField("Search", state, _ -> searched()).searchGlass());
        fillQuick();
        searched();
    }

    private void fillQuick() {
        var words = new LinkedHashSet<>(model.favorites());
        words.addAll(model.recent());
        quick = words.stream().map(this::spot).filter(Objects::nonNull).distinct().limit(QUICK)
                .map(spot -> adopt(new Quick(spot.island, spot.warp))).toList();
    }

    /** The button of a warp on the picture, or null. */
    private Spot spot(String word) {
        for (Spot spot : spots) if (spot.warp.words().contains(word)) return spot;
        return null;
    }

    @Override
    public CloseButton closeButton() {
        return close;
    }

    /** What to do once a warp left: the screen closes. */
    public void onSent(Runnable value) {
        sent = Objects.requireNonNull(value);
    }

    /** What the keyboard is on when the page opens. */
    public Component first() {
        return search;
    }

    @Override
    public String label() {
        return best == null ? "Warps" : "Warps, Enter goes to " + best.label();
    }

    @Override
    public List<Component> children() {
        var all = new ArrayList<Component>();
        all.add(search);
        for (Quick q : quick) if (q.placed) all.add(q);
        all.addAll(spots);
        all.add(close);
        return all;
    }

    // ---- searching ------------------------------------------------------------------------------

    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replace("'", "").replace('_', ' ').strip();
    }

    private String query() {
        return plain(search.state().text());
    }

    /** How well a warp fits what was typed: 0 is the same word, -1 not at all. */
    static int fit(Warp warp, String island, String query) {
        if (query.isEmpty()) return -1;
        int found = 9;
        var names = new ArrayList<>(warp.words());
        names.add(warp.label());
        names.add(warp.name());
        for (String raw : names) {
            String name = plain(raw);
            if (name.equals(query)) return 0;
            if (name.startsWith(query)) found = Math.min(found, 1);
            else if (name.contains(" " + query)) found = Math.min(found, 2);
            else if (name.contains(query)) found = Math.min(found, 3);
        }
        if (found == 9 && (" " + plain(island)).contains(" " + query)) found = 4;
        return found == 9 ? -1 : found;
    }

    private void searched() {
        armed = "";
        refused = "";
        pressed = null;
        best = null;
        String query = query();
        int rank = Integer.MAX_VALUE;
        for (Spot spot : spots) {
            spot.fit = fit(spot.warp, spot.island.name(), query);
            if (spot.fit < 0) continue;
            // What was typed in full wins; among guesses an open warp comes before a locked one.
            int now = spot.fit * 4 + (spot.fit > 0 && spot.warp.locked() ? 40 : 0) + (spot.favorite() ? 0 : 2)
                    + (spot instanceof Isle ? 0 : 1);
            if (now < rank) {
                rank = now;
                best = spot;
            }
        }
        repaint();
    }

    // ---- acting ---------------------------------------------------------------------------------

    private void go(Spot spot) {
        if (gone) return;
        String word = spot.warp.word();
        refused = "";
        pressed = spot;
        var root = uiRoot();
        under = root == null ? null : root.hovered();
        from = root == null ? null : root.focused();
        if (spot.warp.locked() && !armed.equals(word)) {
            armed = word;
            repaint();
            return;
        }
        if (!armed.equals(word)) armed = "";
        reason = "Not sent. Try again in a moment";
        if (sender.test(word, line -> reason = line)) {
            gone = true;
            model.sent(word);
            sent.run();
        } else { // a locked one stays asked: the next press tries again
            refused = word;
        }
        repaint();
    }

    private void favorite(Spot spot, boolean on) {
        if (on == spot.favorite()) return;
        model.favorite(spot.warp.word(), on);
        fillQuick();
        relayout();
        repaint();
        settle();
    }

    /** A button at the top may be gone after a change: the keyboard goes on in the search. */
    private void settle() {
        var root = uiRoot();
        if (root != null && root.focused() instanceof Quick q && !(quick.contains(q) && q.placed)) root.focus(search);
    }

    @Override
    public boolean onKey(KeyEvent event) {
        var root = uiRoot();
        if (root == null) return false;
        Component at = root.focused();
        switch (event.key()) {
            case ENTER -> {
                if (at != search || best == null) return false;
                go(best);
                return true;
            }
            case UP, DOWN, LEFT, RIGHT -> {
                return move(at, event.key());
            }
            case BACKSPACE -> {
                if (!(at instanceof Spot)) return false;
                root.focus(search);
                return search.onKey(event);
            }
            case PLUS, MINUS -> {
                if (!(at instanceof Spot spot)) return false;
                favorite(spot, event.key() == Key.PLUS);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Typing always searches, whatever has the keyboard. */
    @Override
    public boolean onChar(int codePoint) {
        search.requestFocus();
        return search.onChar(codePoint);
    }

    private boolean move(Component from, Key key) {
        if (!(from instanceof Spot)) {
            if (key != Key.DOWN) return false;
            Component to = best != null ? best : isles.isEmpty() ? null : isles.getFirst();
            if (to != null) to.requestFocus();
            return true;
        }
        boolean searching = !query().isEmpty();
        Rect a = from.bounds();
        int dx = key == Key.LEFT ? -1 : key == Key.RIGHT ? 1 : 0;
        int dy = key == Key.UP ? -1 : key == Key.DOWN ? 1 : 0;
        Component to = null;
        float least = Float.MAX_VALUE;
        for (Component c : children()) {
            if (!(c instanceof Spot spot) || c == from || searching && !(c instanceof Quick) && spot.fit < 0) continue;
            Rect b = c.bounds();
            float x = b.centerX() - a.centerX();
            float y = b.centerY() - a.centerY();
            float along = x * dx + y * dy;
            float aside = Math.abs(x * dy) + Math.abs(y * dx);
            if (along < 4 || aside > along * 3) continue;
            float cost = along + aside * 2;
            if (cost < least) {
                least = cost;
                to = c;
            }
        }
        if (to == null && key == Key.UP) to = search;
        if (to != null) to.requestFocus();
        return true;
    }

    // ---- layout ---------------------------------------------------------------------------------

    @Override
    public Size measure(UiContext ctx, Constraints c) {
        return new Size(c.maxWidth(), c.maxHeight());
    }

    /** One island with its other warps, measured at a level: the lines hold the first and the last button, exclusive. */
    private record Cell(Isle isle, float left, float width, float height, float block, float[] widths, List<int[]> lines) {}

    private static float artHeight(Level level) {
        return Math.round(level.art * ART_H);
    }

    /** How far the item on it rises over the island. */
    private static float lift(Level level) {
        return Math.max(0, level.icon - level.art / 4 - 1);
    }

    private static Cell cell(UiContext ctx, Isle isle, Level at) {
        var m = ctx.measurer();
        float left = (float) Math.ceil(Math.max(at.art, m.width(isle.name(at), at.name)));
        float[] widths = new float[isle.chips.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = at.words ? (float) Math.ceil(m.width(isle.chips.get(i).warp.label(), at.chip)) + 8 : at.chipH;
        }
        var lines = lines(widths, at.lines);
        float side = 0;
        for (int[] line : lines) side = Math.max(side, width(widths, line[0], line[1]));
        float block = lift(at) + artHeight(at);
        float height = Math.max(block + GAP + m.lineHeight(at.name), lines.size() * (at.chipH + GAP) - GAP);
        return new Cell(isle, left, left + (lines.isEmpty() ? 0 : SIDE + side), (float) Math.ceil(height), block, widths, lines);
    }

    private static float width(float[] widths, int from, int to) {
        float w = -GAP;
        for (int i = from; i < to; i++) w += widths[i] + GAP;
        return w;
    }

    /** The narrowest way to stand the buttons, in order, in at most {@code most} lines. */
    private static List<int[]> lines(float[] widths, int most) {
        if (widths.length == 0) return List.of();
        float limit = 0;
        for (float w : widths) limit = Math.max(limit, w);
        while (true) {
            var lines = new ArrayList<int[]>();
            int from = 0;
            for (int i = 1; i <= widths.length; i++) {
                if (i == widths.length || width(widths, from, i + 1) > limit) {
                    lines.add(new int[] {from, i});
                    from = i;
                }
            }
            if (lines.size() <= most) return lines;
            limit += 2;
        }
    }

    @Override
    protected void arrange(UiContext ctx) {
        Rect b = bounds();
        float w = Math.min(MAX_W, b.width() - 16);
        float h = Math.min(MAX_H, b.height() - 12);
        sheet = new Rect(Math.round(b.centerX() - w / 2), Math.round(b.centerY() - h / 2), w, h);
        float closeX = close.place(sheet, sheet.y() + 15, ctx);
        float field = Math.clamp(Math.round(w * 0.24f), 84, 150);
        float fieldX = closeX - 4 - field;
        search.setBounds(new Rect(fieldX, sheet.y() + 6, field, 18), ctx);
        float x = sheet.x() + PAD + (float) Math.ceil(ctx.measurer().width("Warps", TextStyle.TITLE)) + 12;
        for (Quick q : quick) {
            float width = (float) Math.ceil(ctx.measurer().width(q.warp.label(), TextStyle.CHIP)) + 8 + (q.favorite() ? 7 : 0);
            q.placed = x + width <= fieldX - 8;
            q.setBounds(q.placed ? new Rect(x, sheet.y() + 9, width, 12) : Rect.EMPTY, ctx);
            if (q.placed) x += width + GAP + 1;
        }
        place(ctx, new Rect(sheet.x() + 8, sheet.y() + HEADER, w - 16, h - HEADER - FOOTER));
    }

    private void place(UiContext ctx, Rect area) {
        var byRow = new TreeMap<Integer, List<Isle>>();
        for (Isle isle : isles) byRow.computeIfAbsent(isle.island.row(), _ -> new ArrayList<>()).add(isle);
        List<List<Cell>> rows = List.of();
        float tall = 0;
        for (Level at : LEVELS) {
            level = at;
            rows = byRow.values().stream().map(row -> row.stream().map(isle -> cell(ctx, isle, at)).toList()).toList();
            tall = 0;
            boolean fits = true;
            for (var row : rows) {
                float wide = -MIN_GAP;
                for (Cell c : row) wide += c.width + MIN_GAP;
                tall += height(row);
                fits &= wide <= area.width();
            }
            if (fits && tall + (rows.size() - 1) * 3 <= area.height()) break;
        }
        int count = Math.max(1, rows.size());
        float free = Math.max(0, area.height() - tall);
        float between = Math.min(26, free / count);
        float y = area.y() + (free - between * (count - 1)) / 2;
        // A little up and down, so the islands float instead of standing in a table.
        float sway = Math.min(4, free / count / 2);
        for (var row : rows) {
            float high = height(row);
            float wide = 0;
            for (Cell c : row) wide += c.width;
            float gap = Math.max(0, area.width() - wide) / row.size();
            float x = area.x() + gap / 2;
            for (int i = 0; i < row.size(); i++) {
                Cell c = row.get(i);
                put(ctx, c, (float) Math.floor(x), (float) Math.floor(y + (high - c.height) / 2 + (i % 2 == 0 ? -sway : sway)));
                x += c.width + gap;
            }
            y += high + between;
        }
    }

    private static float height(List<Cell> row) {
        float high = 0;
        for (Cell c : row) high = Math.max(high, c.height);
        return high;
    }

    private void put(UiContext ctx, Cell c, float x, float y) {
        float own = c.block + GAP + ctx.measurer().lineHeight(level.name);
        float top = y + (float) Math.floor((c.height - own) / 2);
        c.isle.setBounds(new Rect(x, top, c.left, own), ctx);
        float stack = c.lines.size() * (level.chipH + GAP) - GAP;
        // Beside the island itself; only a tall stack also stands beside its name.
        float at = stack < c.block ? top + (float) Math.floor((c.block - stack) / 2) + 1
                : y + (float) Math.floor((c.height - stack) / 2);
        for (int[] line : c.lines) {
            float cx = x + c.left + SIDE;
            for (int i = line[0]; i < line[1]; i++) {
                c.isle.chips.get(i).setBounds(new Rect(cx, at, c.widths[i], level.chipH), ctx);
                cx += c.widths[i] + GAP;
            }
            at += level.chipH + GAP;
        }
    }

    // ---- drawing --------------------------------------------------------------------------------

    @Override
    public void paint(DrawList out, UiContext ctx) {
        Theme theme = ctx.theme();
        Surfaces.sheet(out, theme, sheet.x(), sheet.y(), sheet.width(), sheet.height(),
                Surfaces.round(theme, theme.number(ThemeTokens.RADIUS_LARGE, 5)), theme.color(ThemeTokens.SURFACE), true);
        out.text("Warps", sheet.x() + PAD, sheet.y() + 9, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        search.paint(out, ctx);
        close.paint(out, ctx);
        for (Quick q : quick) if (q.placed) q.paint(out, ctx);
        boolean searching = !query().isEmpty();
        for (Spot spot : spots) {
            float before = out.fade(searching && spot.fit < 0 ? 0.25f : 1);
            spot.paint(out, ctx);
            out.fade(before);
        }
        footer(out, ctx);
    }

    /** What the two lines at the bottom are about: under the pointer, with the keyboard, or the best match. */
    private Spot subject() {
        var root = uiRoot();
        if (root != null) {
            boolean stayed = root.focused() == from || root.focused() == pressed;
            if (pressed != null && root.hovered() == under && stayed) return pressed;
            if (root.hovered() instanceof Spot spot) return spot;
            if (root.focused() instanceof Spot spot) return spot;
        }
        return best;
    }

    private void footer(DrawList out, UiContext ctx) {
        Spot spot = subject();
        boolean warn = false;
        String second;
        if (spot == null) {
            second = !query().isEmpty() ? "No warp fits. Try fewer letters"
                    : model.accessKnown() ? "Type to search · right-click keeps a warp at the top"
                    : "Type to search · open Fast Travel once to see what is locked";
        } else {
            warn = refused.equals(spot.warp.word()) || armed.equals(spot.warp.word());
            second = spot.status();
        }
        Theme theme = ctx.theme();
        float x = sheet.x() + PAD;
        float w = sheet.width() - 2 * PAD;
        if (spot != null) {
            out.text(Marks.fit(ctx, spot.title(), w, TextStyle.MEDIUM), x, sheet.bottom() - 25, TextStyle.MEDIUM,
                    theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        }
        out.text(Marks.fit(ctx, second, w, TextStyle.CAPTION), x, sheet.bottom() - 13, TextStyle.CAPTION,
                theme.color(warn ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED), TextShadow.NONE);
    }

    private static void star(DrawList out, float x, float y, int argb) {
        out.fillRect(x + 2, y, 1, 5, 0, argb);
        out.fillRect(x + 1, y + 1, 3, 3, 0, argb);
        out.fillRect(x, y + 2, 5, 1, 0, argb);
    }

    private static void lock(DrawList out, float x, float y, int argb) {
        out.fillRect(x + 1, y, 3, 1, 0, argb);
        out.fillRect(x + 1, y + 1, 1, 1, 0, argb);
        out.fillRect(x + 3, y + 1, 1, 1, 0, argb);
        out.fillRect(x, y + 2, 5, 3, 0, argb);
    }

    /** A button of one warp. */
    abstract class Spot extends Component {
        final Island island;
        final Warp warp;
        private Feel feel;
        int fit = -1;

        Spot(Island island, Warp warp) {
            this.island = island;
            this.warp = warp;
        }

        final boolean favorite() {
            for (String word : model.favorites()) if (warp.words().contains(word)) return true;
            return false;
        }

        /** {@code Crypts · Hub}, or the name alone for an island. */
        final String title() {
            return warp == island.warps().getFirst() ? warp.name() : warp.name() + " · " + island.name();
        }

        private boolean told() {
            return refused.equals(warp.word()) || armed.equals(warp.word()) || warp.locked() || !warp.note().isEmpty();
        }

        final String status() {
            if (refused.equals(warp.word())) return reason;
            if (armed.equals(warp.word())) return "Locked when last seen. Press again to try anyway";
            if (warp.locked()) return warp.note().isEmpty() ? "Locked" : "Locked · " + warp.note();
            if (!warp.note().isEmpty()) return warp.note();
            return "/warp " + warp.word() + (favorite() ? " · right-click takes it off the top" : " · right-click keeps it at the top");
        }

        @Override
        public Role role() {
            return Role.BUTTON;
        }

        @Override
        public String label() {
            return title().replace(" · ", ", ");
        }

        @Override
        public String valueText() {
            String state = told() ? status() : "";
            if (this instanceof Isle && island.id().equals(model.here())) state = state.isEmpty() ? "you are here" : "you are here, " + state;
            return !favorite() ? state : state.isEmpty() ? "favorite" : "favorite, " + state;
        }

        @Override
        public boolean focusable() {
            return true;
        }

        @Override
        public Size measure(UiContext ctx, Constraints c) {
            return new Size(c.clampWidth(level.art), c.clampHeight(level.art));
        }

        @Override
        public boolean onPointerDown(PointerEvent event) {
            if (event.button() == PointerEvent.LEFT) {
                if (feel != null) feel.press();
                sound(UiSound.CLICK);
                go(this);
                return true;
            }
            if (event.button() == PointerEvent.RIGHT) {
                boolean on = !favorite();
                sound(on ? UiSound.SWITCH_ON : UiSound.SWITCH_OFF);
                WarpPage.this.favorite(this, on);
                return true;
            }
            return false;
        }

        @Override
        public void onPointerUp(PointerEvent event) {
            if (feel != null) feel.release();
            // The press gave this button the keyboard after the ones at the top were made again.
            settle();
        }

        @Override
        public boolean onKey(KeyEvent event) {
            if (event.key() != Key.ENTER && event.key() != Key.SPACE) return false;
            if (feel != null) feel.tap();
            sound(UiSound.CLICK);
            go(this);
            return true;
        }

        /** Where the face is now; asks for another frame while it moves. */
        final float moved(UiContext ctx) {
            if (feel == null) feel = new Feel(ctx.clock());
            if (feel.update(isHovered())) repaint();
            return feel.offset(Surfaces.pixel(ctx.theme()));
        }

        /** The item of this warp. It fades by its own opacity: a faded list leaves items out. */
        final void picture(DrawList out, float x, float y, float size) {
            float before = out.fade(1);
            out.item(warp.icon(), x, y, size, (warp.locked() ? 0.4f : 1) * before);
            out.fade(before);
        }

        final float light() {
            return feel == null ? 0 : feel.light();
        }

        final void rings(DrawList out, UiContext ctx, float x, float y, float w, float h) {
            Theme theme = ctx.theme();
            if (focusVisible()) Marks.focusRing(out, theme, x, y, w, h, 0);
            else if (best == this) out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, theme.color(ThemeTokens.ACCENT));
        }
    }

    /** A small button with a word, or with a picture where words do not fit. */
    class Chip extends Spot {
        Chip(Island island, Warp warp) {
            super(island, warp);
        }

        boolean top() {
            return false;
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            float offset = moved(ctx);
            boolean locked = warp.locked();
            int fill = Colors.mix(theme.color(ThemeTokens.SURFACE_RAISED), theme.color(ThemeTokens.SURFACE_HOVER), light());
            float y = b.y();
            float face = b.height();
            if (locked) {
                Surfaces.fill(out, theme, Surfaces.Kind.SUNKEN, b.x(), b.y(), b.width(), b.height(), 0,
                        theme.color(ThemeTokens.SURFACE_SUNKEN));
            } else if (Surfaces.blocky(theme)) {
                y = Surfaces.control(out, theme, Surfaces.Kind.RAISED, b.x(), b.y(), b.width(), b.height(), 1, offset, fill);
                face -= 1;
            } else {
                out.fillRect(b.x(), b.y(), b.width(), b.height(), ctx.radius(), fill);
            }
            rings(out, ctx, b.x(), b.y(), b.width(), b.height());
            int mark = theme.color(ThemeTokens.ACCENT_TEXT);
            boolean star = favorite();
            if (top() || level.words) {
                TextStyle style = top() ? TextStyle.CHIP : level.chip;
                float lead = top() && star ? 7 : 0;
                out.text(warp.label(), b.x() + 4 + lead, y + (face - ctx.measurer().lineHeight(style)) / 2, style,
                        theme.color(locked ? ThemeTokens.TEXT_DISABLED : isHovered() ? ThemeTokens.TEXT : ThemeTokens.TEXT_SECONDARY),
                        TextShadow.NONE);
                if (lead > 0) star(out, b.x() + 4, y + Math.round((face - 4) / 2), mark);
            } else {
                float size = b.height() - 3;
                picture(out, b.x() + (b.width() - size) / 2, y + (face - size) / 2, size);
            }
            if (star && !top()) star(out, b.right() - 3, y - 2, mark);
        }
    }

    /** A favorite or a warp used last, at the top. */
    final class Quick extends Chip {
        private boolean placed;

        Quick(Island island, Warp warp) {
            super(island, warp);
        }

        @Override
        boolean top() {
            return true;
        }

        @Override
        public String valueText() {
            String value = super.valueText();
            return favorite() ? value : value.isEmpty() ? "used before" : "used before, " + value;
        }
    }

    /** The island itself: a floating piece of land with its item on it. */
    final class Isle extends Spot {
        private final List<Chip> chips;

        Isle(Island island) {
            super(island, island.warps().getFirst());
            chips = island.warps().stream().skip(1).map(warp -> new Chip(island, warp)).toList();
        }

        private String name(Level at) {
            return at.brief ? island.brief() : island.name();
        }

        @Override
        public void paint(DrawList out, UiContext ctx) {
            Rect b = bounds();
            Theme theme = ctx.theme();
            boolean locked = warp.locked();
            float x = Math.round(b.centerX() - level.art / 2);
            float mid = x + level.art / 2;
            float y = b.y() + lift(level) + moved(ctx);
            land(out, theme, mid, y, locked);
            float size = level.icon;
            picture(out, mid - size / 2, y + level.art / 4 + 1 - size, size);
            if (locked) lock(out, mid - 2, y + Math.round(level.art * 0.3f), theme.color(ThemeTokens.TEXT_SECONDARY));
            if (island.id().equals(model.here())) {
                float dx = Math.round(x + level.art * .82f) - Pointers.YOU / 2, dy = Math.round(y + level.art / 8) - Pointers.YOU / 2;
                for (var run : Pointers.you(model.facing()).runs()) {
                    out.fillRect(dx + run.x(), dy + run.y(), run.width(), run.height(), 0, theme.color(run.color()));
                }
            }
            if (favorite()) star(out, x, y - 1, theme.color(ThemeTokens.ACCENT_TEXT));
            String name = name(level);
            out.text(name, b.centerX() - ctx.measurer().width(name, level.name) / 2, b.bottom() - ctx.measurer().lineHeight(level.name),
                    level.name, theme.color(locked ? ThemeTokens.TEXT_DISABLED : isHovered() ? ThemeTokens.ACCENT_TEXT : ThemeTokens.TEXT),
                    TextShadow.NONE);
            rings(out, ctx, b.x() - 1, b.y(), b.width() + 2, b.height());
        }

        private void land(DrawList out, Theme theme, float mid, float y, boolean locked) {
            int ground = theme.color(ThemeTokens.SURFACE) | 0xFF000000;
            int gray = theme.color(ThemeTokens.TEXT_DISABLED) | 0xFF000000;
            int own = IslandLook.of(island.id()).argb();
            int color = locked ? Colors.mix(own, gray, 0.85f) : own;
            int grass = Colors.mix(ground, color, locked ? 0.35f : 0.6f + 0.15f * light());
            int rim = Colors.mix(grass, 0xFFFFFFFF, 0.22f);
            int left = Colors.mix(Colors.mix(ground, 0xFF8A7468, 0.38f), color, 0.12f);
            int right = Colors.mix(left, 0xFF000000, 0.3f);
            float unit = level.art / 32;
            int down = 8;
            for (int[] step : ROCK) {
                float from = Math.round(down * unit);
                down += step[1];
                float high = Math.round(down * unit) - from;
                float half = Math.round(step[0] * unit);
                if (high <= 0) continue;
                out.fillRect(mid - half, y + from, half, high, 0, left);
                out.fillRect(mid, y + from, half, high, 0, right);
            }
            float inner = 0;
            for (int i = 0; i < GRASS.length; i++) {
                float from = Math.round(i * 2 * unit);
                float half = Math.round(GRASS[i] * unit);
                out.fillRect(mid - half, y + from, half * 2, Math.round((i * 2 + 2) * unit) - from, 0, grass);
                // Light along the back rim.
                if (i < 4) {
                    out.fillRect(mid - half, y + from, half - inner, 1, 0, rim);
                    out.fillRect(mid + inner, y + from, half - inner, 1, 0, rim);
                    inner = half;
                }
            }
        }
    }
}
