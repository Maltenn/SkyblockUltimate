package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.tab.TabFigures;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The tab list with its three most useful numbers large (round 17, "Three numbers"): each in a sunken
 * field with its word under it ({@link TabFigures} picks them), everything else in quiet rows below, and
 * the players as small heads along the foot.
 */
final class TabNumbers {
    /** How many numbers stand large. */
    static final int MOST = 3;
    private static final int LEAST = 262;
    private static final int ALPHA = 214;
    private static final int GAP = 7;
    private static final int COLUMN_GAP = 14;
    private static final int PLACE = 13;
    private static final int WELL = 38;
    private static final int LINE_SMALL = 10;
    private static final int HEAD = 8;
    private static final int HEAD_GAP = 4;
    /** The line over the heads and the heads themselves. */
    private static final int FOOT = 14;

    private TabNumbers() {
    }

    /** The sheet at one row height. */
    record Fit(int line, List<List<TabHalves.Block>> columns, float[] widths, float width, int height) {
    }

    /** Draws the sheet and returns {@code true}, or {@code false} when the list does not fit under the numbers. */
    static boolean draw(GuiGraphicsExtractor graphics, TabSheet.Plan plan, List<TabFigures.Figure> figures,
            IntFunction<TabListStyle.Row> rows, int screenWidth, int screenHeight, Theme theme, boolean narrow,
            boolean bare) {
        List<TabSheet.Block> strip = bare ? List.of() : plan.strip();
        Fit fit = fit(rest(TabHalves.blocks(plan.groups(), rows), plan, figures), strip.size(), !figures.isEmpty(),
                TabListFit.room(screenWidth), screenHeight - 12, narrow);
        if (fit == null) {
            return false;
        }
        TabHalves.drawnWidth = fit.width();
        TabHalves.panel = new Rect(Math.round((screenWidth - fit.width()) / 2), 8, fit.width(), fit.height());
        int pad = TabHalves.PAD;
        float left = Math.round((screenWidth - fit.width()) / 2);
        float y = 8;
        float right = left + fit.width() - pad;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            painter.fillRect(left, y, fit.width(), fit.height(), 0,
                    ALPHA << 24 | theme.color(ThemeTokens.HUD_BACKGROUND) & 0xFFFFFF);
            painter.strokeRect(left - 1, y - 1, fit.width() + 2, fit.height() + 2, 1, 0,
                    theme.color(ThemeTokens.PIXEL_OUTLINE));
            float x = left + pad;
            foot(graphics, painter, theme, plan, rows, x, y + fit.height() - pad - FOOT + 1, right);
            y += pad;
            if (!strip.isEmpty()) {
                TabSheet.Block place = strip.getFirst();
                painter.text(place.title(), x, y, TextStyle.MEDIUM, TabHalves.PLACE, TextShadow.SHADOW);
                painter.text(place.detail(), right - TabHalves.MEASURE.width(place.detail(), TextStyle.CAPTION), y,
                        TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED), TextShadow.SHADOW);
                y += PLACE;
            }
            if (!figures.isEmpty()) {
                float each = (fit.width() - 2 * pad - GAP * (figures.size() - 1)) / figures.size();
                for (int i = 0; i < figures.size(); i++) {
                    float from = Math.round(x + i * (each + GAP));
                    well(painter, theme, plan, figures.get(i), from, y, Math.round(x + i * (each + GAP) + each) - from);
                }
                y += WELL + GAP;
            }
            for (int i = 1; i < strip.size(); i++) {
                TabSheet.Block block = strip.get(i);
                painter.text(block.title(), x, y, TextStyle.BODY, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
                painter.text(block.detail(), right - TabHalves.MEASURE.width(block.detail(), TextStyle.CAPTION), y,
                        TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.SHADOW);
                y += LINE_SMALL;
            }
            y += strip.size() > 1 ? GAP - 2 : 0;
            for (int c = 0; c < fit.columns().size(); c++) {
                quiet(graphics, painter, theme, fit.columns().get(c), x, y, fit.widths()[c], fit.line());
                x += fit.widths()[c] + COLUMN_GAP;
            }
        } finally {
            painter.end();
        }
        return true;
    }

    /** The sections without what stands large already. */
    static List<TabHalves.Block> rest(List<TabHalves.Block> blocks, TabSheet.Plan plan, List<TabFigures.Figure> figures) {
        List<TabHalves.Block> out = new ArrayList<>();
        for (int g = 0; g < blocks.size(); g++) {
            TabHalves.Block block = blocks.get(g);
            List<TabListStyle.Row> rows = new ArrayList<>(block.rows());
            String value = block.value();
            boolean large = false;
            for (TabFigures.Figure figure : figures) {
                if (figure.group() != g) {
                    continue;
                }
                if (figure.slot() >= 0) {
                    rows.set(plan.groups().get(g).slots().indexOf(figure.slot()), null);
                    large = true;
                } else if (figure.value().equals(value)) {
                    value = "";
                    large = true;
                }
            }
            rows.removeIf(Objects::isNull);
            if (!large || !rows.isEmpty()) {
                out.add(new TabHalves.Block(block.title(), value, block.colour(), rows));
            }
        }
        return out;
    }

    /**
     * The sheet with two columns of sections, or more when the screen is too low, or null.
     *
     * @param about how many blocks the top line has (the place first), 0 when the player hid it
     */
    static Fit fit(List<TabHalves.Block> groups, int about, boolean numbers, int roomWidth, int roomHeight, boolean narrow) {
        int fixed = 2 * TabHalves.PAD + FOOT + (about > 0 ? PLACE : 0) + (numbers ? WELL + GAP : 0)
                + (about > 1 ? (about - 1) * LINE_SMALL + GAP - 2 : 0);
        for (int line : narrow ? new int[] {TabListStyle.LINE_COMPACT} : new int[] {TabListStyle.LINE, TabListStyle.LINE_COMPACT}) {
            for (int columns = 2; columns <= 4; columns++) {
                List<List<TabHalves.Block>> flow = groups.isEmpty() ? List.of() : TabHalves.flow(groups, line, columns);
                float[] widths = new float[flow.size()];
                float sum = Math.max(0, flow.size() - 1) * COLUMN_GAP;
                int tallest = 0;
                for (int c = 0; c < widths.length; c++) {
                    for (TabHalves.Block block : flow.get(c)) {
                        widths[c] = Math.max(widths[c], width(block));
                    }
                    sum += widths[c];
                    tallest = Math.max(tallest, TabHalves.height(flow.get(c), line));
                }
                float inner = Math.max(LEAST - 2 * TabHalves.PAD, sum);
                for (int c = 0; c < widths.length; c++) {
                    widths[c] += (inner - sum) / widths.length;
                }
                int height = fixed + tallest + (tallest > 0 ? GAP - 2 : 0);
                if (inner + 2 * TabHalves.PAD <= roomWidth && height <= roomHeight) {
                    return new Fit(line, flow, widths, inner + 2 * TabHalves.PAD, height);
                }
            }
        }
        return null;
    }

    private static float width(TabHalves.Block block) {
        float width = TabHalves.MEASURE.width(block.title(), TextStyle.MEDIUM)
                + (block.value().isEmpty() ? 0 : 8 + TabHalves.MEASURE.width(block.value(), TextStyle.MEDIUM));
        for (TabListStyle.Row row : block.rows()) {
            width = Math.max(width, row.width());
        }
        return (float) Math.ceil(width);
    }

    /** One large number over its word. */
    private static void well(MinecraftPainter painter, Theme theme, TabSheet.Plan plan, TabFigures.Figure figure, float x,
            float y, float width) {
        Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, x, y, width, WELL, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
        Surfaces.bevel(painter, theme, x, y, width, WELL, true);
        // The game's font stays sharp at twice its size only.
        TextStyle large = TextStyle.DISPLAY.withSize(UiFonts.smooth() ? 20 : 18);
        int colour = figure.group() < 0 ? theme.color(ThemeTokens.TEXT) : TabHalves.colour(plan.groups(), figure.group());
        painter.pushClip(x + 1, y, width - 2, WELL);
        try {
            painter.text(figure.value(), x + 7, y + 20 - TabHalves.MEASURE.baseline(large), large, colour, TextShadow.SHADOW);
            painter.text(figure.label(), x + 7, y + 26, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.SHADOW);
        } finally {
            painter.popClip();
        }
    }

    private static void quiet(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
            List<TabHalves.Block> blocks, float x, float y, float width, int line) {
        for (TabHalves.Block block : blocks) {
            float textY = y + (line - 9) / 2f;
            painter.text(block.title(), x, textY, TextStyle.MEDIUM, block.colour(), TextShadow.SHADOW);
            painter.text(block.value(), x + width - TabHalves.MEASURE.width(block.value(), TextStyle.MEDIUM), textY,
                    TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
            float rowY = y + line + 1;
            for (TabListStyle.Row row : block.rows()) {
                TabListStyle.drawRow(graphics, painter, theme, row, x, rowY, width, line);
                rowY += row.height(line);
            }
            y += block.height(line) + TabHalves.GROUP_GAP;
        }
    }

    /** "12 players" at the right, and as many heads as stand beside it. */
    private static void foot(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, TabSheet.Plan plan,
            IntFunction<TabListStyle.Row> rows, float x, float y, float right) {
        painter.fillRect(x, y, right - x, 1, 0, 0x24FFFFFF);
        y += 5;
        List<TabListStyle.Row> heads = new ArrayList<>();
        int players = 0;
        for (TabSheet.Group group : plan.players()) {
            players += TabHalves.count(group.value(), group.slots().size());
            for (int slot : group.slots()) {
                TabListStyle.Row row = rows.apply(slot);
                if (row.head() != null) {
                    heads.add(row);
                }
            }
        }
        String words = count(plan.players());
        float wordsWidth = TabHalves.MEASURE.width(words, TextStyle.CAPTION);
        int room = Math.max(0, (int) ((right - x - wordsWidth - 24) / (HEAD + HEAD_GAP)));
        int shown = Math.min(heads.size(), room);
        for (int i = 0; i < shown; i++) {
            TabStrip.head(graphics, painter, theme, heads.get(i), x + 1 + i * (HEAD + HEAD_GAP), y, HEAD);
        }
        if (shown > 0 && players > shown) {
            painter.text("+" + (players - shown), x + shown * (HEAD + HEAD_GAP) + 1, y, TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED), TextShadow.SHADOW);
        }
        painter.text(words, right - wordsWidth, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                TextShadow.SHADOW);
    }

    /** "12 players", or "3 coop, 5 guests" where the list has two kinds. */
    static String count(List<TabSheet.Group> players) {
        StringBuilder out = new StringBuilder();
        for (TabSheet.Group group : players) {
            String count = group.value().isEmpty() ? String.valueOf(group.slots().size()) : group.value();
            out.append(out.isEmpty() ? "" : ", ").append(count).append(' ').append(group.title().toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }
}
