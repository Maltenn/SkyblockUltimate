package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.platform.ui.FrostedGlass;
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
 * smaller"): one reading of the lines (location, time and date for the header; {@code Label: value}
 * rows, purse and Bits first; the objective under its word; the rest as restyled text), drawn in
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
    private static final Pattern SKYBLOCK_TIME = Pattern.compile("^(\\d{1,2}:\\d{2} ?(?:am|pm))(?: ?(\\S))?$");
    /**
     * The location line: Hypixel's location icon, then the place. The icon has been a private-use
     * glyph of its resource pack since late 2026 (docs/game-state.md), before that a text symbol.
     */
    private static final Pattern LOCATION = Pattern.compile("^[⏣ф\\uE000-\\uF8FF] *(\\S.*)$");
    private static final io.github.maltenn.skyblockultimate.api.Id CLOCK =
            io.github.maltenn.skyblockultimate.api.Id.of("everyday.event_timers");
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static Board last;

    private SidebarStyle() {
    }

    /** What the card last said, for the game test: the header's parts, then each row. */
    public static String report() {
        if (last == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        java.util.stream.Stream.of(last.location(), last.time(), last.date()).filter(java.util.Objects::nonNull)
                .forEach(parts::add);
        if (last.under() != null) {
            parts.add(1, StyledText.plain(last.under()));
        }
        for (Row row : last.rows()) {
            parts.add(row.text() != null ? StyledText.plain(row.text())
                    : row.value() == null ? row.label() : row.label() + ": " + row.value());
        }
        return String.join(" | ", parts);
    }

    /**
     * One line of the card: a word and its value ({@code label} set; without a value it heads the
     * lines under it, as {@code Objective} does), or the line's own text ({@code text} set, with a
     * score for a scoreboard that is not Hypixel's). {@code gap}: the server left a blank line
     * before it, so a little air goes there.
     */
    private record Row(String label, String value, int valueRgb, FormattedCharSequence text, String score, boolean gap) {
        static Row labelled(String label, String value, int rgb, boolean gap) {
            return new Row(label, value, rgb, null, null, gap);
        }

        static Row text(FormattedCharSequence text, String score, boolean gap) {
            return new Row(null, null, -1, text, score, gap);
        }
    }

    /** What the scoreboard says, read once per frame. */
    private record Board(String location, FormattedCharSequence under, String date, String time, int timeRgb,
            List<Row> rows, String title) {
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
            last = read(objective, theme, style);
            draw(graphics, last, theme, lite, style);
            VanillaStyle.drawn(VanillaStyle.Area.SCOREBOARD);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.SCOREBOARD, e);
            return false;
        }
    }

    /**
     * Reads the lines. Every number keeps the server's word for it (round 8, Marc: "it should say
     * Bits and Purse instead of Gold and Diamond then Objective for your goal").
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
        FormattedCharSequence under = null;
        int timeRgb = -1;
        boolean afterLocation = false;
        boolean gap = false;
        int money = 0;
        for (PlayerScoreEntry entry : entries) {
            PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
            FormattedCharSequence text = PlayerTeam.formatNameForTeam(team, entry.ownerName()).getVisualOrderText();
            String plain = StyledText.plain(text);
            String stripped = plain.strip();
            if (stripped.isEmpty()) {
                gap = !rows.isEmpty(); // blank spacer lines: a little air, not a whole line
                afterLocation = false;
                continue;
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
                timeRgb = color(text, plain.stripTrailing().length() - 1); // the sun's or the moon's
                continue;
            }
            Matcher place = LOCATION.matcher(stripped);
            if (location == null && place.matches()) {
                location = place.group(1).strip();
                afterLocation = true;
                continue;
            }
            if (SidebarPatterns.OBJECTIVE.compiled().matcher(stripped).matches() || stripped.equals("Slayer Quest")) {
                // A heading: the word (and Hypixel's direction arrow at its right), the goal under it.
                int arrow = stripped.startsWith("Slayer") ? -1 : stripped.indexOf(' ');
                rows.add(Row.labelled(arrow < 0 ? stripped : stripped.substring(0, arrow),
                        arrow < 0 ? null : stripped.substring(arrow + 1), color(text, plain.indexOf(stripped) + arrow + 1),
                        gap));
                gap = false;
                continue;
            }
            Matcher labelled = LABELLED.matcher(plain);
            if (labelled.matches()) {
                String label = labelled.group(1).strip();
                int rgb = color(text, labelled.start(2));
                // Purse, then Bits, lead the rows wherever the server puts them.
                boolean purse = label.equals("Purse") || label.equals("Piggy");
                if (purse || label.equals("Bits")) {
                    rows.add(purse ? 0 : money, Row.labelled(label, labelled.group(2).strip(), rgb, false));
                    money++;
                } else {
                    rows.add(Row.labelled(label, labelled.group(2).strip(), rgb, gap));
                    gap = false;
                }
                continue;
            }
            if (afterLocation) {
                // The garden's plot, straight under the location: part of where you are.
                under = line(text, look, theme, style);
                afterLocation = false;
                continue;
            }
            String score = lineNumbers ? null : entry.formatValue(entry.numberFormatOverride() == null ? format
                    : entry.numberFormatOverride()).getString().strip();
            rows.add(Row.text(line(text, look, theme, style),
                    score == null || score.isEmpty() ? null : score, gap));
            gap = false;
        }
        String title = null;
        if (VanillaStyle.setting(VanillaStyle.SCOREBOARD_TITLE)) {
            String raw = StyledText.plain(objective.getDisplayName().getVisualOrderText()).strip();
            if (!raw.isEmpty()) {
                title = raw.substring(0, 1).toUpperCase(Locale.ROOT) + raw.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        return new Board(location, under, date, time, timeRgb, rows, title);
    }

    /** A line in its own colours; on glass the theme's bluish whites and greys turn neutral. */
    private static FormattedCharSequence line(FormattedCharSequence text, StyledText.Look look, Theme theme, Style style) {
        FormattedCharSequence line = StyledText.restyle(StyledText.stripLeading(text), look);
        if (!style.lit()) {
            return line;
        }
        int bright = theme.color(ThemeTokens.TEXT) & 0xFFFFFF;
        int quiet = theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF;
        int muted = theme.color(ThemeTokens.TEXT_MUTED) & 0xFFFFFF;
        return recolored(line, c -> c == bright ? GLASS_TEXT : c == quiet || c == muted ? GLASS_QUIET : c);
    }

    /** The server's colour of the character at {@code index}, or -1 where it is white or has none. */
    private static int color(FormattedCharSequence text, int index) {
        net.minecraft.network.chat.TextColor color =
                StyledText.firstStyle(StyledText.slice(text, Math.max(0, index), Integer.MAX_VALUE)).getColor();
        return color == null || color.getValue() == 0xFFFFFF ? -1 : VanillaStyle.color(color.getValue(), ServerColors.Where.HUD);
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
         * Overhaul's own (round 8): neutral frosted glass over the blurred world, square, with a
         * bright rim and a stepped diagonal reflection; the time stacked over the date beside the
         * location, and outlined, top-lit text.
         */
        GLASS,
        /**
         * Overhaul's own since round 10 (Marc and Lucas's pick): only a thin double frame around the
         * world, glass's outlined text, and the header stacked, so it is narrow and tall.
         */
        FRAME,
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
                case "frame" -> FRAME;
                case "compact" -> COMPACT;
                case "minimal" -> MINIMAL;
                case "strip" -> STRIP;
                case "pixel" -> PIXEL;
                default -> lite ? PIXEL : FRAME;
            };
        }

        boolean rightAligned() {
            return this == FADE || this == STRIP;
        }

        boolean gameFont() {
            return this == PIXEL;
        }

        /** Straight over the world: outlined, top-lit, neutral text. */
        boolean lit() {
            return this == GLASS || this == FRAME;
        }

        float scale() {
            return this == COMPACT ? 0.8f : 1f;
        }

        TextShadow shadow() {
            return switch (this) {
                case CARD, GLASS, FRAME, COMPACT, STRIP -> TextShadow.NONE;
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
            if (style.lit() && UiFonts.smooth()) {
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
            int dark = Colors.withAlpha(0xFF000000 | GLASS_INK, Math.round(alpha * 0.75f));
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
            FormattedCharSequence dark = recolored(text, c -> GLASS_INK);
            for (float[] step : RING) {
                shifted(dark, x + step[0] * px, y + step[1] * px, 0xBF000000 | GLASS_INK);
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
            if (style.lit() && UiFonts.smooth()) {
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

    /** Glass's own colours: no hue, so the world behind gives it its colour (round 8). */
    private static final int GLASS_TEXT = 0xFFFFFFFF;
    private static final int GLASS_QUIET = 0xFFD2D6DA;
    private static final int GLASS_INK = 0x0C0E10;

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
     * Lays out the header (the location, the time, the SkyBlock date) and the
     * rows, then draws them in the chosen style.
     */
    private static void draw(GuiGraphicsExtractor graphics, Board board, Theme theme, boolean lite, Style style) {
        boolean stacked = style == Style.GLASS && board.time() != null && board.date() != null;
        List<Row> rows = board.rows();
        if (board.under() != null && !stacked) {
            rows = new ArrayList<>(rows);
            rows.addFirst(Row.text(board.under(), null, false));
        }
        String heading = board.location() != null ? board.location() : board.title();
        if (rows.isEmpty() && heading == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        Pen pen = new Pen(graphics, painter, font, style);
        boolean right = style.rightAligned();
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
        boolean rule = style == Style.CARD || style.lit() || style == Style.COMPACT || style == Style.PIXEL;
        float headerGap = rule ? 5 : 3; // above and below the hairline, or the space after the header

        // The header: one line (location and time) and the date under it; right-aligned styles put
        // the time and the date together on the second line. Glass (round 7, Marc: "stack the time
        // with the date to be compact") stacks the time over the date at the right of the location.
        List<String> subs = new ArrayList<>();
        String headTime = board.time();
        if (stacked) {
            headTime = null;
        } else if (style == Style.FRAME) {
            java.util.stream.Stream.of(board.time(), board.date()).filter(java.util.Objects::nonNull).forEach(subs::add);
            headTime = null;
        } else if ((right || style == Style.GLASS) && board.time() != null) {
            subs.add(board.date() == null ? board.time() : board.time() + "  ·  " + board.date());
            headTime = null;
        } else if (board.date() != null) {
            subs.add(board.date());
        }
        float stackWidth = stacked
                ? Math.max(pen.width(board.time(), TextStyle.MEDIUM), pen.width(board.date(), TextStyle.CAPTION)) : 0;
        float headerWidth = 0;
        int headerLines = 0;
        if (heading != null) {
            headerLines = stacked ? 2 : 1 + subs.size();
            float where = pen.width(heading, TextStyle.MEDIUM);
            if (stacked && board.under() != null) {
                where = Math.max(where, pen.width(board.under()));
            }
            headerWidth = where
                    + (headTime == null ? 0 : labelGap + pen.width(headTime, TextStyle.BODY))
                    + (stacked ? labelGap + 4 + stackWidth : 0);
            for (String sub : subs) {
                headerWidth = Math.max(headerWidth, pen.width(sub, TextStyle.BODY));
            }
        }
        float content = headerWidth;
        for (Row row : rows) {
            content = Math.max(content, rowWidth(pen, row, labelGap));
        }
        content = Math.max(content, style == Style.CARD ? 84 : 0);
        float headerHeight = headerLines == 0 ? 0
                : stacked ? lineHeight + STACK_GAP + 8 + (rows.isEmpty() ? 0 : 2 * headerGap + 1)
                : headerLines * lineHeight + (headerLines - 1) * rowGap
                        + (rows.isEmpty() ? 0 : rule ? 2 * headerGap + 1 : headerGap + rowGap);
        float bodyHeight = rows.isEmpty() ? 0 : rows.size() * lineHeight + (rows.size() - 1) * rowGap
                + SECTION_GAP * rows.stream().skip(1).filter(Row::gap).count();
        float width = settled((float) Math.ceil(content + 2 * padX), style);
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
            surface(graphics, painter, theme, lite, style, width, height, heading != null && !rows.isEmpty(),
                    padY + headerHeight - headerGap - 1);
            float cy = padY;
            float left = padX;
            float rightEdge = width - padX;
            if (heading != null) {
                float hw = pen.width(heading, TextStyle.MEDIUM);
                float hx = right ? rightEdge - hw : left;
                // Stacked, the location sits centred on the two lines of time and date.
                // With a second line of its own (the garden's plot) the two pair up line by line.
                float hy = stacked && board.under() == null ? cy + (lineHeight + STACK_GAP + 8 - lineHeight) / 2f : cy;
                hy = Math.round(hy);
                int headColor = style == Style.PIXEL || style.lit() ? GLASS_TEXT
                        : theme.color(ThemeTokens.ACCENT_TEXT);
                pen.text(heading, hx, hy, TextStyle.MEDIUM, headColor);
                int quiet = quiet(theme, style);
                if (stacked) {
                    if (board.under() != null) {
                        pen.text(board.under(), left, cy + lineHeight + STACK_GAP);
                    }
                    float tw = pen.width(board.time(), TextStyle.MEDIUM);
                    Matcher clock = SKYBLOCK_TIME.matcher(board.time());
                    String symbol = clock.matches() ? clock.group(2) : null;
                    pen.text(symbol == null ? board.time() : clock.group(1), rightEdge - tw, cy, TextStyle.MEDIUM,
                            GLASS_TEXT);
                    if (symbol != null) {
                        pen.text(symbol, rightEdge - pen.width(symbol, TextStyle.MEDIUM), cy, TextStyle.MEDIUM,
                                board.timeRgb() < 0 ? GLASS_TEXT : 0xFF000000 | board.timeRgb());
                    }
                    float dw = pen.width(board.date(), TextStyle.CAPTION);
                    pen.text(board.date(), rightEdge - dw, cy + lineHeight + STACK_GAP, TextStyle.CAPTION, quiet);
                    cy += STACK_GAP + 8; // the date line under the time: 8 high, after a 1 px gap
                }
                if (headTime != null) {
                    float tw = pen.width(headTime, TextStyle.BODY);
                    pen.text(headTime, rightEdge - tw, cy, TextStyle.BODY, quiet);
                }
                for (String sub : subs) {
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
                        } else if (style.lit()) {
                            // A dark line over a lit one: a groove cut into the glass.
                            float span = width - 2 * padX;
                            painter.fillRect(left, cy, span, 1, 0, 0x70000000 | GLASS_INK);
                            painter.fillRect(left, cy + 1, span, 1, 0, 0x30FFFFFF);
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
            boolean first = true;
            for (Row row : rows) {
                cy += row.gap() && !first ? SECTION_GAP : 0;
                first = false;
                drawRow(pen, theme, row, left, rightEdge, cy, right);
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
            case GLASS, FRAME -> GLASS_QUIET;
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
    private static void surface(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, boolean lite,
            Style style, float width, float height, boolean header, float headerBand) {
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
            case GLASS -> glass(graphics, painter, width, height);
            case FRAME -> {
                painter.fillRect(0, 0, width, height, 0, 0x2C000000 | GLASS_INK);
                painter.strokeRect(-1, -1, width + 2, height + 2, 1, 0, 0xA0000000 | GLASS_INK);
                painter.strokeRect(0, 0, width, height, 1, 0, 0x80FFFFFF);
                painter.strokeRect(1, 1, width - 2, height - 2, 1, 0, 0x50000000 | GLASS_INK);
            }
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

    /** The air before a row the server set apart with a blank line. */
    private static final float SECTION_GAP = 3;

    /** The gap between the stacked time and date. */
    private static final float STACK_GAP = 1;

    /** How dark the Fade style gets at the screen edge. */
    private static final int FADE_ALPHA = 0xA8;

    /**
     * Glass (round 8, Marc: "a little too blue and purple, want it to look more like glass"): the
     * blurred world behind a neutral smoke tint, square corners, a dark outline, a one-pixel rim
     * that catches the light at the top left, and two diagonal reflections stepped pixel by pixel
     * like the game's own glass. Where the blur is unavailable the tint is denser instead.
     */
    private static void glass(GuiGraphicsExtractor graphics, MinecraftPainter painter, float width, float height) {
        painter.shadow(0, 0, width, height, 0, 6, 2, 0x50000000);
        painter.strokeRect(-1, -1, width + 2, height + 2, 1, 0, 0xB0000000 | GLASS_INK);
        if (FrostedGlass.draw(graphics, 0, 0, Math.round(width), Math.round(height))) {
            painter.fillGradient(0, 0, width, height, 0, 0x6C000000 | GLASS_INK, 0x80000000 | GLASS_INK, 0.5f,
                    0x90000000 | GLASS_INK);
            // A breath of white, so the pane still shows in a dark cave.
            painter.fillGradient(0, 0, width, height, 0, 0x1EFFFFFF, 0x12FFFFFF, 0.5f, 0x0CFFFFFF);
        } else {
            painter.fillGradient(0, 0, width, height, 0, 0xA0202326, 0xB0181A1D, 0.5f, 0xC0121416);
        }
        painter.pushClip(0, 0, width, height);
        reflection(painter, height, width * 0.30f, 22, 0x1E);
        reflection(painter, height, width * 0.30f + 27, 5, 0x18);
        painter.popClip();
        // The rim: light from the top left, so the top and left catch it and the others barely do.
        painter.fillRect(0, 0, width, 1, 0, 0x8CFFFFFF);
        painter.fillGradient(0, 1, 1, height - 2, 0, 0x70FFFFFF, 0x48FFFFFF, 0.5f, 0x28FFFFFF);
        painter.fillRect(width - 1, 1, 1, height - 2, 0, 0x24FFFFFF);
        painter.fillRect(0, height - 1, width, 1, 0, 0x30FFFFFF);
    }

    /** A diagonal band of light, one GUI pixel further left on each row and fading toward the foot. */
    private static void reflection(MinecraftPainter painter, float height, float left, float band, int alpha) {
        for (int row = 1; row < height - 1; row++) {
            int a = Math.round(alpha * (1 - 0.75f * row / height));
            painter.fillRect(left + height * 0.5f - row, row, band, 1, 0, a << 24 | 0xFFFFFF);
        }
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

    /** Each word's value and when it last changed, so a new number can rise into place (round 10). */
    private static final java.util.Map<String, Changed> CHANGED = new java.util.HashMap<>();
    private static final double RISE_MS = 260;
    private static Mover boardWidth;
    private static Style boardStyle;

    private record Changed(String value, double at) {
    }

    private static boolean still() {
        return VanillaStyle.host() == null || VanillaStyle.host().clock().reducedMotion();
    }

    /** How far a value has risen into its place, 0 to 1; 1 for one that did not just change. */
    private static float risen(String label, String value) {
        if (still()) {
            return 1;
        }
        double now = VanillaStyle.host().clock().now();
        Changed before = CHANGED.get(label);
        if (before == null || !before.value().equals(value)) {
            before = new Changed(value, before == null ? now - RISE_MS : now);
            CHANGED.put(label, before);
        }
        float t = Math.clamp((float) ((now - before.at()) / RISE_MS), 0f, 1f);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** The board's width on its way to {@code want}: it stretches and shrinks with what it says. */
    private static float settled(float want, Style style) {
        if (still() || boardWidth == null || boardStyle != style) {
            boardStyle = style;
            boardWidth = still() ? null : new Mover(VanillaStyle.host().clock(), want);
            return want;
        }
        boardWidth.to(want, 200, 0);
        return Math.round(boardWidth.value());
    }

    private static float rowWidth(Pen pen, Row row, float labelGap) {
        if (row.text() != null) {
            return pen.width(row.text()) + (row.score() == null ? 0 : labelGap + pen.width(row.score(), TextStyle.MEDIUM));
        }
        return pen.width(row.label(), TextStyle.BODY)
                + (row.value() == null ? 0 : labelGap + pen.width(row.value(), TextStyle.MEDIUM));
    }

    /** One row: a word and its value, a heading word, or the line's own text. */
    private static void drawRow(Pen pen, Theme theme, Row row, float left, float right, float cy, boolean alignRight) {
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
        float vw = row.value() == null ? 0 : pen.width(row.value(), TextStyle.MEDIUM);
        float lw = pen.width(row.label(), TextStyle.BODY);
        float lx = alignRight ? right - vw - (row.value() == null ? 0 : 8) - lw : left;
        pen.text(row.label(), lx, cy, TextStyle.BODY, quiet(theme, pen.style()));
        if (row.value() != null) {
            int color = row.valueRgb() >= 0 ? 0xFF000000 | row.valueRgb()
                    : pen.style() == Style.PIXEL || pen.style().lit() ? GLASS_TEXT : theme.color(ThemeTokens.TEXT);
            float risen = risen(row.label(), row.value());
            pen.text(row.value(), right - vw, cy + (1 - risen) * 7, TextStyle.MEDIUM,
                    Colors.withAlpha(color, Math.round(255 * Math.max(0.1f, risen))));
        }
    }
}
