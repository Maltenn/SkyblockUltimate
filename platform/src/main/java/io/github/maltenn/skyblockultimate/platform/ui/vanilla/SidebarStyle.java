package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Mover;
import io.github.maltenn.skyblockultimate.core.ui.SizePainter;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.board.Board;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardCards;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.board.IslandLook;
import io.github.maltenn.skyblockultimate.domain.sidebar.SidebarPatterns;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * The scoreboard as a HUD card (design-language.md 9.9): on the right edge, vertically centred as
 * vanilla. The website line, the date and lobby id line, blank spacer lines and the red score numbers
 * are left out by default, and the SkyBlock date and time lines while our clock card is on the HUD.
 *
 * <p>The lines are read once a game tick into a {@link Board}, not every frame, and drawn in one of the {@link BoardLook}s
 * (rounds 12 and 13, Marc's picks; Receipt is the default in every look).
 */
public final class SidebarStyle {
    private static final Id COST = Id.of("drawing.scoreboard");
    private static final Comparator<PlayerScoreEntry> ORDER = Comparator.comparing(PlayerScoreEntry::value)
            .reversed()
            .thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER);
    private static final Pattern LABELLED = Pattern.compile("^\\s*([^:]{1,24}):\\s+(.+?)\\s*$");
    /** The room of a dungeon or a Mineshaft can stand behind the lobby id. */
    private static final Pattern DATE_LINE = Pattern.compile("^\\s*(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+\\S+(?:\\s+[\\w,-]+)?\\s*$");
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

    /** The HUD's own margin, so the board and the cards over and under it end at one line. */
    public static final float MARGIN = 8;
    private static final float NEWS_GAP = 4;
    private static final long LIFT_NANOS = 4_000_000_000L;
    private static final Id NEWS = Id.of("sbu.alert.toast");
    /** Where the board stands or is moving to, in GUI pixels: cards set against it follow it once, not every frame. */
    private static Rect placed;
    /** How far of {@link #placed} is the step down under news. */
    private static float slid;
    private static Mover down;

    /** A game tick: the server's lines cannot change more often. */
    private static final long READ_NANOS = 50_000_000L;
    /** So long lines may stand unread while no packet touched them, in case a mod changed one by itself. */
    private static final long STILL_NANOS = 250_000_000L;

    /** All that {@link #read} looks at besides the lines. */
    private record Basis(int changes, boolean server, boolean clock, boolean icons, boolean symbols, boolean title, boolean remap, int theme,
            IslandLook island) {
    }

    /** Hidden names and the player's replacements follow their own rules, so with them every tick reads as before. */
    private static boolean masked() {
        return DisplayMaskHook.enabled() || TextRewriteHook.enabled(Place.SIDEBAR);
    }

    private static Basis basis;
    private static long readLines;

    private static Board last;
    private static Objective readFrom;
    private static BoardLook readFor;
    private static long readAt;
    private static Laid laid;
    /** Whether a value drawn last was still rising into its place, so the next frame draws it anew. */
    private static boolean rising;

    /** The player's board laid out, kept while nothing about it changes. */
    private record Laid(Board board, BoardLook look, Theme theme, boolean crisp, int scale, float want, float width,
            boolean goesOn, BoardLook.Drawn drawn) {
        boolean fits(Board board, BoardLook look, Theme theme, boolean crisp, int scale) {
            return this.board == board && this.look == look && this.theme == theme && this.crisp == crisp
                    && this.scale == scale;
        }
    }

    private SidebarStyle() {
    }

    /** What the card last said, for the game test: the place, the time and date, then each row. */
    public static String report() {
        if (last == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        java.util.stream.Stream.of(last.place(), last.when()).filter(java.util.Objects::nonNull).forEach(parts::add);
        for (Board.Row row : last.rows()) {
            parts.add(switch (row) {
                case Board.Value v -> v.label() + ": " + v.value();
                case Board.Heading h -> h.arrow() == null ? h.word() : h.word() + ": " + h.arrow();
                case Board.Line l -> l.text();
            });
        }
        return String.join(" | ", parts);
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
        Id before = CostMeter.enter(COST);
        try {
            return drawMeasured(graphics, objective);
        } finally {
            CostMeter.leave(before);
        }
    }

    private static boolean drawMeasured(GuiGraphicsExtractor graphics, Objective objective) {
        if (!VanillaStyle.on(VanillaStyle.Area.SCOREBOARD)) {
            return false;
        }
        try {
            BoardLook look = BoardLook.of(VanillaStyle.choice(VanillaStyle.SCOREBOARD_STYLE));
            long now = System.nanoTime();
            if (servers(objective, now)) {
                last = null; // nothing of ours stands there, and it is read anew when it is ours again
                placed = null;
                return false;
            }
            if (last == null || readFrom != objective || readFor != look || now - readAt >= READ_NANOS) {
                var next = new Basis(masked() ? -1 : CaptureHooks.sidebarChanges(), VanillaStyle.setting(VanillaStyle.SCOREBOARD_SERVER),
                        clockShown(), VanillaStyle.setting(VanillaStyle.SCOREBOARD_ICONS),
                        VanillaStyle.setting(VanillaStyle.SYMBOLS_ONLY), VanillaStyle.setting(VanillaStyle.SCOREBOARD_TITLE), VanillaStyle.remapColors(),
                        VanillaStyle.theme().revision(), island());
                if (last == null || readFrom != objective || readFor != look || next.changes() < 0 || !next.equals(basis)
                        || now - readLines >= STILL_NANOS) {
                    Board board = read(objective, look);
                    last = board.equals(last) ? last : board;
                    basis = next;
                    readLines = now;
                }
                readFrom = objective;
                readFor = look;
                readAt = now;
            }
            if (last.rows().isEmpty() && last.place() == null && last.title() == null) {
                return true;
            }
            MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
            try {
                draw(painter, last, look, graphics.guiWidth() - MARGIN, graphics.guiHeight(), true);
            } finally {
                painter.end();
            }
            VanillaStyle.drawn(VanillaStyle.Area.SCOREBOARD);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.SCOREBOARD, e);
            return false;
        }
    }

    private static Objective askedFor;
    private static long askedAt;
    private static boolean servers;

    /** Whether the title or a line is a picture of the server's own HUD ({@link ServerArt}); asked once a game tick. */
    private static boolean servers(Objective objective, long now) {
        if (StatBars.onSkyblock()) {
            askedFor = null;
            return false;
        }
        if (askedFor != objective || now - askedAt >= READ_NANOS) {
            askedFor = objective;
            askedAt = now;
            Scoreboard scoreboard = objective.getScoreboard();
            servers = ServerArt.in(objective.getDisplayName().getVisualOrderText())
                    || scoreboard.listPlayerScores(objective).stream().filter(entry -> !entry.isHidden())
                    .anyMatch(entry -> ServerArt.in(PlayerTeam.formatNameForTeam(scoreboard.getPlayersTeam(entry.owner()),
                            entry.ownerName()).getVisualOrderText()));
        }
        return servers;
    }

    /**
     * Draws a board with its right edge at {@code right}, a third below the middle of {@code height} as
     * the game places it.
     *
     * @param live whether this is the player's own scoreboard, whose width and values move
     */
    static void draw(MinecraftPainter painter, Board board, BoardLook look, float right, float height, boolean live) {
        boolean gameFont = !UiFonts.smooth();
        // Hypixel's own scoreboard is only itself in the game's font.
        boolean hypixel = look == BoardLook.HYPIXEL;
        if (hypixel) {
            UiFonts.setGameFont(true);
        }
        try {
            Theme theme = VanillaStyle.theme();
            BoardLook.Pen pen = new BoardLook.Pen(MEASURE, theme, !UiFonts.smooth(), TextShadow.NONE,
                    (theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24) / 255f, live ? SidebarStyle::risen : BoardLook.Rise.STILL,
                    live && VanillaStyle.host() != null && VanillaStyle.host().runtime().boardGoesOn());
            BoardLook.Drawn drawn = live ? laid(board, look, pen) : look.draw(board, pen, look.width(board, pen));
            float tall = live ? settledHeight(drawn.height()) : drawn.height();
            float top = Math.max(MARGIN, Math.round(height / 2f - tall * 2 / 3f));
            if (live) {
                float x = Math.round(right - laid.want());
                float up = lift(top, drawn.height());
                float under = underNews(top - up, drawn.height(), height) - up;
                slid = under;
                float stands = top + under;
                if (placed == null || placed.x() != x || placed.y() != stands || placed.height() != drawn.height()
                        || placed.right() != right + MARGIN) {
                    placed = new Rect(x, stands, right + MARGIN - x, drawn.height());
                }
                top += moved(under);
            }
            // It comes in from its edge of the screen when it was not there, and unrolls when it gains a line.
            float there = live && !still() ? ARRIVAL.time(VanillaStyle.host().clock(), Motion.PAGE_MS) : 1;
            painter.withEdge(VanillaStyle.edge());
            MotionStyle style = there >= 1 ? MotionStyle.SLIDE : VanillaStyle.host().clock().style();
            float way = style.way(there);
            painter.pushTransform(Math.round(right - drawn.width()) + Motion.px(style.cardX(1 - way, 1), !UiFonts.smooth()),
                    top + Motion.px(style.cardY(1 - way, 1, false), !UiFonts.smooth()), 1);
            if (style == MotionStyle.PAGE) {
                ENTRANCE.uncover(painter, way, 1, new Rect(0, 0, drawn.width(), drawn.height()), 2, !UiFonts.smooth());
            }
            if (tall == drawn.height()) {
                drawn.list().replay(painter);
            } else {
                drawn.list().replay(SIZER.begin(painter, drawn.width(), drawn.height(), drawn.width(), tall));
                SIZER.end();
            }
            if (style == MotionStyle.PAGE) {
                ENTRANCE.end(painter, theme);
            }
            if (live && VanillaStyle.host() != null && !theme.id().value().contains("vanilla")) {
                VanillaStyle.host().runtime().seasonEdge(painter, drawn.width(), top);
            }
            painter.popTransform();
        } finally {
            if (hypixel) {
                UiFonts.setGameFont(gameFont);
            }
        }
    }

    /**
     * Where the player's board stands, up to the screen's right edge so that a card set against it keeps the
     * HUD's margin; null until it was drawn on a screen this wide.
     */
    public static Rect place(int guiWidth) {
        return placed != null && placed.right() == guiWidth ? placed : null;
    }

    /**
     * How far {@link #place} is under where the board belongs: down under news, or up (less than 0) for its cards. A board the
     * player moved is moved from where it belongs.
     */
    public static float slide() {
        return placed == null ? 0 : slid;
    }

    /** How far up the board is for the cards under it, and since when less would do. */
    private static float lift;
    private static long lessSince;

    /**
     * How far up the board goes, so that the cards that belong under it fit between it and the bars. It goes at once and comes
     * back only after a while: a card that comes and goes does not move the scoreboard each time.
     */
    private static float lift(float top, float tall) {
        var host = VanillaStyle.host();
        var part = io.github.maltenn.skyblockultimate.api.hud.VanillaElement.SIDEBAR;
        float want = 0;
        if (host != null && !io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.moved(part)) {
            float size = io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.size(part);
            float middle = top + tall / 2;
            float need = (float) Math.ceil((middle + tall * size / 2 - host.runtime().boardFoot()) / size);
            float room = (middle - tall * size / 2 - MARGIN) / size;
            want = need > 0 && need <= room ? need : 0;
        }
        long now = System.nanoTime();
        if (want >= lift) {
            lessSince = now;
        }
        if (want > lift || now - lessSince > LIFT_NANOS || want == 0 && lift > top - MARGIN) {
            lift = want;
        }
        return lift;
    }

    /** How far down the board belongs while news at the top right would lie on it. */
    private static float underNews(float top, float tall, float height) {
        var host = VanillaStyle.host();
        if (host == null) {
            return 0;
        }
        Rect news = host.card(NEWS);
        if (news == null) {
            return 0;
        }
        var move = placed == null ? null : host.vanilla().move(io.github.maltenn.skyblockultimate.api.hud.VanillaElement.SIDEBAR,
                Math.round(placed.right()), Math.round(height));
        if (move != null) {
            // The player moved the board (issue #1452): it steps down only where it really stands under the news.
            Rect real = move.apply(new Rect(placed.x(), top, placed.width(), tall));
            return news.right() <= real.x() || news.x() >= real.right() ? 0
                    : Math.clamp((news.bottom() + NEWS_GAP - real.y()) / move.scale(), 0,
                            Math.max(0, (height - MARGIN - real.bottom()) / move.scale()));
        }
        return Math.clamp(news.bottom() + NEWS_GAP - top, 0, Math.max(0, height - MARGIN - tall - top));
    }

    private static float moved(float want) {
        var host = VanillaStyle.host();
        if (host == null) {
            return want;
        }
        if (down == null) {
            down = new Mover(host.clock(), 0);
        }
        down.to(want, 200, 0);
        return Math.round(down.value());
    }

    /** The width the board was laid out to fill at least. */
    private static float laidLeast;

    /** How wide the docked cards under the board are: the right side has one width. 0 without them, or once the player moved it. */
    private static float dockWidth() {
        var host = VanillaStyle.host();
        var part = io.github.maltenn.skyblockultimate.api.hud.VanillaElement.SIDEBAR;
        if (host == null || io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.moved(part)) {
            return 0;
        }
        float size = io.github.maltenn.skyblockultimate.platform.ui.VanillaMover.size(part);
        // Whole pixels of its own: the cards are as wide as the board, so a rest would make both grow without end.
        return size == 1 ? host.runtime().dockRight() : (float) Math.floor(host.runtime().dockRight() / size + 0.01f);
    }

    private static BoardLook.Drawn laid(Board board, BoardLook look, BoardLook.Pen pen) {
        int scale = UiFonts.guiScale();
        float least = dockWidth();
        boolean same = laid != null && laid.fits(board, look, pen.theme(), pen.crisp(), scale) && least == laidLeast;
        laidLeast = least;
        float want = same ? laid.want() : Math.max(least, look.width(board, pen));
        float width = settled(want, look);
        if (!same || rising || laid.width() != width || laid.goesOn() != pen.goesOn()) {
            rising = false;
            laid = new Laid(board, look, pen.theme(), pen.crisp(), scale, want, width, pen.goesOn(), look.draw(board, pen, width));
        }
        return laid.drawn();
    }

    /**
     * Reads the lines. Every number keeps the server's word for it (round 8, Marc: "it should say
     * Bits and Purse instead of Gold and Diamond then Objective for your goal").
     */
    private static Board read(Objective objective, BoardLook look) {
        Scoreboard scoreboard = objective.getScoreboard();
        boolean server = VanillaStyle.setting(VanillaStyle.SCOREBOARD_SERVER);
        boolean clock = clockShown();
        boolean raw = look == BoardLook.HYPIXEL;
        boolean icons = !raw && VanillaStyle.setting(VanillaStyle.SCOREBOARD_ICONS);
        boolean symbols = VanillaStyle.setting(VanillaStyle.SYMBOLS_ONLY);
        List<Board.Row> rows = new ArrayList<>();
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
        boolean afterLocation = false;
        boolean gap = false;
        int money = 0;
        int first = 0;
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
                rows.add(new Board.Heading(arrow < 0 ? stripped : stripped.substring(0, arrow),
                        arrow < 0 ? null : stripped.substring(arrow + 1), gap));
                gap = false;
                continue;
            }
            Matcher labelled = LABELLED.matcher(plain);
            if (labelled.matches()) {
                String label = labelled.group(1).strip();
                int rgb = color(text, labelled.start(2), raw);
                String icon = icons || symbols ? Symbols.of(label).orElse(null) : null;
                // Purse, then Bits, lead the rows wherever the server puts them.
                boolean purse = label.equals("Purse") || label.equals("Piggy");
                if (purse || label.equals("Bits")) {
                    rows.add(purse ? first : money, new Board.Value(label, labelled.group(2).strip(), rgb, icon, false,
                            symbols));
                    money++;
                } else {
                    rows.add(new Board.Value(label, labelled.group(2).strip(), rgb, icon, gap, symbols));
                    gap = false;
                }
                continue;
            }
            // The garden's plot stands straight under the location: part of where you are.
            boolean under = afterLocation;
            afterLocation = false;
            String score = lineNumbers ? null : entry.formatValue(entry.numberFormatOverride() == null ? format
                    : entry.numberFormatOverride()).getString().strip();
            Board.Line line = new Board.Line(runs(text, raw), score == null || score.isEmpty() ? null : score, gap && !under);
            rows.add(under ? 0 : rows.size(), line);
            if (under) {
                first++;
                money++;
            }
            gap = false;
        }
        String title = null;
        if (VanillaStyle.setting(VanillaStyle.SCOREBOARD_TITLE)) {
            String words = StyledText.plain(objective.getDisplayName().getVisualOrderText()).strip();
            if (!words.isEmpty()) {
                title = words.substring(0, 1).toUpperCase(Locale.ROOT) + words.substring(1).toLowerCase(Locale.ROOT);
            }
        }
        String when = time == null ? date : date == null ? time : time + "  " + date;
        IslandLook island = island();
        return new Board(title, location, icons ? island.item() : null, when, island.argb(), rows);
    }

    private static BoardCards cards;

    /** How the cards under the player's scoreboard are drawn, so that both are one piece; null while the game draws its own. */
    public static BoardCards cards() {
        if (!VanillaStyle.on(VanillaStyle.Area.SCOREBOARD)) {
            return null;
        }
        BoardLook look = BoardLook.of(VanillaStyle.choice(VanillaStyle.SCOREBOARD_STYLE));
        boolean icons = VanillaStyle.setting(VanillaStyle.SCOREBOARD_ICONS);
        int tint = last == null ? island().argb() : last.tint();
        if (cards == null || cards.look() != look || cards.icons() != icons || cards.tint() != tint) {
            cards = new BoardCards(look, tint, icons);
        }
        return cards;
    }

    private static IslandLook island() {
        var host = VanillaStyle.host();
        return IslandLook.of(host == null ? null : host.island());
    }

    /** A line's pieces in the server's colours: through our table, or exactly as sent ({@code raw}). */
    private static List<Board.Run> runs(FormattedCharSequence text, boolean raw) {
        List<Board.Run> runs = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        int[] argb = {0};
        int plain = raw ? 0xFFFFFFFF : VanillaStyle.theme().color(ThemeTokens.TEXT) | 0xFF000000;
        StyledText.stripLeading(text).accept((index, style, codepoint) -> {
            int color = style.getColor() == null ? plain : 0xFF000000 | (raw ? style.getColor().getValue()
                    : VanillaStyle.color(style.getColor().getValue(), ServerColors.Where.HUD));
            if (color != argb[0] && !run.isEmpty()) {
                runs.add(new Board.Run(run.toString(), argb[0]));
                run.setLength(0);
            }
            argb[0] = color;
            run.appendCodePoint(codepoint);
            return true;
        });
        if (!run.isEmpty()) {
            runs.add(new Board.Run(run.toString().stripTrailing(), argb[0]));
        }
        return runs;
    }

    /** The colour of the character at {@code index}, white where it has none. */
    private static int color(FormattedCharSequence text, int index, boolean raw) {
        net.minecraft.network.chat.TextColor color =
                StyledText.firstStyle(StyledText.slice(text, Math.max(0, index), Integer.MAX_VALUE)).getColor();
        return color == null ? 0xFFFFFFFF : 0xFF000000 | (raw ? color.getValue()
                : VanillaStyle.color(color.getValue(), ServerColors.Where.HUD));
    }

    /** Each word's value and when it last changed, so a new number can rise into place (round 10). */
    private static final java.util.Map<String, Changed> CHANGED = new java.util.HashMap<>();
    private static final double RISE_MS = 260;
    private static Mover boardWidth;
    private static Mover boardHeight;
    private static final Arrival ARRIVAL = new Arrival();
    private static final Entrance ENTRANCE = new Entrance();
    private static final SizePainter SIZER = new SizePainter();
    private static BoardLook boardLook;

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
        rising |= t < 1;
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** The board's width on its way to {@code want}: it stretches and shrinks with what it says. */
    private static float settled(float want, BoardLook look) {
        if (still() || boardWidth == null || boardLook != look) {
            boardLook = look;
            boardWidth = still() ? null : new Mover(VanillaStyle.host().clock(), want);
            return want;
        }
        boardWidth.to(want, 200, 0);
        return Math.round(boardWidth.value());
    }

    /** The same for its height, as lines come and go. */
    private static float settledHeight(float want) {
        if (still() || boardHeight == null || boardWidth == null) {
            boardHeight = still() ? null : new Mover(VanillaStyle.host().clock(), want);
            return want;
        }
        boardHeight.to(want, 200, 0);
        return boardHeight.moving() ? Math.round(boardHeight.value()) : want;
    }
}
