package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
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
 * <p>Two recipes (round 5, Marc: "clean up a lot, far fancier"):
 * <ul>
 *   <li><b>Overhaul</b>: a header with the location (a map symbol) and the time on the right, a
 *   hairline, then symbols instead of words: the purse in gold after a coin, Bits in aqua after a
 *   diamond, the objective after a target; other {@code Label: value} rows as label and value, the
 *   rest as restyled text. Lit card with its shadow.</li>
 *   <li><b>Lite</b> (theme {@code lite}): the same header and hairline on the flat Lite card
 *   (no shadow, wash or highlight), words instead of symbols: {@code Purse} and {@code Bits} as
 *   label and value rows with the values in gold and aqua, the objective under its label.</li>
 * </ul>
 * Classic (the vanilla theme) never reaches this class: the game draws its scoreboard.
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
            draw(graphics, read(objective, theme, !lite), theme, lite);
            VanillaStyle.drawn(VanillaStyle.Area.SCOREBOARD);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.SCOREBOARD, e);
            return false;
        }
    }

    /** Reads the lines; {@code symbols} turns purse, Bits and the objective into the Overhaul's symbols. */
    private static Board read(Objective objective, Theme theme, boolean symbols) {
        Scoreboard scoreboard = objective.getScoreboard();
        boolean server = VanillaStyle.setting(VanillaStyle.SCOREBOARD_SERVER);
        boolean clock = clockShown();
        boolean smooth = UiFonts.smooth();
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
                if (!symbols) {
                    rows.add(Row.labelled("Objective", "")); // Lite: the word as a quiet label
                }
                continue;
            }
            if (objectiveNext) {
                objectiveNext = false;
                // The objective keeps the server's colours, after its symbol in Overhaul.
                rows.add(new Row(symbols ? OBJECTIVE_ICON : null, null, null, -1,
                        StyledText.restyle(StyledText.stripLeading(text), look), null));
                continue;
            }
            Matcher labelled = LABELLED.matcher(plain);
            if (labelled.matches()) {
                String label = labelled.group(1).strip();
                String value = labelled.group(2).strip();
                if (label.equals("Purse") || label.equals("Piggy")) {
                    int gold = VanillaStyle.color(GOLD, ServerColors.Where.HUD);
                    rows.addFirst(symbols ? Row.symbol(PURSE_ICON, value, gold) : new Row(null, label, value, gold, null, null));
                } else if (label.equals("Bits")) {
                    int aqua = VanillaStyle.color(AQUA, ServerColors.Where.HUD);
                    boolean afterPurse = !rows.isEmpty() && (PURSE_ICON.equals(rows.getFirst().icon())
                            || "Purse".equals(rows.getFirst().label()) || "Piggy".equals(rows.getFirst().label()));
                    rows.add(afterPurse ? 1 : 0, symbols ? Row.symbol(BITS_ICON, value, aqua)
                            : new Row(null, label, value, aqua, null, null));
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
     * A header (location, after a map symbol in Overhaul, the time on the right, the SkyBlock date
     * under it in the quiet colour), a hairline, then the rows. Overhaul: lit card, its shadow, the
     * signature highlight and an accent wash behind the header. Lite: the flat card alone.
     */
    private static void draw(GuiGraphicsExtractor graphics, Board board, Theme theme, boolean lite) {
        List<Row> rows = board.rows();
        String heading = board.location() != null ? board.location() : board.title();
        if (rows.isEmpty() && heading == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float padX = theme.number(ThemeTokens.HUD_PADDING, 6) + 1;
        float padY = theme.number(ThemeTokens.HUD_PADDING_V, 4) + 1;
        float labelGap = theme.number(ThemeTokens.HUD_LABEL_GAP, 8);
        float rowGap = theme.number(ThemeTokens.HUD_ROW_GAP, 3);
        float lineHeight = 9;
        float headerGap = 5; // above and below the hairline

        float headerWidth = 0;
        int headerLines = 0;
        if (heading != null) {
            headerLines = 1;
            headerWidth = (board.location() != null && !lite ? ICON + ICON_GAP : 0) + MEASURE.width(heading, TextStyle.MEDIUM)
                    + (board.time() == null ? 0 : labelGap + MEASURE.width(board.time(), TextStyle.BODY));
            if (board.date() != null) {
                headerLines = 2;
                headerWidth = Math.max(headerWidth, MEASURE.width(board.date(), TextStyle.BODY));
            }
        }
        float content = headerWidth;
        for (Row row : rows) {
            float w;
            if (row.icon() != null && row.text() != null) {
                w = ICON + ICON_GAP + font.width(row.text());
            } else if (row.text() != null) {
                w = font.width(row.text()) + (row.score() == null ? 0 : labelGap + MEASURE.width(row.score(), TextStyle.MEDIUM));
            } else if (row.icon() != null) {
                w = ICON + ICON_GAP + MEASURE.width(row.value(), TextStyle.MEDIUM);
            } else {
                w = MEASURE.width(row.label(), TextStyle.BODY) + labelGap + MEASURE.width(row.value(), TextStyle.MEDIUM);
            }
            content = Math.max(content, w);
        }
        content = Math.max(content, 84);
        float headerHeight = headerLines == 0 ? 0
                : headerLines * lineHeight + (headerLines - 1) * rowGap + (rows.isEmpty() ? 0 : 2 * headerGap + 1);
        float bodyHeight = rows.isEmpty() ? 0 : rows.size() * lineHeight + (rows.size() - 1) * rowGap;
        float width = (float) Math.ceil(content + 2 * padX);
        float height = (float) Math.ceil(2 * padY + headerHeight + bodyHeight);
        float margin = theme.number(ThemeTokens.HUD_MARGIN, 4);
        float x = graphics.guiWidth() - margin - width;
        float bottom = graphics.guiHeight() / 2f + height / 3f;
        float y = Math.round(bottom - height);

        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            float radius = theme.number(ThemeTokens.RADIUS_HUD, 4);
            if (!lite) {
                Surfaces.floatShadow(painter, theme, x, y, width, height, radius);
            }
            Surfaces.fill(painter, theme, Surfaces.Kind.HUD, x, y, width, height, radius,
                    theme.color(ThemeTokens.HUD_BACKGROUND));
            Surfaces.hudEdge(painter, theme, x, y, width, height, radius, theme.color(ThemeTokens.HUD_BORDER));
            if (!lite) {
                Surfaces.signatureHighlight(painter, theme, x, y, width, radius);
            }
            if (!lite && heading != null && !rows.isEmpty()) {
                // A soft accent wash behind the header, fading out before the hairline.
                int wash = theme.color(ThemeTokens.ACCENT_SOFT);
                int clear = wash & 0x00FFFFFF;
                float band = padY + headerHeight - headerGap - 1;
                painter.fillGradient(x + 1, y + 1, width - 2, band, Math.max(0, radius - 1), wash,
                        io.github.maltenn.skyblockultimate.core.ui.Colors.mix(wash, clear, 0.5f), 0.6f, clear);
            }
            float cy = y + padY;
            float left = x + padX;
            float right = x + width - padX;
            if (heading != null) {
                float tx = left;
                if (board.location() != null && !lite) {
                    painter.item(LOCATION_ICON, left, cy, ICON);
                    tx += ICON + ICON_GAP;
                }
                painter.text(heading, tx, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
                if (board.time() != null) {
                    float tw = MEASURE.width(board.time(), TextStyle.BODY);
                    painter.text(board.time(), right - tw, cy, TextStyle.BODY, theme.color(ThemeTokens.HUD_LABEL),
                            TextShadow.NONE);
                }
                if (board.date() != null) {
                    cy += lineHeight + rowGap;
                    painter.text(board.date(), left, cy, TextStyle.BODY, theme.color(ThemeTokens.HUD_LABEL), TextShadow.NONE);
                }
                cy += lineHeight;
                if (!rows.isEmpty()) {
                    cy += headerGap;
                    Surfaces.line(painter, theme, x, cy, width, 0, theme.color(ThemeTokens.HUD_BORDER));
                    cy += 1 + headerGap;
                }
            }
            for (Row row : rows) {
                if (row.icon() != null && row.text() != null) {
                    painter.item(row.icon(), left, cy, ICON);
                    int tx = Math.round(left + ICON + ICON_GAP);
                    UiFonts.edge(graphics, font, row.text(), tx, Math.round(cy));
                    graphics.text(font, row.text(), tx, Math.round(cy), -1, false);
                } else if (row.icon() != null) {
                    painter.item(row.icon(), left, cy, ICON);
                    painter.text(row.value(), left + ICON + ICON_GAP, cy, TextStyle.MEDIUM, 0xFF000000 | row.valueRgb(),
                            TextShadow.NONE);
                } else {
                    drawRow(graphics, painter, font, theme, row, left, right, cy);
                }
                cy += lineHeight + rowGap;
            }
        } finally {
            painter.end();
        }
    }

    /** A labelled row (label left, value right) or a text row (its own text, a score on the right). */
    private static void drawRow(GuiGraphicsExtractor graphics, MinecraftPainter painter, Font font, Theme theme, Row row,
            float left, float right, float cy) {
        if (row.text() != null) {
            UiFonts.edge(graphics, font, row.text(), Math.round(left), Math.round(cy));
            graphics.text(font, row.text(), Math.round(left), Math.round(cy), -1, false);
            if (row.score() != null) {
                float sw = MEASURE.width(row.score(), TextStyle.MEDIUM);
                painter.text(row.score(), right - sw, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY),
                        TextShadow.NONE);
            }
            return;
        }
        String label = row.label() != null ? row.label() : "";
        painter.text(label, left, cy, TextStyle.BODY, theme.color(ThemeTokens.HUD_LABEL), TextShadow.NONE);
        float vw = MEASURE.width(row.value(), TextStyle.MEDIUM);
        int color = row.valueRgb() >= 0 ? 0xFF000000 | row.valueRgb() : theme.color(ThemeTokens.TEXT);
        painter.text(row.value(), right - vw, cy, TextStyle.MEDIUM, color, TextShadow.NONE);
    }
}
