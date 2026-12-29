package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The tab list as a strip at the left edge ("Side strip"): the place and who you are at the top, the sections
 * packed into columns with their colour down the side, and everybody's name under them (round 18, Marc: "player
 * heads aren't as useful as usernames"). It is as tall as what it says, and of all ways to lay it out it takes the
 * one that shows everybody, stays off the bars at the bottom and covers the least of the screen.
 * {@link TabListStyle} slides it in from the edge.
 */
final class TabStrip {
    /** How far the strip comes in from, in GUI pixels. */
    static final float SLIDE = 80;
    private static final int ALPHA = 224;
    /** The narrowest strip, so a short list still reads as one. */
    private static final int LEAST = 118;
    /** Past this much of the screen a strip is no strip; it only grows on when names would be left out. */
    private static final float WIDE = 0.7f;
    private static final int PLACE = 13;
    private static final int LINE_SMALL = 10;
    private static final int MOST_COLUMNS = 4;
    private static final int[] LINES = {TabListStyle.LINE, 10, TabListStyle.LINE_COMPACT};
    private static final int HEAD = 8;
    private static final int HEAD_GAP = 3;
    private static final int LEVEL_GAP = 5;
    /** An end this close to the screen's lower edge goes all the way down. */
    private static final int NEAR = 12;

    /** The way the names stand; another one than the design only for pictures to compare ({@code -Dsbu.tabNames=beside}). */
    static TabNames.Way way = sample(System.getProperty("sbu.tabNames", ""));
    /** What was drawn last, "23 of 23", for the game test. */
    static String drawnNames = "";
    private static Known known;

    private TabStrip() {
    }

    static TabNames.Way sample(String name) {
        for (TabNames.Way each : TabNames.Way.values()) {
            if (each.name().equalsIgnoreCase(name)) {
                return each;
            }
        }
        return TabNames.Way.UNDER;
    }

    /** One list of players and where it stands; its heading is {@code line + 1} high. */
    record People(TabHalves.Block block, TabNames.Crowd crowd, float x, float y, float width) {
        int height(int line) {
            return line + 1 + crowd.rows() * line;
        }
    }

    /** Where everything goes. {@code tops} and {@code widths} are the sections' columns. */
    record Fit(int line, List<List<TabHalves.Block>> columns, float[] lefts, float[] widths, float top,
            List<People> people, boolean heads, boolean levels, boolean aboutInOne, float width, float height, float cost) {
        int hidden() {
            return people.stream().mapToInt(each -> each.crowd().more()).sum();
        }
    }

    /**
     * What the strip is laid out for. The list is read twenty times a second and says something new about once: until then
     * it keeps its places ({@code says}, {@link #says}).
     */
    private record Known(TabSheet.Plan plan, List<Object> says, int width, int height, boolean narrow, TabNames.Way way, Rect keep, Fit fit) {
    }

    /**
     * Draws the strip and returns {@code true}, or {@code false} when the sections need more room than a strip has.
     *
     * @param keep the bars at the bottom, which the strip stays off when it can; null when there are none
     */
    static boolean draw(GuiGraphicsExtractor graphics, TabSheet.Plan plan, IntFunction<TabListStyle.Row> rows,
            int screenWidth, int screenHeight, Theme theme, boolean narrow, boolean bare, Rect keep) {
        String place = bare ? "" : plan.strip().getFirst().title();
        List<String> about = bare ? List.of() : about(plan.strip());
        Known last = known;
        boolean same = last != null && last.width() == screenWidth && last.height() == screenHeight && last.narrow() == narrow
                && last.way() == way && Objects.equals(last.keep(), keep);
        if (!same || last.plan() != plan) {
            List<TabHalves.Block> players = nearFirst(TabHalves.blocks(plan.players(), rows));
            List<TabHalves.Block> groups = TabHalves.blocks(plan.groups(), rows);
            List<Object> says = says(place, about, players, groups);
            Fit fit = same && last.says().equals(says) ? last.fit()
                    : fit(way, players, groups, about, place, screenWidth, screenHeight, narrow, keep);
            last = new Known(plan, says, screenWidth, screenHeight, narrow, way, keep, fit);
            known = last;
        }
        Fit fit = last.fit();
        if (fit == null) {
            return false;
        }
        int pad = TabHalves.PAD;
        float height = fit.height() > screenHeight - NEAR ? screenHeight : fit.height();
        TabHalves.drawnWidth = fit.width();
        TabHalves.panel = new Rect(0, 0, fit.width() + 1, height + 1);
        int shown = fit.people().stream().mapToInt(each -> each.crowd().shown()).sum();
        drawnNames = shown + " of " + (shown + fit.hidden());
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            // It starts left of the edge, so nothing shows behind it while it slides in.
            painter.fillRect(-SLIDE, 0, fit.width() + SLIDE, height, 0,
                    ALPHA << 24 | theme.color(ThemeTokens.HUD_BACKGROUND) & 0xFFFFFF);
            int edge = theme.color(ThemeTokens.PIXEL_OUTLINE);
            painter.fillRect(fit.width(), 0, 1, height + (height < screenHeight ? 1 : 0), 0, edge);
            if (height < screenHeight) {
                painter.fillRect(-SLIDE, height, fit.width() + SLIDE, 1, 0, edge);
            }
            if (!place.isEmpty()) {
                head(painter, theme, place, about, fit);
            }
            for (int c = 0; c < fit.columns().size(); c++) {
                TabHalves.column(graphics, painter, theme, fit.columns().get(c), fit.lefts()[c], fit.top(), fit.widths()[c],
                        fit.line());
            }
            for (People people : fit.people()) {
                people(graphics, painter, theme, people, fit);
            }
        } finally {
            painter.end();
        }
        return true;
    }

    /** Everything the strip draws, to compare: words, widths (they change with the font), colours and heads. */
    static List<Object> says(String place, List<String> about, List<TabHalves.Block> players, List<TabHalves.Block> groups) {
        List<Object> out = new ArrayList<>();
        out.add(place);
        out.add(TabHalves.MEASURE.width("Players 0", TextStyle.BODY));
        out.addAll(about);
        for (List<TabHalves.Block> blocks : List.of(players, groups)) {
            for (TabHalves.Block block : blocks) {
                out.add(block.title());
                out.add(block.value());
                out.add(block.colour());
                for (TabListStyle.Row row : block.rows()) {
                    // A line in the server's own colours has no words of its own here: its letters with their styles are.
                    out.add(row.text() == null ? row : letters(row));
                }
            }
        }
        return out;
    }

    private static List<Object> letters(TabListStyle.Row row) {
        List<Object> out = new ArrayList<>();
        out.add(row.width());
        row.text().accept((index, style, codepoint) -> {
            out.add(codepoint);
            out.add(style);
            return true;
        });
        return out;
    }

    /** You and your party first, then players you marked, then everybody in the order Hypixel sends. */
    static List<TabHalves.Block> nearFirst(List<TabHalves.Block> players) {
        List<TabHalves.Block> out = new ArrayList<>(players.size());
        for (TabHalves.Block block : players) {
            List<TabListStyle.Row> rows = new ArrayList<>(block.rows());
            rows.sort(Comparator.comparingInt(row -> row.near() ? 0 : row.mark() != null ? 1 : 2));
            out.add(new TabHalves.Block(block.title(), block.value(), block.colour(), rows));
        }
        return out;
    }

    /** The place with the server at the right, then the profile and the pet, beside each other where they fit. */
    private static void head(MinecraftPainter painter, Theme theme, String place, List<String> about, Fit fit) {
        int pad = TabHalves.PAD;
        float right = fit.width() - pad;
        float y = pad;
        painter.text(place, pad, y, TextStyle.TITLE, TabHalves.PLACE, TextShadow.SHADOW);
        if (!about.isEmpty()) {
            painter.text(about.getFirst(), right - TabHalves.MEASURE.width(about.getFirst(), TextStyle.CAPTION), y + 2,
                    TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.SHADOW);
        }
        y += PLACE;
        for (int i = 1; i < about.size(); i++) {
            String line = about.get(i);
            float x = fit.aboutInOne() && i == about.size() - 1 && i > 1
                    ? right - TabHalves.MEASURE.width(line, TextStyle.CAPTION) : pad;
            painter.text(line, x, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.SHADOW);
            y += fit.aboutInOne() ? 0 : LINE_SMALL;
        }
    }

    private static void people(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, People people, Fit fit) {
        TabHalves.Block block = people.block();
        int line = fit.line();
        float textY = people.y() + (line - 9) / 2f;
        painter.text(block.title(), people.x(), textY, TextStyle.MEDIUM, block.colour(), TextShadow.SHADOW);
        painter.text(String.valueOf(count(block)), people.x() + TabHalves.MEASURE.width(block.title(), TextStyle.MEDIUM) + 5, textY,
                TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
        for (TabNames.Cell cell : people.crowd().cells()) {
            float x = people.x() + cell.x();
            float y = people.y() + line + 1 + cell.row() * line;
            if (cell.player() == TabNames.MORE) {
                painter.text(more(people.crowd().more()), x, y + (line - 9) / 2f, TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
            } else {
                name(graphics, painter, theme, block.rows().get(cell.player()), x, y, cell.width(), fit);
            }
        }
    }

    /** A small head, the name in its rank's colour, the player's own mark on them, and the level at the column's end. */
    private static void name(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, TabListStyle.Row row,
            float x, float y, float width, Fit fit) {
        if (row.kind() != TabListStyle.Kind.PLAYER) {
            TabListStyle.drawRow(graphics, painter, theme, row, x, y, width, fit.line());
            return;
        }
        float textY = y + (fit.line() - 9) / 2f;
        if (row.near()) {
            painter.fillRect(x - 2, y, width + 4, fit.line(), 0, 0x1EFFFFFF);
        }
        float tx = x;
        if (fit.heads()) {
            if (row.head() != null) {
                TabListStyle.face(graphics, row.head(), x, y + (fit.line() - HEAD) / 2f, HEAD);
            }
            tx += HEAD + HEAD_GAP;
        }
        String who = who(row);
        painter.text(who, tx, textY, TextStyle.BODY, row.rank() == 0 ? theme.color(ThemeTokens.TEXT) : row.rank(), TextShadow.NONE);
        if (row.mark() != null) {
            painter.text(row.mark().text(), tx + TabHalves.MEASURE.width(who, TextStyle.BODY) + 3, textY, TextStyle.MEDIUM,
                    0xFF000000 | row.mark().rgb(), TextShadow.NONE);
        }
        if (fit.levels() && row.right() != null) {
            painter.text(row.right(), x + width - TabHalves.MEASURE.width(row.right(), TextStyle.CAPTION), textY,
                    TextStyle.CAPTION, LevelPlate.color(Long.parseLong(row.right())), TextShadow.NONE);
        }
    }

    /** The name alone: what Hypixel sends after it (emblems, profile marks) would cost a column. */
    private static String who(TabListStyle.Row row) {
        int end = row.left().indexOf(' ');
        return end > 0 ? row.left().substring(0, end) : row.left();
    }

    private static float width(TabListStyle.Row row, boolean heads, boolean levels) {
        if (row.kind() != TabListStyle.Kind.PLAYER) {
            return row.width();
        }
        return (float) Math.ceil((heads ? HEAD + HEAD_GAP : 0) + TabHalves.MEASURE.width(who(row), TextStyle.BODY)
                + (row.mark() == null ? 0 : 3 + TabHalves.MEASURE.width(row.mark().text(), TextStyle.MEDIUM))
                + (levels && row.right() != null ? LEVEL_GAP + TabHalves.MEASURE.width(row.right(), TextStyle.CAPTION) : 0));
    }

    private static String more(int count) {
        return String.format(Locale.ROOT, "+%d more", count);
    }

    /** How many players the list says it has, and never fewer than it names. */
    static int count(TabHalves.Block block) {
        return TabHalves.count(block.value(), block.rows().size());
    }

    /** The cheapest layout of all, or null when the sections fit in none. */
    static Fit fit(TabNames.Way way, List<TabHalves.Block> players, List<TabHalves.Block> groups, List<String> about,
            String place, int screenWidth, int screenHeight, boolean narrow, Rect keep) {
        Fit best = null;
        List<TabListStyle.Row> all = players.stream().flatMap(block -> block.rows().stream()).toList();
        boolean levels = way != TabNames.Way.FLOW && all.stream().anyMatch(row -> row.right() != null);
        boolean heads = all.stream().anyMatch(row -> row.head() != null);
        // From everything about a player to the bare name.
        for (int less = 0; less < 3; less++) {
            boolean withLevels = levels && less == 0;
            boolean withHeads = heads && less < 2;
            if (less == 1 && !levels || less == 2 && !heads) {
                continue;
            }
            List<float[]> names = new ArrayList<>();
            for (TabHalves.Block block : players) {
                float[] widths = new float[block.rows().size()];
                for (int i = 0; i < widths.length; i++) {
                    widths[i] = width(block.rows().get(i), withHeads, withLevels);
                }
                names.add(widths);
            }
            for (int l = narrow ? LINES.length - 1 : 0; l < LINES.length; l++) {
                for (int columns = 1; columns <= Math.clamp(groups.size(), 1, MOST_COLUMNS); columns++) {
                    Fit fit = fit(way, players, names, groups, about, place, screenWidth, screenHeight, keep, LINES[l], columns,
                            withHeads, withLevels, 120 * less + (l == 0 ? 0 : 50 * l * l) + 10 * columns);
                    if (fit != null && (best == null || fit.cost() < best.cost())) {
                        best = fit;
                    }
                }
            }
        }
        return best;
    }

    private static Fit fit(TabNames.Way way, List<TabHalves.Block> players, List<float[]> names, List<TabHalves.Block> groups,
            List<String> about, String place, int screenWidth, int screenHeight, Rect keep, int line, int columns,
            boolean heads, boolean levels, float cost) {
        int pad = TabHalves.PAD;
        List<List<TabHalves.Block>> flow = groups.isEmpty() ? List.of() : pack(groups, line, columns);
        if (flow.size() < columns && columns > 1) {
            return null;
        }
        float[] widths = new float[flow.size()];
        float sections = Math.max(0, flow.size() - 1) * TabHalves.COLUMN_GAP;
        int tallest = 0;
        for (int c = 0; c < widths.length; c++) {
            for (TabHalves.Block block : flow.get(c)) {
                widths[c] = Math.max(widths[c], (float) Math.ceil(block.width()));
            }
            sections += widths[c];
            tallest = Math.max(tallest, TabHalves.height(flow.get(c), line));
        }
        float least = Math.max(LEAST, sections);
        if (!place.isEmpty()) {
            least = Math.max(least, TabHalves.MEASURE.width(place, TextStyle.TITLE)
                    + (about.isEmpty() ? 0 : 10 + TabHalves.MEASURE.width(about.getFirst(), TextStyle.CAPTION)));
            for (int i = 1; i < about.size(); i++) {
                least = Math.max(least, TabHalves.MEASURE.width(about.get(i), TextStyle.CAPTION));
            }
        }
        least = (float) Math.ceil(least);
        float most = screenWidth - 2 * pad - 4;
        Fit best = null;
        if (way == TabNames.Way.BESIDE) {
            // One to six columns of names; the block beside them stays as wide as it is.
            for (int c = 1; c <= 6; c++) {
                Fit fit = put(way, players, names, flow, widths, sections, least, tallest, about, place, least, c, screenWidth,
                        screenHeight, keep, line, heads, levels, cost);
                best = fit != null && (best == null || fit.cost() < best.cost()) ? fit : best;
            }
            return best;
        }
        for (float inner = least; inner <= most; inner += 24) {
            Fit fit = put(way, players, names, flow, widths, sections, least, tallest, about, place, inner, 0, screenWidth,
                    screenHeight, keep, line, heads, levels, cost);
            best = fit != null && (best == null || fit.cost() < best.cost()) ? fit : best;
        }
        return best;
    }

    /** One layout with its cost, or null when it has no room. */
    private static Fit put(TabNames.Way way, List<TabHalves.Block> players, List<float[]> names,
            List<List<TabHalves.Block>> flow, float[] columns, float sections, float least, int tallest, List<String> about,
            String place, float inner, int nameColumns, int screenWidth, int screenHeight, Rect keep, int line, boolean heads,
            boolean levels, float cost) {
        int pad = TabHalves.PAD;
        boolean inOne = about.size() < 3 || about.size() == 3 && TabHalves.MEASURE.width(about.get(1), TextStyle.CAPTION) + 14
                + TabHalves.MEASURE.width(about.get(2), TextStyle.CAPTION) <= inner;
        float top = pad + (place.isEmpty() ? 0 : PLACE + TabHalves.GROUP_GAP - 1
                + (about.size() < 2 ? 0 : inOne ? LINE_SMALL : (about.size() - 1) * LINE_SMALL));
        boolean beside = way == TabNames.Way.BESIDE;
        float x = beside && !flow.isEmpty() ? pad + inner + TabHalves.COLUMN_GAP + 4 : pad;
        float y = beside ? top : top + (tallest > 0 ? tallest + TabHalves.GROUP_GAP + 2 : 0);
        float bottom = top + tallest;
        float room = beside ? screenWidth - pad - 4 - x : inner;
        List<People> people = new ArrayList<>();
        int hidden = 0;
        float wide = 0;
        for (int p = 0; p < players.size(); p++) {
            TabHalves.Block block = players.get(p);
            // Each list after this one keeps room for its heading and a line.
            int later = (players.size() - 1 - p) * (TabHalves.GROUP_GAP + 2 * line + 1);
            int rows = (int) ((screenHeight - pad - y - line - 1 - later) / line);
            if (beside) {
                rows = Math.min(rows, Math.max(Math.ceilDiv(names.get(p).length + 1, nameColumns),
                        (int) ((bottom - y - line - 1 - later) / line)));
            }
            int unseen = count(block) - block.rows().size();
            var crowd = TabNames.place(way, names.get(p), unseen, room, rows, beside ? nameColumns : Integer.MAX_VALUE,
                    TabHalves.MEASURE.width(more(99), TextStyle.BODY));
            if (crowd == null) {
                return null;
            }
            if (way == TabNames.Way.UNDER) {
                crowd = TabNames.spread(crowd, room);
            }
            float title = TabHalves.MEASURE.width(block.title(), TextStyle.MEDIUM) + 5
                    + TabHalves.MEASURE.width(String.valueOf(count(block)), TextStyle.MEDIUM);
            People each = new People(block, crowd, x, y, Math.max(title, crowd.width()));
            people.add(each);
            hidden += crowd.more() - unseen;
            wide = Math.max(wide, each.width());
            y += each.height(line);
            bottom = Math.max(bottom, y);
            y += TabHalves.GROUP_GAP;
        }
        float width = beside && !people.isEmpty() ? x + wide + pad : inner + 2 * pad;
        float height = bottom + pad;
        if (width > screenWidth - 2 || height > screenHeight) {
            return null;
        }
        // The columns of sections share what the names or the top line need beyond them.
        float[] widths = columns.clone();
        float[] lefts = new float[widths.length];
        float left = pad;
        for (int c = 0; c < widths.length; c++) {
            widths[c] += (float) Math.floor(Math.max(0, inner - sections) / widths.length);
            lefts[c] = left;
            left += widths[c] + TabHalves.COLUMN_GAP;
        }
        boolean onBars = keep != null && keep.intersects(new Rect(0, 0, width + 2, height + 2));
        cost += 600 * width * height / (screenWidth * screenHeight) + (onBars ? 700 : 0)
                + (width > screenWidth * WIDE ? 500 : 0) + (hidden > 0 ? 2500 + 60 * hidden : 0);
        return new Fit(line, flow, lefts, widths, top, List.copyOf(people), heads, levels, inOne, width, height, cost);
    }

    /** The sections in reading order over this many columns, so that the tallest is as short as it can be. */
    static List<List<TabHalves.Block>> pack(List<TabHalves.Block> groups, int line, int columns) {
        int count = Math.min(columns, groups.size());
        int limit = 0;
        for (TabHalves.Block group : groups) {
            limit = Math.max(limit, group.height(line));
        }
        while (true) {
            List<List<TabHalves.Block>> out = new ArrayList<>();
            List<TabHalves.Block> column = new ArrayList<>();
            int used = 0;
            for (TabHalves.Block group : groups) {
                int height = group.height(line) + (used > 0 ? TabHalves.GROUP_GAP : 0);
                if (used > 0 && used + height > limit) {
                    out.add(column);
                    column = new ArrayList<>();
                    used = 0;
                    height = group.height(line);
                }
                column.add(group);
                used += height;
            }
            out.add(column);
            if (out.size() <= count) {
                return out;
            }
            limit++;
        }
    }

    /** What stands under the place: the server, the profile with its level and bank, the pet. */
    static List<String> about(List<TabSheet.Block> strip) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < strip.size(); i++) {
            TabSheet.Block block = strip.get(i);
            String detail = block.detail().startsWith("Level ") ? "level " + block.detail().substring(6) : block.detail();
            String line = i == 0 ? detail : detail.isEmpty() ? block.title() : block.title() + ", " + detail;
            if (!line.isEmpty()) {
                out.add(line);
            }
        }
        return out;
    }

    /** A player's head in a dark frame; the player's own mark on them colours the frame. */
    static void head(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, TabListStyle.Row row, float x,
            float y, int size) {
        painter.fillRect(x - 1, y - 1, size + 2, size + 2, 0,
                row.mark() == null ? theme.color(ThemeTokens.PIXEL_OUTLINE) : 0xFF000000 | row.mark().rgb());
        TabListStyle.face(graphics, row.head(), x, y, size);
    }
}
