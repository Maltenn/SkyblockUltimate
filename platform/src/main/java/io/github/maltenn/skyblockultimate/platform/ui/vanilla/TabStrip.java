package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The tab list as a strip down the left edge (round 17, "Side strip"): the place and who you are at the
 * top, the sections under each other with their colour down the side, and the players as heads at the
 * bottom. The rest of the screen stays free. {@link TabListStyle} slides it in from the edge.
 */
final class TabStrip {
    /** How far the strip comes in from, in GUI pixels. */
    static final float SLIDE = 80;
    private static final int ALPHA = 224;
    /** The narrowest column, so a short list still reads as a strip. */
    private static final int LEAST = 118;
    /** The most of the screen the strip may cover; past it the two halves hold more. */
    private static final float MOST = 0.7f;
    private static final int PLACE = 13;
    private static final int LINE_SMALL = 10;
    private static final int HEAD_GAP = 3;
    /** Rows and heads, from roomy to tight. */
    private static final int[][] SIZES = {{TabListStyle.LINE, 16}, {TabListStyle.LINE_COMPACT, 16},
            {TabListStyle.LINE_COMPACT, 8}};

    private TabStrip() {
    }

    /** Where everything goes; {@code head} is 0 when the players stand as names. */
    record Fit(int line, int head, List<List<TabHalves.Block>> columns, float column, float width) {
        float inner() {
            return width - 2 * TabHalves.PAD;
        }

        int count() {
            return Math.max(1, columns.size());
        }
    }

    /** Draws the strip and returns {@code true}, or {@code false} when the list needs more room than a strip has. */
    static boolean draw(GuiGraphicsExtractor graphics, TabSheet.Plan plan, IntFunction<TabListStyle.Row> rows,
            int screenWidth, Theme theme, boolean narrow, boolean bare) {
        int screenHeight = graphics.guiHeight();
        List<TabHalves.Block> players = TabHalves.blocks(plan.players(), rows);
        List<String> about = bare ? List.of() : about(plan.strip());
        String place = bare ? "" : plan.strip().getFirst().title();
        Fit fit = fit(players, TabHalves.blocks(plan.groups(), rows), about, place, screenWidth, screenHeight, narrow);
        if (fit == null) {
            return false;
        }
        TabHalves.drawnWidth = fit.width();
        int pad = TabHalves.PAD;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            // It starts left of the edge, so nothing shows behind it while it slides in.
            painter.fillRect(-SLIDE, 0, fit.width() + SLIDE, screenHeight, 0,
                    ALPHA << 24 | theme.color(ThemeTokens.HUD_BACKGROUND) & 0xFFFFFF);
            painter.fillRect(fit.width(), 0, 1, screenHeight, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            float y = pad;
            if (!place.isEmpty()) {
                painter.text(place, pad, y, TextStyle.TITLE, TabHalves.PLACE, TextShadow.SHADOW);
                y += PLACE;
                for (String line : about) {
                    painter.text(line, pad, y, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                            TextShadow.SHADOW);
                    y += LINE_SMALL;
                }
                y += TabHalves.GROUP_GAP - 1;
            }
            float x = pad;
            for (List<TabHalves.Block> column : fit.columns()) {
                TabHalves.column(graphics, painter, theme, column, x, y, fit.column(), fit.line());
                x += fit.column() + TabHalves.COLUMN_GAP;
            }
            players(graphics, painter, theme, players, fit, screenHeight - pad - playersHeight(players, fit));
        } finally {
            painter.end();
        }
        return true;
    }

    /** The largest text and the fewest columns that hold the whole list, or null. */
    static Fit fit(List<TabHalves.Block> players, List<TabHalves.Block> groups, List<String> about, String place,
            int screenWidth, int screenHeight, boolean narrow) {
        float least = Math.max(LEAST, TabHalves.MEASURE.width(place, TextStyle.TITLE));
        for (String line : about) {
            least = Math.max(least, TabHalves.MEASURE.width(line, TextStyle.CAPTION));
        }
        int top = place.isEmpty() ? 0 : PLACE + about.size() * LINE_SMALL + TabHalves.GROUP_GAP - 1;
        boolean heads = players.stream().flatMap(block -> block.rows().stream()).anyMatch(row -> row.head() != null);
        for (int columns = 1; columns <= 3; columns++) {
            for (int s = narrow ? SIZES.length - 1 : 0; s < SIZES.length; s++) {
                int line = SIZES[s][0];
                List<List<TabHalves.Block>> flow = groups.isEmpty() ? List.of() : TabHalves.flow(groups, line, columns);
                int count = Math.max(1, flow.size());
                float gaps = (count - 1) * TabHalves.COLUMN_GAP;
                float column = (least - gaps) / count;
                int tallest = 0;
                for (List<TabHalves.Block> blocks : flow) {
                    for (TabHalves.Block block : blocks) {
                        column = Math.max(column, block.width());
                    }
                    tallest = Math.max(tallest, TabHalves.height(blocks, line));
                }
                if (!heads) {
                    for (TabHalves.Block block : players) {
                        column = Math.max(column, block.width());
                    }
                }
                column = (float) Math.ceil(column);
                Fit fit = new Fit(line, heads ? SIZES[s][1] : 0, flow, column, column * count + gaps + 2 * TabHalves.PAD);
                int height = 2 * TabHalves.PAD + top + tallest + (tallest > 0 ? TabHalves.GROUP_GAP : 0)
                        + playersHeight(players, fit);
                if (fit.width() <= screenWidth * MOST && height <= screenHeight) {
                    return fit;
                }
            }
        }
        return null;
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

    /** How many players stand beside each other: heads, or names under the sections' columns. */
    private static int across(Fit fit) {
        return fit.head() == 0 ? fit.count() : Math.max(1, (int) ((fit.inner() - 2 + HEAD_GAP) / (fit.head() + HEAD_GAP)));
    }

    private static int step(Fit fit) {
        return fit.head() == 0 ? fit.line() : fit.head() + HEAD_GAP;
    }

    static int playersHeight(List<TabHalves.Block> players, Fit fit) {
        int height = 0;
        for (TabHalves.Block block : players) {
            height += (height > 0 ? TabHalves.GROUP_GAP : 0) + fit.line() + 1
                    + Math.ceilDiv(block.rows().size(), across(fit)) * step(fit);
        }
        return height;
    }

    private static void players(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme,
            List<TabHalves.Block> players, Fit fit, float y) {
        int pad = TabHalves.PAD;
        int across = across(fit);
        int step = step(fit);
        for (TabHalves.Block block : players) {
            float textY = y + (fit.line() - 9) / 2f;
            painter.text(block.title(), pad, textY, TextStyle.MEDIUM, block.colour(), TextShadow.SHADOW);
            painter.text(block.value(), fit.width() - pad - TabHalves.MEASURE.width(block.value(), TextStyle.MEDIUM), textY,
                    TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
            y += fit.line() + 1;
            for (int i = 0; i < block.rows().size(); i++) {
                TabListStyle.Row row = block.rows().get(i);
                float rowY = y + i / across * step;
                if (fit.head() == 0) {
                    TabListStyle.drawRow(graphics, painter, theme, row, pad + i % across * (fit.column() + TabHalves.COLUMN_GAP),
                            rowY, fit.column(), fit.line());
                } else if (row.head() != null) {
                    head(graphics, painter, theme, row, pad + 1 + i % across * step, rowY + 1, fit.head());
                }
            }
            y += Math.ceilDiv(block.rows().size(), across) * step + TabHalves.GROUP_GAP;
        }
    }

    /** A player's head in a dark frame; the player's own mark on them colours the frame. */
    static void head(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, TabListStyle.Row row, float x,
            float y, int size) {
        painter.fillRect(x - 1, y - 1, size + 2, size + 2, 0,
                row.mark() == null ? theme.color(ThemeTokens.PIXEL_OUTLINE) : 0xFF000000 | row.mark().rgb());
        TabListStyle.face(graphics, row.head(), x, y, size);
    }
}
