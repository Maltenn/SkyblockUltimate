package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The tab list in two halves (Marc, round 15): the players on the left; on the right a strip with
 * where you are, your profile and your pet, and under it the groups, each with its own colour down
 * the side and on its name, on an 80 % panel. {@link TabListStyle} draws the rows.
 */
final class TabHalves {
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private static final int PAD = 7;
    private static final int EDGE = 2;
    private static final int INSET = 6;
    private static final int GROUP_GAP = 6;
    private static final int COLUMN_GAP = 10;
    private static final int STRIP_PAD = 4;
    private static final int STRIP_GAP = 12;
    private static final int PANEL_ALPHA = 204;
    private static final int MIN_COLUMN = 110;
    private static final int BAR = 30;
    private static final int BAR_GAP = 5;
    /** One colour per group, in order, so neighbours differ; the players keep the quiet one. */
    private static final int[] COLOURS = {0xFFFF9F6B, 0xFF7BE88F, 0xFFFFD27A, 0xFF8FE6FF, 0xFFB58CFF, 0xFFFF8A94, 0xFFC98D4E};
    private static final int PLAYERS = 0xFFAEB3DC;

    private TabHalves() {
    }

    /** A group ready to draw. */
    private record Block(String title, String value, int colour, List<TabListStyle.Row> rows) {
        int height(int line) {
            int height = line + 1;
            for (TabListStyle.Row row : rows) {
                height += row.height(line);
            }
            return height;
        }

        float width() {
            float width = MEASURE.width(title, TextStyle.MEDIUM)
                    + (value.isEmpty() ? 0 : 8 + MEASURE.width(value, TextStyle.MEDIUM));
            for (TabListStyle.Row row : rows) {
                width = Math.max(width, row.width());
            }
            return width + EDGE + INSET + (bars() ? BAR_GAP + BAR : 0);
        }

        /** The skills show how far the next level is as a bar behind the number. */
        boolean bars() {
            return title.equals("Skills");
        }
    }

    /** Where everything goes at one row height. */
    private record Layout(int line, List<List<Block>> left, List<List<Block>> right, float leftColumn, float[] rightColumns,
            int stripHeight, float width, float height) {
    }

    /** Draws the plan and returns {@code true}, or {@code false} when it does not fit the screen. */
    static boolean draw(GuiGraphicsExtractor graphics, TabSheet.Plan plan, IntFunction<TabListStyle.Row> rows,
            int screenWidth, Theme theme) {
        List<Block> players = blocks(plan.players(), rows);
        List<Block> groups = blocks(plan.groups(), rows);
        Layout layout = null;
        for (int line : new int[] {TabListStyle.LINE, TabListStyle.LINE_COMPACT}) {
            for (int columns = 2; columns <= 3 && layout == null; columns++) {
                layout = fit(players, groups, plan.strip(), line, columns, TabListFit.room(screenWidth),
                        graphics.guiHeight() - 12);
            }
        }
        if (layout == null) {
            return false;
        }
        float x = Math.round((screenWidth - layout.width()) / 2);
        float y = 8;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            int background = theme.color(ThemeTokens.HUD_BACKGROUND);
            painter.fillRect(x, y, layout.width(), layout.height(), 0, PANEL_ALPHA << 24 | background & 0xFFFFFF);
            painter.strokeRect(x, y, layout.width(), layout.height(), 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
            float cx = x + PAD;
            for (List<Block> column : layout.left()) {
                column(graphics, painter, theme, column, cx, y + PAD, layout.leftColumn(), layout.line());
                cx += layout.leftColumn() + COLUMN_GAP;
            }
            float right = x + layout.width() - PAD;
            strip(painter, theme, plan.strip(), cx, y + PAD, right - cx, layout.stripHeight());
            float gy = y + PAD + layout.stripHeight() + GROUP_GAP;
            for (int c = 0; c < layout.right().size(); c++) {
                column(graphics, painter, theme, layout.right().get(c), cx, gy, layout.rightColumns()[c], layout.line());
                cx += layout.rightColumns()[c] + COLUMN_GAP;
            }
        } finally {
            painter.end();
        }
        return true;
    }

    private static List<Block> blocks(List<TabSheet.Group> groups, IntFunction<TabListStyle.Row> rows) {
        List<Block> out = new ArrayList<>();
        int colour = 0;
        for (TabSheet.Group group : groups) {
            List<TabListStyle.Row> lines = new ArrayList<>();
            for (int slot : group.slots()) {
                lines.add(rows.apply(slot));
            }
            out.add(new Block(group.title(), group.value(),
                    group.part() == TabSheet.Part.PLAYERS ? PLAYERS : COLOURS[colour++ % COLOURS.length], lines));
        }
        return out;
    }

    private static Layout fit(List<Block> players, List<Block> groups, List<TabSheet.Block> strip, int line, int columns,
            int roomWidth, int roomHeight) {
        int inner = roomHeight - 2 * PAD;
        List<List<Block>> left = split(players, line, inner);
        float leftColumn = 0;
        for (List<Block> column : left) {
            for (Block block : column) {
                leftColumn = Math.max(leftColumn, block.width());
            }
        }
        int stripHeight = 2 * STRIP_PAD + 19;
        List<List<Block>> right = flow(groups, line, columns);
        float[] widths = new float[right.size()];
        float rightWidth = 0;
        int tallest = 0;
        for (int c = 0; c < widths.length; c++) {
            widths[c] = MIN_COLUMN;
            for (Block block : right.get(c)) {
                widths[c] = Math.max(widths[c], block.width());
            }
            rightWidth += widths[c] + (c > 0 ? COLUMN_GAP : 0);
            tallest = Math.max(tallest, height(right.get(c), line));
        }
        float stripWidth = stripWidth(strip);
        if (stripWidth > rightWidth && widths.length > 0) {
            widths[widths.length - 1] += stripWidth - rightWidth;
        }
        rightWidth = Math.max(rightWidth, stripWidth);
        int players0 = 0;
        for (List<Block> column : left) {
            players0 = Math.max(players0, height(column, line));
        }
        float width = 2 * PAD + left.size() * (leftColumn + COLUMN_GAP) + rightWidth;
        int content = Math.max(players0, stripHeight + (groups.isEmpty() ? 0 : GROUP_GAP + tallest));
        if (width > roomWidth || content > inner) {
            return null;
        }
        return new Layout(line, left, right, leftColumn, widths, stripHeight, (float) Math.ceil(width), content + 2 * PAD);
    }

    private static int height(List<Block> column, int line) {
        int height = 0;
        for (Block block : column) {
            height += block.height(line) + (height > 0 ? GROUP_GAP : 0);
        }
        return height;
    }

    /** The player lists, cut into columns no taller than {@code room}; a list that goes on has no second heading. */
    private static List<List<Block>> split(List<Block> players, int line, int room) {
        List<List<Block>> out = new ArrayList<>();
        List<Block> column = new ArrayList<>();
        int used = 0;
        for (Block block : players) {
            String title = block.title();
            String value = block.value();
            List<TabListStyle.Row> rest = block.rows();
            while (true) {
                int start = used + (used > 0 ? GROUP_GAP : 0) + line + 1;
                int fits = Math.max(0, (room - start) / line);
                if (fits == 0 && used > 0) {
                    out.add(column);
                    column = new ArrayList<>();
                    used = 0;
                    continue;
                }
                List<TabListStyle.Row> now = rest.subList(0, Math.min(Math.max(1, fits), rest.size()));
                column.add(new Block(title, value, block.colour(), now));
                used = start + now.size() * line;
                rest = rest.subList(now.size(), rest.size());
                if (rest.isEmpty()) {
                    break;
                }
                title = "";
                value = "";
                out.add(column);
                column = new ArrayList<>();
                used = 0;
            }
        }
        if (!column.isEmpty()) {
            out.add(column);
        }
        return out;
    }

    /** The groups in reading order over {@code columns} columns, about equally tall. */
    private static List<List<Block>> flow(List<Block> groups, int line, int columns) {
        List<List<Block>> out = new ArrayList<>();
        int left = height(groups, line);
        int next = 0;
        for (int c = 0; c < columns && next < groups.size(); c++) {
            int target = Math.ceilDiv(left, columns - c);
            List<Block> column = new ArrayList<>();
            int used = 0;
            while (next < groups.size()) {
                int height = groups.get(next).height(line) + (used > 0 ? GROUP_GAP : 0);
                if (c < columns - 1 && used > 0 && used + height / 2 > target) {
                    break;
                }
                column.add(groups.get(next++));
                used += height;
            }
            left -= used + GROUP_GAP;
            out.add(column);
        }
        return out;
    }

    private static void column(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, List<Block> blocks,
            float x, float y, float width, int line) {
        for (Block block : blocks) {
            int height = block.height(line);
            painter.fillRect(x, y, EDGE, height, 0, block.colour());
            float textY = y + (line - 9) / 2f;
            painter.text(block.title(), x + EDGE + INSET, textY, TextStyle.MEDIUM, block.colour(), TextShadow.SHADOW);
            if (!block.value().isEmpty()) {
                painter.text(block.value(), x + width - MEASURE.width(block.value(), TextStyle.MEDIUM), textY, TextStyle.MEDIUM,
                        theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
            }
            float ry = y + line + 1;
            for (TabListStyle.Row row : block.rows()) {
                float rowWidth = width - EDGE - INSET - (block.bars() ? BAR_GAP + BAR : 0);
                TabListStyle.drawRow(graphics, painter, theme, row, x + EDGE + INSET, ry, rowWidth, line);
                float full = block.bars() ? progress(row.right()) : -1;
                if (full >= 0) {
                    float by = ry + (line - 3) / 2f;
                    painter.fillRect(x + width - BAR, by, BAR, 3, 0, 0x30FFFFFF);
                    painter.fillRect(x + width - BAR, by, Math.round(BAR * full), 3, 0, block.colour());
                }
                ry += row.height(line);
            }
            y += height + GROUP_GAP;
        }
    }

    /** {@code 81.2%} as 0.812 and {@code MAX} as 1; negative when the value is neither. */
    static float progress(String value) {
        if (value == null) {
            return -1;
        }
        if (value.equals("MAX")) {
            return 1;
        }
        try {
            return value.endsWith("%") ? Math.clamp(Float.parseFloat(value.substring(0, value.length() - 1)) / 100, 0f, 1f) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static float stripWidth(List<TabSheet.Block> strip) {
        float width = 2 * STRIP_PAD;
        for (TabSheet.Block block : strip) {
            width += (width > 2 * STRIP_PAD ? 2 * STRIP_GAP + 1 : 0) + blockWidth(block);
        }
        return width;
    }

    private static float blockWidth(TabSheet.Block block) {
        return Math.max(MEASURE.width(block.title(), TextStyle.MEDIUM), MEASURE.width(block.detail(), TextStyle.CAPTION));
    }

    private static void strip(MinecraftPainter painter, Theme theme, List<TabSheet.Block> strip, float x, float y, float width,
            int height) {
        painter.fillRect(x, y, width, height, 0, 0x14FFFFFF);
        float cx = x + STRIP_PAD;
        for (int i = 0; i < strip.size(); i++) {
            if (i > 0) {
                painter.fillRect(cx + STRIP_GAP, y + STRIP_PAD, 1, height - 2 * STRIP_PAD, 0, 0x30FFFFFF);
                cx += 2 * STRIP_GAP + 1;
            }
            TabSheet.Block block = strip.get(i);
            painter.text(block.title(), cx, y + STRIP_PAD, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.SHADOW);
            painter.text(block.detail(), cx, y + STRIP_PAD + 10, TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_SECONDARY),
                    TextShadow.SHADOW);
            cx += blockWidth(block);
        }
    }
}
