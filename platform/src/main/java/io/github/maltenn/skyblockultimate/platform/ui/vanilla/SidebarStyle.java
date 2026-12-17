package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * The scoreboard as a HUD card (design-language.md 9.9): on the right edge, vertically centred as
 * vanilla. The title, the website line, the date and lobby id line, blank spacer lines and the red
 * score numbers are left out by default, and the SkyBlock date and time lines while our clock card
 * is on the HUD.
 *
 * <p>Round 6 (Marc: "looks really ugly; try a bunch of different styles; maybe more transparent or
 * smaller"): one reading of the lines (location, time and date for the header; purse, Bits and the
 * objective as symbol rows; other {@code Label: value} rows; the rest as restyled text), drawn in
 * one of the {@link Style}s, chosen by {@code appearance.game_ui.scoreboard_style}. Its default
 * follows the look: <b>Overhaul</b> draws {@link Style#GLASS} (round 7, Marc's pick), while
 * <b>Lite</b> and <b>Classic</b> leave the game's own scoreboard alone (round 7, Marc: "the right
 * hand scoreboard should probably just be the Minecraft Hypixel one"). The round 6 study and its
 * sheet: docs/design/overhaul/r6-scoreboard.md.
 */
public final class SidebarStyle {
    private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value)
            .reversed()
            .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);
    private static final Pattern LABELLED = Pattern.compile("^\\s*([^:]{1,24}):\\s+(.+?)\\s*$");
    private static final Pattern DATE_LINE = Pattern.compile("^\\s*(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+\\S+\\s*$");
    private static final Pattern SKYBLOCK_DATE = Pattern.compile(
            "^(?:Early |Late )?(?:Spring|Summer|Autumn|Winter) \\d{1,2}(?:st|nd|rd|th)$");
    private static final Pattern SKYBLOCK_TIME = Pattern.compile("^\\d{1,2}:\\d{2} ?(?:am|pm)(?: \\S)?$");
    private static final io.github.maltenn.skyblockultimate.api.Id CLOCK =
            io.github.maltenn.skyblockultimate.api.Id.of("everyday.event_timers");
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    /** Symbols (round 5): the coin, Bits' diamond (the Booster Cookie menu's), the objective, the location. */
    static final String PURSE_ICON = "gold_ingot";
    static final String BITS_ICON = "diamond";
    static final String OBJECTIVE_ICON = "target";
    static final String LOCATION_ICON = "filled_map";
    private static final float ICON = 9;
    private static final float ICON_GAP = 4;
    /** The game's gold and aqua, through the server colour table. */
    private static final int GOLD = 0xFFAA00;
    private static final int AQUA = 0x55FFFF;

    private SidebarStyle() {
    }

    /**
     * One line of the card: a symbol and a value ({@code icon} set), a label and a value
     * ({@code label} set), or the line's own text ({@code text} set, with a score for a scoreboard
     * that is not Hypixel's).
     */
    private record Row(String icon, String label, String value, int valueRgb, FormattedCharSequence text, String score) {
        static Row symbol(String icon, String value, int rgb) {
            return new Row(icon, null, value, rgb, null, null);
        }

        static Row labelled(String label, String value) {
            return new Row(null, label, value, -1, null, null);
        }

        static Row text(FormattedCharSequence text, String score) {
            return new Row(null, null, null, -1, text, score);
        }
    }

    /** What the scoreboard says, read once per frame. */
    private record Board(String location, String date, String time, List<Row> rows, String title) {
    }

    /** Whether our SkyBlock clock card is on the HUD now (then the sidebar's date and time lines are left out). */
    private static boolean clockShown() {
        var host = VanillaStyle.host();
        if (host == null) {
            return false;
        }
        var runtime = host.runtime();
        return runtime.widgets().contains(CLOCK) && runtime.live(CLOCK);
    }

    /** Draws the scoreboard as our card and returns {@code true}, or {@code false} for the game to draw it. */
    public static boolean draw(GuiGraphicsExtractor graphics, Objective objective) {
        if (!VanillaStyle.on(VanillaStyle.Area.SCOREBOARD)) {
            return false;
        }
        try {
            Theme theme = VanillaStyle.theme();
            boolean lite = VanillaStyle.lite();
            Style style = style(lite);
            draw(graphics, read(objective, theme, style), theme, lite, style);
            VanillaStyle.drawn(VanillaStyle.Area.SCOREBOARD);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.SCOREBOARD, e);
            return false;
        }
    }

    /**
     * Reads the lines. Purse, Bits and the objective become symbol rows; the flat Lite card draws
     * them as words. The Pixel style keeps the lines in the game font.
     */
    private static Board read(Objective objective, Theme theme, Style style) {
        Scoreboard scoreboard = objective.getScoreboard();
        boolean server = VanillaStyle.setting(VanillaStyle.SCOREBOARD_SERVER);
        boolean clock = clockShown();
        boolean smooth = UiFonts.smooth() && !style.gameFont();
        StyledText.Look look = new StyledText.Look(ServerColors.Where.HUD, smooth ? TextStyle.BODY : null,
                theme.color(ThemeTokens.TEXT) & 0xFFFFFF);
        List<Row> rows = new ArrayList<>();
        String location = null;
        String date = null;
        String time = null;
        List<PlayerScoreEntry> entries = scoreboard.listPlayerScores(objective).stream()
                .filter(entry -> !entry.isHidden())
                .sorted(ORDER)
                .limit(15)
                .toList();
        // Hypixel's scores only order the lines (15 down to 1, all different): those red numbers
        // are dropped (9.9). Any other scoreboard (kills, points) keeps its numbers.
        net.minecraft.network.chat.numbers.NumberFormat format =
                objective.numberFormatOrDefault(net.minecraft.network.chat.numbers.StyledFormat.SIDEBAR_DEFAULT);
        boolean lineNumbers = entries.stream().allMatch(entry -> entry.value() >= 0 && entry.value() <= 15)
                && entries.stream().map(PlayerScoreEntry::value).distinct().count() == entries.size();
        boolean objectiveNext = false;
        for (PlayerScoreEntry entry : entries) {
            PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            FormattedCharSequence text = PlayerTeam.formatNameForTeam(team, entry.ownerName()).getVisualOrderText();
            String plain = StyledText.plain(text);
            String stripped = plain.strip();
            if (stripped.isEmpty()) {
                continue; // blank spacer lines
            }
            if (!server && stripped.toLowerCase(Locale.ROOT).contains("hypixel.net")) {
                continue;
            }
            if (!server && DATE_LINE.matcher(plain).matches()) {
                continue; // the real date and the lobby id (Density first: nothing a player reads)
            }
            boolean isDate = SKYBLOCK_DATE.matcher(stripped).matches();
            boolean isTime = SKYBLOCK_TIME.matcher(stripped).matches();
            if (clock && (isDate || isTime)) {
                continue; // our clock card shows the SkyBlock date and time
            }
            if (isDate) {
                date = stripped;
                continue;
            }
            if (isTime) {
                time = stripped;
                continue;
            }
            if (stripped.startsWith("⏣") || stripped.startsWith("ф")) {
                String place = stripped.substring(1).strip();
                if (location == null) {
                    location = place;
                } else {
                    rows.add(Row.labelled("Location", place));
                }
                continue;
            }
            if (stripped.equalsIgnoreCase("Objective")) {
                objectiveNext = true; // the next line says what it is
                continue;
            }
            if (objectiveNext) {
                objectiveNext = false;
                // The objective keeps the server's colours, after its symbol in Overhaul.
                rows.add(new Row(OBJECTIVE_ICON, null, null, -1,
                        StyledText.restyle(StyledText.stripLeading(text), look), null));
                continue;
            }
            Matcher labelled = LABELLED.matcher(plain);
            if (labelled.matches()) {
                String label = labelled.group(1).strip();
                String value = labelled.group(2).strip();
                if (label.equals("Purse") || label.equals("Piggy")) {
                    int gold = VanillaStyle.color(GOLD, ServerColors.Where.HUD);
                    rows.addFirst(Row.symbol(PURSE_ICON, value, gold));
                } else if (label.equals("Bits")) {
                    int aqua = VanillaStyle.color(AQUA, ServerColors.Where.HUD);
                    boolean afterPurse = !rows.isEmpty() && PURSE_ICON.equals(rows.getFirst().icon());
                    rows.add(afterPurse ? 1 : 0, Row.symbol(BITS_ICON, value, aqua));
                } else {
                    rows.add(Row.labelled(label, value));
                }
                continue;
            }
            String score = lineNumbers ? null : entry.formatValue(entry.numberFormatOverride() == null ? format
                    : entry.numberFormatOverride()).getString().strip();
            rows.add(Row.text(StyledText.restyle(StyledText.stripLeading(text), look),
                    score == null || score.isEmpty() ? null : score));
        }
        String title = null;
        if (VanillaStyle.setting(VanillaStyle.SCOREBOARD_TITLE)) {
            String raw = StyledText.plain(objective.getDisplayName().getVisualOrderText()).strip();
            if (!raw.isEmpty()) {
                title = raw.substring(0, 1).toUpperCase(Locale.ROOT) + raw.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        return new Board(location, date, time, rows, title);
    }

    /**
     * The round 6 style study (Marc: "looks really ugly; try a bunch of different styles; maybe
     * more transparent or smaller"). Each style is a recipe over the same rows.
     */
    enum Style {
        /** Round 5's lit card (Overhaul) or flat card (Lite). */
        CARD,
        /** No card: the text with a soft shadow on a faint gradient that fades in from the screen edge. */
        FADE,
        /**
         * Overhaul's own (round 7): tinted glass with a lit rim and a faint accent glow, the time
         * stacked over the date beside the location, and outlined, top-lit text.
         */
        GLASS,
        /** Round 6's lighter glass card at four fifths of the size. */
        COMPACT,
        /** No surface at all: outlined text, small symbols, no header rule. */
        MINIMAL,
        /** A slim panel flush to the right edge with an accent line along its inner side. */
        STRIP,
        /** Lite: square, the game font and its shadow, a dark panel with an indigo pixel frame. */
        PIXEL;

        static Style of(String name, boolean lite) {
            return switch (name) {
                case "card" -> CARD;
                case "fade" -> FADE;
                case "glass" -> GLASS;
                case "compact" -> COMPACT;
                case "minimal" -> MINIMAL;
                case "strip" -> STRIP;
                case "pixel" -> PIXEL;
                default -> lite ? PIXEL : GLASS;
            };
        }

        boolean rightAligned() {
            return this == FADE || this == STRIP;
        }

        boolean gameFont() {
            return this == PIXEL;
        }

        float scale() {
            return this == COMPACT ? 0.8f : 1f;
        }

        float icon() {
            return switch (this) {
                case MINIMAL -> 7;
                case PIXEL -> 8;
                default -> ICON;
            };
        }

        TextShadow shadow() {
            return switch (this) {
                case CARD, GLASS, COMPACT, STRIP -> TextShadow.NONE;
                case FADE -> TextShadow.SHADOW;
                case MINIMAL -> TextShadow.OUTLINE;
                case PIXEL -> TextShadow.SHADOW;
            };
        }
    }

    /** The current style: the player's choice, or the look's own. */
    static Style style(boolean lite) {
        return Style.of(VanillaStyle.scoreboardStyle(), lite);
    }

    /** What one style needs while drawing: the painter, the font and the text recipe. */
    private record Pen(GuiGraphicsExtractor graphics, MinecraftPainter painter, Font font, Style style) {
        float width(String text, TextStyle textStyle) {
            return style.gameFont() || !UiFonts.smooth() ? font.width(text) : MEASURE.width(text, textStyle);
        }

        float width(FormattedCharSequence text) {
            return font.width(text);
        }

        void text(String text, float x, float y, TextStyle textStyle, int argb) {
            if (style.gameFont()) {
                graphics.text(font, text, Math.round(x), Math.round(y), argb, true);
                return;
            }
            if (style == Style.GLASS && UiFonts.smooth()) {
                lively(text, x, y, textStyle, argb);
                return;
            }
            painter.text(text, x, y, textStyle, argb, style.shadow());
        }

        /**
         * Glass's text (round 7, Marc: "more 3D or lively"): a soft drop shadow, a crisp
         * one-device-pixel dark outline, the colour, and a top light (the upper glyph rows a step
         * brighter), so every line reads as lit from above over any background.
         */
        private void lively(String text, float x, float y, TextStyle textStyle, int argb) {
            float px = 1f / UiFonts.guiScale();
            int alpha = argb >>> 24;
            painter.text(text, x, y + 2 * px, textStyle, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.5f)),
                    TextShadow.NONE);
            painter.text(text, x + px, y + 3 * px, textStyle, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.28f)),
                    TextShadow.NONE);
            int dark = Colors.withAlpha(0xFF000000 | OUTLINE_RGB, Math.round(alpha * 0.9f));
            for (float[] step : RING) {
                painter.text(text, x + step[0] * px, y + step[1] * px, textStyle, dark, TextShadow.NONE);
            }
            painter.text(text, x, y, textStyle, argb, TextShadow.NONE);
            float w = width(text, textStyle);
            for (int i = 0; i < TOP_LIGHT.length; i++) {
                painter.pushClip(x - 1, y + i, w + 2, 1);
                painter.text(text, x, y, textStyle, Colors.mix(argb, 0xFFFFFFFF, TOP_LIGHT[i]) & 0x00FFFFFF
                        | alpha << 24, TextShadow.NONE);
                painter.popClip();
            }
        }

        /** The same treatment for a line the game lays out in its own colours (the objective). */
        private void lively(FormattedCharSequence text, int x, int y) {
            float px = 1f / UiFonts.guiScale();
            shifted(recolored(text, c -> 0x000000), x, y + 2 * px, 0x80000000);
            shifted(recolored(text, c -> 0x000000), x + px, y + 3 * px, 0x48000000);
            FormattedCharSequence dark = recolored(text, c -> OUTLINE_RGB);
            for (float[] step : RING) {
                shifted(dark, x + step[0] * px, y + step[1] * px, 0xE6000000 | OUTLINE_RGB);
            }
            graphics.text(font, text, x, y, -1, false);
            float w = font.width(text);
            for (int i = 0; i < TOP_LIGHT.length; i++) {
                float light = TOP_LIGHT[i];
                painter.pushClip(x - 1, y + i, w + 2, 1);
                graphics.text(font, recolored(text, c -> Colors.mix(0xFF000000 | c, 0xFFFFFFFF, light) & 0xFFFFFF),
                        x, y, -1, false);
                painter.popClip();
            }
        }

        private void shifted(FormattedCharSequence text, float x, float y, int argb) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            graphics.text(font, text, 0, 0, argb, false);
            graphics.pose().popMatrix();
        }

        void text(FormattedCharSequence text, float x, float y) {
            int ix = Math.round(x);
            int iy = Math.round(y);
            if (style.gameFont()) {
                graphics.text(font, text, ix, iy, -1, true);
                return;
            }
            if (style == Style.GLASS && UiFonts.smooth()) {
                lively(text, ix, iy);
                return;
            }
            if (style.shadow() == TextShadow.OUTLINE && UiFonts.smooth()) {
                outline(text, ix, iy);
            } else {
                UiFonts.edge(graphics, font, text, ix, iy);
            }
            graphics.text(font, text, ix, iy, -1, !UiFonts.smooth() && style != Style.CARD);
        }

        /** A one-device-pixel dark ring under a line the game lays out (MINIMAL over the bright sky). */
        private void outline(FormattedCharSequence text, int x, int y) {
            float px = 1f / UiFonts.guiScale();
            int rgb = OUTLINE_RGB;
            FormattedCharSequence dark = sink -> text.accept((index, s, codepoint) ->
                    sink.accept(index, s.withColor(rgb).withoutShadow(), codepoint));
            float[][] steps = {{-px, 0}, {px, 0}, {0, -px}, {0, px}};
            for (float[] step : steps) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(x + step[0], y + step[1]);
                graphics.text(font, dark, 0, 0, 0xFF000000 | rgb, false);
                graphics.pose().popMatrix();
            }
        }
    }

    /** The outline under MINIMAL's text: the modern theme's darkest indigo, not black. */
    private static final int OUTLINE_RGB = 0x07061A;
    /** Glass's outline: eight one-device-pixel steps around the glyphs. */
    private static final float[][] RING = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    /** Glass's top light: how much brighter each of the upper glyph rows (GUI pixels from the line top) is. */
    private static final float[] TOP_LIGHT = {0.42f, 0.34f, 0.24f, 0.12f, 0.04f};

    /** {@code text} with every character's colour mapped (no colour counts as white); shadows off. */
    private static FormattedCharSequence recolored(FormattedCharSequence text,
            java.util.function.IntUnaryOperator rgb) {
        return sink -> text.accept((index, s, codepoint) -> {
            net.minecraft.network.chat.TextColor color = s.getColor();
            int from = color == null ? 0xFFFFFF : color.getValue();
            return sink.accept(index, s.withColor(rgb.applyAsInt(from) & 0xFFFFFF).withoutShadow(), codepoint);
        });
    }

    /**
     * Lays out the header (the location after a map symbol, the time, the SkyBlock date) and the
     * rows, then draws them in the chosen style.
     */
    private static void draw(GuiGraphicsExtractor graphics, Board board, Theme theme, boolean lite, Style style) {
        List<Row> rows = board.rows();
        String heading = board.location() != null ? board.location() : board.title();
        if (rows.isEmpty() && heading == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        Pen pen = new Pen(graphics, painter, font, style);
        boolean right = style.rightAligned();
        boolean symbols = style != Style.CARD || !lite;
        float icon = style.icon();
        float iconGap = style == Style.MINIMAL ? 3 : ICON_GAP;
        float padX = switch (style) {
            case MINIMAL -> 0;
            case STRIP -> 6;
            case FADE -> 8;
            case PIXEL -> 5;
            default -> theme.number(ThemeTokens.HUD_PADDING, 6) + 1;
        };
        float padY = switch (style) {
            case MINIMAL -> 0;
            case STRIP -> 5;
            case FADE -> 8;
            case PIXEL -> 5;
            default -> theme.number(ThemeTokens.HUD_PADDING_V, 4) + 1;
        };
        float labelGap = theme.number(ThemeTokens.HUD_LABEL_GAP, 8);
        float rowGap = switch (style) {
            case STRIP, PIXEL -> 2;
            case MINIMAL -> 2;
            default -> theme.number(ThemeTokens.HUD_ROW_GAP, 3);
        };
        float lineHeight = 9;
        boolean rule = style == Style.CARD || style == Style.GLASS || style == Style.COMPACT || style == Style.PIXEL;
        float headerGap = rule ? 5 : 3; // above and below the hairline, or the space after the header
        boolean headerIcon = board.location() != null && symbols;

        // The header: one line (location and time) and the date under it; right-aligned styles put
        // the time and the date together on the second line. Glass (round 7, Marc: "stack the time
        // with the date to be compact") stacks the time over the date at the right of the location.
        boolean stacked = style == Style.GLASS && board.time() != null && board.date() != null;
        String sub = null;
        String headTime = board.time();
        if (stacked) {
            headTime = null;
        } else if ((right || style == Style.GLASS) && board.time() != null) {
            sub = board.date() == null ? board.time() : board.time() + "  ·  " + board.date();
            headTime = null;
        } else if (board.date() != null) {
            sub = board.date();
        }
        float stackWidth = stacked
                ? Math.max(pen.width(board.time(), TextStyle.MEDIUM), pen.width(board.date(), TextStyle.CAPTION)) : 0;
        float headerWidth = 0;
        int headerLines = 0;
        if (heading != null) {
            headerLines = sub == null && !stacked ? 1 : 2;
            headerWidth = (headerIcon ? icon + iconGap : 0) + pen.width(heading, TextStyle.MEDIUM)
                    + (headTime == null ? 0 : labelGap + pen.width(headTime, TextStyle.BODY))
                    + (stacked ? labelGap + 4 + stackWidth : 0);
            if (sub != null) {
                headerWidth = Math.max(headerWidth, pen.width(sub, TextStyle.BODY));
            }
        }
        float content = headerWidth;
        for (Row row : rows) {
            content = Math.max(content, rowWidth(pen, row, symbols, icon, iconGap, labelGap));
        }
        content = Math.max(content, style == Style.CARD ? 84 : 0);
        float headerHeight = headerLines == 0 ? 0
                : stacked ? lineHeight + STACK_GAP + 8 + (rows.isEmpty() ? 0 : 2 * headerGap + 1)
                : headerLines * lineHeight + (headerLines - 1) * rowGap
                        + (rows.isEmpty() ? 0 : rule ? 2 * headerGap + 1 : headerGap + rowGap);
        float bodyHeight = rows.isEmpty() ? 0 : rows.size() * lineHeight + (rows.size() - 1) * rowGap;
        float width = (float) Math.ceil(content + 2 * padX);
        float height = (float) Math.ceil(2 * padY + headerHeight + bodyHeight);
        float scale = style.scale();
        float margin = switch (style) {
            case FADE, STRIP -> 0;
            case MINIMAL -> 6;
            default -> theme.number(ThemeTokens.HUD_MARGIN, 4);
        };
        float x = graphics.guiWidth() - margin - width * scale;
        float bottom = graphics.guiHeight() / 2f + height * scale / 3f;
        float y = Math.round(bottom - height * scale);

        try {
            painter.pushTransform(x, y, scale);
            surface(painter, theme, lite, style, width, height, heading != null && !rows.isEmpty(),
                    padY + headerHeight - headerGap - 1);
            float cy = padY;
            float left = padX;
            float rightEdge = width - padX;
            if (heading != null) {
                float hw = (headerIcon ? icon + iconGap : 0) + pen.width(heading, TextStyle.MEDIUM);
                float hx = right ? rightEdge - hw : left;
                // Stacked, the location sits centred on the two lines of time and date.
                float hy = stacked ? cy + (lineHeight + STACK_GAP + 8 - lineHeight) / 2f : cy;
                hy = Math.round(hy);
                if (headerIcon) {
                    painter.item(LOCATION_ICON, hx, hy + (9 - icon) / 2, icon);
                    hx += icon + iconGap;
                }
                int headColor = style == Style.PIXEL ? 0xFFFFFFFF : theme.color(ThemeTokens.ACCENT_TEXT);
                pen.text(heading, hx, hy, TextStyle.MEDIUM, headColor);
                int quiet = quiet(theme, style);
                if (stacked) {
                    float tw = pen.width(board.time(), TextStyle.MEDIUM);
                    pen.text(board.time(), rightEdge - tw, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT));
                    float dw = pen.width(board.date(), TextStyle.CAPTION);
                    pen.text(board.date(), rightEdge - dw, cy + lineHeight + STACK_GAP, TextStyle.CAPTION, quiet);
                    cy += STACK_GAP + 8; // the date line under the time: 8 high, after a 1 px gap
                }
                if (headTime != null) {
                    float tw = pen.width(headTime, TextStyle.BODY);
                    pen.text(headTime, rightEdge - tw, cy, TextStyle.BODY, quiet);
                }
                if (sub != null) {
                    cy += lineHeight + rowGap;
                    float sw = pen.width(sub, TextStyle.BODY);
                    pen.text(sub, right ? rightEdge - sw : left, cy, TextStyle.BODY, quiet);
                }
                cy += lineHeight;
                if (!rows.isEmpty()) {
                    if (rule) {
                        cy += headerGap;
                        if (style == Style.PIXEL) {
                            painter.fillRect(left, cy, width - 2 * padX, 1, 0, PIXEL_FRAME_BOTTOM);
                        } else if (style == Style.GLASS) {
                            // A lit hairline that fades out at both ends, over a dark one: an etched line.
                            float span = width - 2 * padX;
                            painter.fillHorizontalGradient(left, cy, span, 1, 0, 0x60000000 | OUTLINE_RGB,
                                    0xA0000000 | OUTLINE_RGB, 0.5f, 0x00000000 | OUTLINE_RGB);
                            int lit = theme.color(ThemeTokens.ACCENT_TEXT) & 0x00FFFFFF;
                            painter.fillHorizontalGradient(left, cy + 1, span, 1, 0, 0x60000000 | lit, 0x38000000 | lit,
                                    0.45f, 0x00000000 | lit);
                        } else {
                            Surfaces.line(painter, theme, style == Style.CARD ? 0 : left, cy,
                                    style == Style.CARD ? width : width - 2 * padX, 0, hairline(theme, style));
                        }
                        cy += 1 + headerGap;
                    } else {
                        cy += headerGap + rowGap;
                    }
                }
            }
            for (Row row : rows) {
                drawRow(pen, theme, row, symbols, icon, iconGap, left, rightEdge, cy, right);
                cy += lineHeight + rowGap;
            }
        } finally {
            painter.popTransform();
            painter.end();
        }
    }

    /**
     * Quiet text (the time, the date, labels): the HUD label colour on the card; brighter where
     * the world shows through, so it still reads over glowstone and sky.
     */
    private static int quiet(Theme theme, Style style) {
        return switch (style) {
            case CARD -> theme.color(ThemeTokens.HUD_LABEL);
            case PIXEL -> 0xFFA8A8C8;
            default -> theme.color(ThemeTokens.TEXT_SECONDARY);
        };
    }

    /** The hairline under the header: the HUD border on the card, fainter on glass. */
    private static int hairline(Theme theme, Style style) {
        int base = theme.color(ThemeTokens.HUD_BORDER);
        return style == Style.CARD ? base : (base & 0x00FFFFFF) | (Math.min(0xFF, (base >>> 24) * 2 / 3) << 24);
    }

    /** The Pixel style's frame, after the game's tooltip frame but in our indigo. */
    private static final int PIXEL_FRAME_TOP = 0xC05A5CFF;
    private static final int PIXEL_FRAME_BOTTOM = 0xA02C2B8F;
    private static final int PIXEL_FILL = 0xB0100A24;

    /** Draws the surface behind the scoreboard in the style's recipe, at the local origin. */
    private static void surface(MinecraftPainter painter, Theme theme, boolean lite, Style style, float width,
            float height, boolean header, float headerBand) {
        float radius = theme.number(ThemeTokens.RADIUS_HUD, 4);
        switch (style) {
            case CARD -> {
                if (!lite) {
                    Surfaces.floatShadow(painter, theme, 0, 0, width, height, radius);
                }
                Surfaces.fill(painter, theme, Surfaces.Kind.HUD, 0, 0, width, height, radius,
                        theme.color(ThemeTokens.HUD_BACKGROUND));
                Surfaces.hudEdge(painter, theme, 0, 0, width, height, radius, theme.color(ThemeTokens.HUD_BORDER));
                if (!lite) {
                    Surfaces.signatureHighlight(painter, theme, 0, 0, width, radius);
                    if (header) {
                        // A soft accent wash behind the header, fading out before the hairline.
                        int wash = theme.color(ThemeTokens.ACCENT_SOFT);
                        int clear = wash & 0x00FFFFFF;
                        painter.fillGradient(1, 1, width - 2, headerBand, Math.max(0, radius - 1), wash,
                                io.github.maltenn.skyblockultimate.core.ui.Colors.mix(wash, clear, 0.5f), 0.6f, clear);
                    }
                }
            }
            case GLASS -> glass(painter, theme, width, height, radius);
            case COMPACT -> {
                int base = theme.color(ThemeTokens.HUD_BACKGROUND) & 0x00FFFFFF;
                int alpha = 0x90;
                painter.fillGradient(0, 0, width, height, radius, (alpha + 0x10) << 24 | base, alpha << 24 | base, 0.5f,
                        (alpha - 0x08) << 24 | base);
                painter.strokeRect(0, 0, width, height, 1, radius, 0x26FFFFFF);
                painter.fillRect(radius, 0.5f, width - 2 * radius, 1, 0, 0x14FFFFFF);
            }
            case FADE -> {
                // Darkest at the screen edge, gone well before the text's left end; feathered top and bottom.
                int deep = OUTLINE_RGB;
                float feather = Math.min(14, height / 3);
                int steps = 14;
                for (int i = 0; i < steps; i++) {
                    float t = (i + 0.5f) / steps;
                    int a = Math.round(FADE_ALPHA * t * t * (3 - 2 * t)); // smoothstep: no visible rim
                    float stripe = feather / steps;
                    fadeRow(painter, deep, a, width, i * stripe, stripe);
                    fadeRow(painter, deep, a, width, height - (i + 1) * stripe, stripe);
                }
                fadeRow(painter, deep, FADE_ALPHA, width, feather, height - 2 * feather);
            }
            case MINIMAL -> {
                // No surface: the outline carries the text.
            }
            case STRIP -> {
                int base = theme.color(ThemeTokens.HUD_BACKGROUND) & 0x00FFFFFF;
                painter.fillHorizontalGradient(0, 0, width, height, 0, 0x60000000 | base, 0x90000000 | base, 0.5f,
                        0xA8000000 | base);
                painter.fillGradient(0, 0, 2, height, 0, theme.color(ThemeTokens.ACCENT) & 0x40FFFFFF,
                        theme.color(ThemeTokens.ACCENT), 0.5f, theme.color(ThemeTokens.ACCENT) & 0x40FFFFFF);
            }
            case PIXEL -> {
                painter.fillRect(1, 0, width - 2, height, 0, PIXEL_FILL);
                painter.fillRect(0, 1, 1, height - 2, 0, PIXEL_FILL);
                painter.fillRect(width - 1, 1, 1, height - 2, 0, PIXEL_FILL);
                painter.fillGradient(1, 1, 1, height - 2, 0, PIXEL_FRAME_TOP, PIXEL_FRAME_TOP, 0.5f, PIXEL_FRAME_BOTTOM);
                painter.fillGradient(width - 2, 1, 1, height - 2, 0, PIXEL_FRAME_TOP, PIXEL_FRAME_TOP, 0.5f,
                        PIXEL_FRAME_BOTTOM);
                painter.fillRect(2, 1, width - 4, 1, 0, PIXEL_FRAME_TOP);
                painter.fillRect(2, height - 2, width - 4, 1, 0, PIXEL_FRAME_BOTTOM);
            }
        }
    }

    /** The gap between the stacked time and date. */
    private static final float STACK_GAP = 1;

    /** How dark the Fade style gets at the screen edge. */
    private static final int FADE_ALPHA = 0xA8;

    /**
     * Glass (round 7, Marc's pick, pushed further): a soft ground shadow and a dark hairline outside
     * so it holds over bright sky; tinted glass darkest at the foot; a faint accent glow pooled in
     * the top left inside the glass; a lit rim (brighter along the top, fading down the sides).
     */
    private static void glass(MinecraftPainter painter, Theme theme, float width, float height, float radius) {
        int base = theme.color(ThemeTokens.HUD_BACKGROUND) & 0x00FFFFFF;
        painter.shadow(0, 0, width, height, radius, 8, 2, 0x38000000);
        painter.strokeRect(-1, -1, width + 2, height + 2, 1, radius + 1, 0x40000000 | OUTLINE_RGB);
        painter.fillGradient(0, 0, width, height, radius, 0xA8000000 | base, 0xB4000000 | base, 0.55f, 0xC6000000 | base);
        int accent = theme.color(ThemeTokens.ACCENT) & 0x00FFFFFF;
        painter.pushClip(0, 0, width, height);
        painter.radialLight(width * 0.22f, 0, width * 0.85f, height * 0.7f, 0x48000000 | accent);
        painter.popClip();
        // The rim: a light top edge, sides fading from it, a darker foot.
        painter.strokeRect(0, 0, width, height, 1, radius, 0x14FFFFFF);
        painter.fillHorizontalGradient(radius, 0, width - 2 * radius, 1, 0, 0x30FFFFFF, 0x4CFFFFFF, 0.5f, 0x30FFFFFF);
        painter.fillGradient(0, radius, 1, height * 0.6f, 0, 0x26FFFFFF, 0x0EFFFFFF, 0.5f, 0x00FFFFFF);
        painter.fillGradient(width - 1, radius, 1, height * 0.6f, 0, 0x26FFFFFF, 0x0EFFFFFF, 0.5f, 0x00FFFFFF);
        painter.fillRect(radius, height - 1, width - 2 * radius, 1, 0, 0x30000000);
    }

    /** One band of the Fade style: clear on the left, {@code alpha} at the screen edge. */
    private static void fadeRow(MinecraftPainter painter, int rgb, int alpha, float width, float y, float height) {
        if (alpha <= 0 || height <= 0) {
            return;
        }
        int edge = alpha << 24 | rgb;
        int mid = (alpha / 2) << 24 | rgb;
        float lead = 40;
        painter.fillHorizontalGradient(-lead, y, width + lead, height, 0, rgb, mid, 0.5f, edge);
    }

    private static float rowWidth(Pen pen, Row row, boolean symbols, float icon, float iconGap, float labelGap) {
        if (row.icon() != null && symbols && row.text() != null) {
            return icon + iconGap + pen.width(row.text());
        }
        if (row.text() != null) {
            return pen.width(row.text()) + (row.score() == null ? 0 : labelGap + pen.width(row.score(), TextStyle.MEDIUM));
        }
        if (row.icon() != null && symbols) {
            return icon + iconGap + pen.width(row.value(), TextStyle.MEDIUM);
        }
        String label = row.label() != null ? row.label() : wordFor(row.icon());
        return pen.width(label, TextStyle.BODY) + labelGap + pen.width(row.value(), TextStyle.MEDIUM);
    }

    /** Lite's card keeps words: the symbol's word. */
    private static String wordFor(String icon) {
        if (PURSE_ICON.equals(icon)) {
            return "Purse";
        }
        if (BITS_ICON.equals(icon)) {
            return "Bits";
        }
        return "";
    }

    /** One row: a symbol and its value or text, a label and a value, or the line's own text. */
    private static void drawRow(Pen pen, Theme theme, Row row, boolean symbols, float icon, float iconGap, float left,
            float right, float cy, boolean alignRight) {
        MinecraftPainter painter = pen.painter();
        float iconY = cy + (9 - icon) / 2;
        if (row.icon() != null && symbols && row.text() != null) {
            float w = icon + iconGap + pen.width(row.text());
            float x = alignRight ? right - w : left;
            painter.item(row.icon(), x, iconY, icon);
            pen.text(row.text(), x + icon + iconGap, cy);
            return;
        }
        if (row.icon() != null && symbols && row.value() != null) {
            float w = icon + iconGap + pen.width(row.value(), TextStyle.MEDIUM);
            float x = alignRight ? right - w : left;
            painter.item(row.icon(), x, iconY, icon);
            pen.text(row.value(), x + icon + iconGap, cy, TextStyle.MEDIUM, 0xFF000000 | row.valueRgb());
            return;
        }
        if (row.text() != null) {
            float tw = pen.width(row.text());
            float sw = row.score() == null ? 0 : pen.width(row.score(), TextStyle.MEDIUM);
            float x = alignRight ? right - tw - (row.score() == null ? 0 : sw + 8) : left;
            pen.text(row.text(), x, cy);
            if (row.score() != null) {
                pen.text(row.score(), right - sw, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY));
            }
            return;
        }
        String label = row.label() != null ? row.label() : wordFor(row.icon());
        float vw = pen.width(row.value(), TextStyle.MEDIUM);
        float lw = pen.width(label, TextStyle.BODY);
        float lx = alignRight ? right - vw - 8 - lw : left;
        int quiet = quiet(theme, pen.style());
        pen.text(label, lx, cy, TextStyle.BODY, quiet);
        int color = row.valueRgb() >= 0 ? 0xFF000000 | row.valueRgb()
                : pen.style() == Style.PIXEL ? 0xFFFFFFFF : theme.color(ThemeTokens.TEXT);
        pen.text(row.value(), right - vw, cy, TextStyle.MEDIUM, color);
    }
}
