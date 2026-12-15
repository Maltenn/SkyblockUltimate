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
 * vanilla; rows that parse ({@code Purse: 1,234}, the {@code ⏣} location) become label and value
 * rows with the labels in {@code hud_label} and every value in {@code text}; other rows keep their
 * text and colours (through the table). The title, the website line, the date and lobby id line,
 * blank spacer lines and the red score numbers are left out by default, and the SkyBlock date and
 * time lines while our clock card is on the HUD.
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

    private SidebarStyle() {
    }

    private record Row(String label, String value, FormattedCharSequence text, String score) {
        Row(String label, String value, FormattedCharSequence text) {
            this(label, value, text, null);
        }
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
            draw(graphics, objective, VanillaStyle.theme());
            VanillaStyle.drawn(VanillaStyle.Area.SCOREBOARD);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.SCOREBOARD, e);
            return false;
        }
    }

    private static void draw(GuiGraphicsExtractor graphics, Objective objective, Theme theme) {
        Scoreboard scoreboard = objective.getScoreboard();
        boolean server = VanillaStyle.setting(VanillaStyle.SCOREBOARD_SERVER);
        boolean clock = clockShown();
        boolean smooth = UiFonts.smooth();
        StyledText.Look look = new StyledText.Look(ServerColors.Where.HUD, smooth ? TextStyle.BODY : null,
                theme.color(ThemeTokens.TEXT) & 0xFFFFFF);
        List<Row> rows = new ArrayList<>();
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
            if (clock && (SKYBLOCK_DATE.matcher(stripped).matches() || SKYBLOCK_TIME.matcher(stripped).matches())) {
                continue; // our clock card shows the SkyBlock date and time
            }
            if (stripped.startsWith("⏣") || stripped.startsWith("ф")) {
                rows.add(new Row("Location", stripped.substring(1).strip(), null));
                continue;
            }
            Matcher labelled = LABELLED.matcher(plain);
            if (labelled.matches()) {
                rows.add(new Row(labelled.group(1).strip(), labelled.group(2), null));
                continue;
            }
            String score = lineNumbers ? null : entry.formatValue(entry.numberFormatOverride() == null ? format
                    : entry.numberFormatOverride()).getString().strip();
            rows.add(new Row(null, null, StyledText.restyle(StyledText.stripLeading(text), look),
                    score == null || score.isEmpty() ? null : score));
        }
        String title = null;
        if (VanillaStyle.setting(VanillaStyle.SCOREBOARD_TITLE)) {
            String raw = StyledText.plain(objective.getDisplayName().getVisualOrderText()).strip();
            if (!raw.isEmpty()) {
                title = raw.substring(0, 1).toUpperCase(Locale.ROOT) + raw.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        if (rows.isEmpty() && title == null) {
            return;
        }

        Font font = Minecraft.getInstance().font;
        float padX = theme.number(ThemeTokens.HUD_PADDING, 6);
        float padY = theme.number(ThemeTokens.HUD_PADDING_V, 4);
        float labelGap = theme.number(ThemeTokens.HUD_LABEL_GAP, 8);
        float rowGap = theme.number(ThemeTokens.HUD_ROW_GAP, 3);
        float lineHeight = 9;
        float labelColumn = 0;
        float valueColumn = 0;
        float textWidth = title == null ? 0 : MEASURE.width(title, TextStyle.BODY);
        for (Row row : rows) {
            if (row.text() != null) {
                textWidth = Math.max(textWidth, font.width(row.text())
                        + (row.score() == null ? 0 : labelGap + MEASURE.width(row.score(), TextStyle.MEDIUM)));
            } else {
                labelColumn = Math.max(labelColumn, MEASURE.width(row.label(), TextStyle.BODY));
                valueColumn = Math.max(valueColumn, MEASURE.width(row.value(), TextStyle.MEDIUM));
            }
        }
        float content = Math.max(textWidth, labelColumn > 0 ? labelColumn + labelGap + valueColumn : 0);
        int count = rows.size() + (title == null ? 0 : 1);
        float width = (float) Math.ceil(content + 2 * padX);
        float height = (float) Math.ceil(2 * padY + count * lineHeight + (count - 1) * rowGap);
        float margin = theme.number(ThemeTokens.HUD_MARGIN, 4);
        float x = graphics.guiWidth() - margin - width;
        float bottom = graphics.guiHeight() / 2f + height / 3f;
        float y = Math.round(bottom - height);

        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            float radius = theme.number(ThemeTokens.RADIUS_HUD, 4);
            Surfaces.fill(painter, theme, Surfaces.Kind.HUD, x, y, width, height, radius,
                    theme.color(ThemeTokens.HUD_BACKGROUND));
            Surfaces.hudEdge(painter, theme, x, y, width, height, radius, theme.color(ThemeTokens.HUD_BORDER));
            float cy = y + padY;
            float left = x + padX;
            float right = x + width - padX;
            if (title != null) {
                painter.text(title, left, cy, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
                cy += lineHeight + rowGap;
            }
            for (Row row : rows) {
                if (row.text() != null) {
                    graphics.text(font, row.text(), Math.round(left), Math.round(cy), -1, false);
                    if (row.score() != null) {
                        float sw = MEASURE.width(row.score(), TextStyle.MEDIUM);
                        painter.text(row.score(), right - sw, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_SECONDARY),
                                TextShadow.NONE);
                    }
                } else {
                    painter.text(row.label(), left, cy, TextStyle.BODY, theme.color(ThemeTokens.HUD_LABEL), TextShadow.NONE);
                    float vw = MEASURE.width(row.value(), TextStyle.MEDIUM);
                    painter.text(row.value(), right - vw, cy, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT),
                            TextShadow.NONE);
                }
                cy += lineHeight + rowGap;
            }
        } finally {
            painter.end();
        }
    }
}
