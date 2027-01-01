package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.domain.tab.TabFigures;
import io.github.maltenn.skyblockultimate.platform.ui.LevelPlate;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.platform.render.NameTagTextHook;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.platform.mixin.PlayerTabOverlayAccessor;
import io.github.maltenn.skyblockultimate.domain.tab.TabChoice;
import io.github.maltenn.skyblockultimate.domain.tab.TabSheet;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The tab list. Hypixel's usual list is sorted into two halves ({@link TabHalves}), or drawn as a strip on
 * the left ({@link TabStrip}) or as three numbers ({@link TabNumbers}), as the player chose; any other
 * structured list is one sheet (design-language.md 9.8): a {@code hud_background} sheet with
 * {@code radius_large}, centred 8 gp from the top, padded 8, with the HUD edge, highlight and grain
 * and no shadow. Hypixel's columns and grouping are kept: bold lines become Section headings in
 * {@code text_muted}, {@code Label: value} lines become rows with the value right-aligned, player
 * lines ({@code [214] Name}) get the head, the name and the level without brackets in
 * {@code text_secondary}, empty lines become 4 gp gaps. Hypixel's header and footer are hidden by
 * default. A column that holds only a heading (Hypixel repeats "Players (12)" over a second column
 * that may stay empty) is left out. When the sheet would need more room than the screen, or the
 * server shows a score in the list, the game draws its own tab list.
 */
public final class TabListStyle {
    private static final Id COST = Id.of("drawing.tab_list");
    private static final int MAX_ROWS = 20;
    private static final int PAD = 8;
    private static final int LABEL_GAP = 8;
    private static final int MARK_GAP = 4;
    static final int LINE = 11;
    /** The row height when 11 gp rows would not fit the screen (small windows, full columns). */
    static final int LINE_COMPACT = 9;
    /** The sheet is a surface the player holds a key to read: nearly opaque, so boss bars behind it never show through. */
    private static final int SHEET_ALPHA = 0xF7;
    private static final int GAP = 4;
    private static final int HEAD = 8;
    /** The numbers over the health and mana bars. */
    private static final int NUMBERS = 10;
    /** {@code [214] Name}, with whatever Hypixel puts after it (rank, emblem) kept in the name. */
    private static final Pattern PLAYER = Pattern.compile("^\\[(\\d{1,9})\\]\\s+(\\S.*?)\\s*$");
    private static final Pattern LABELLED = Pattern.compile("^\\s*([^:]{1,30}):\\s*(.+?)\\s*$");
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static TabSheet sheet;
    private static final long SHOWN_NANOS = 250_000_000L;
    /** The list is read again this often; it is on screen every frame while the key is held. */
    private static final long READ_NANOS = 50_000_000L;
    private static Read read;
    /** You and your party, by name. */
    private static Set<String> near = Set.of();
    /** Hypixel's usual list as it was sorted last (drawn or asked for), before the player's choice of sections: what the editor offers. */
    private static TabSheet.Plan seen;
    private static final Arrival ARRIVAL = new Arrival();
    private static long shownAt = System.nanoTime() - SHOWN_NANOS;

    private TabListStyle() {
    }

    /**
     * Whether the tab list is on screen, ours or the game's. Both are see-through, so the HUD cards, the
     * boss bars and the scoreboard step aside while the key is held: numbers under numbers cannot be read.
     */
    public static boolean open() {
        return System.nanoTime() - shownAt < SHOWN_NANOS && Minecraft.getInstance().options.keyPlayerList.isDown();
    }

    private static boolean drawing;
    /** The design drawn last; another one than chosen when that one had no room. */
    private static String drawnDesign = "halves";

    /** The design the list was drawn in last, for the game test. */
    public static String drawnDesign() {
        return drawnDesign;
    }

    /**
     * What our list covers now, in GUI pixels, or null while it is closed. Nothing of ours is drawn under it (labels in the
     * world, the chat, the bars): the list is see-through to the world, and text under text cannot be read.
     */
    public static Rect panel() {
        return open() ? TabHalves.panel : null;
    }

    /** Whether the list covers some of this part of the HUD now; null for a part that is not on screen. */
    public static boolean covers(Rect part) {
        Rect panel = part == null ? null : panel();
        return panel != null && panel.intersects(part);
    }

    /** {@link #covers(Rect)} for a part of the game's own HUD, where it stands now. */
    public static boolean covers(VanillaElement part) {
        var host = VanillaStyle.host();
        var window = Minecraft.getInstance().getWindow();
        return open() && host != null && covers(host.vanilla().at(window.getGuiScaledWidth(), window.getGuiScaledHeight()).get(part));
    }

    /** Whether the list covers some of the bars around the hotbar: then all of them leave, half a bar says nothing. */
    public static boolean coversBars() {
        return open() && covers(bars());
    }

    /** The hotbar, the experience bar and the health and mana over them, with their numbers, or null. */
    private static Rect bars() {
        var host = VanillaStyle.host();
        if (host == null) {
            return null;
        }
        var window = Minecraft.getInstance().getWindow();
        var places = host.vanilla().at(window.getGuiScaledWidth(), window.getGuiScaledHeight());
        Rect all = null;
        for (VanillaElement part : List.of(VanillaElement.HOTBAR, VanillaElement.EXPERIENCE_BAR, VanillaElement.HEALTH_AND_FOOD)) {
            Rect one = places.get(part);
            if (one == null) {
                continue;
            }
            if (part == VanillaElement.HEALTH_AND_FOOD) {
                one = new Rect(one.x(), one.y() - NUMBERS, one.width(), one.height() + NUMBERS);
            }
            if (all == null) {
                all = one;
            } else {
                float x = Math.min(all.x(), one.x());
                float y = Math.min(all.y(), one.y());
                all = new Rect(x, y, Math.max(all.right(), one.right()) - x, Math.max(all.bottom(), one.bottom()) - y);
            }
        }
        return all;
    }

    /** "23 of 23" for the side strip drawn last: names shown, and players the list counts. For the game test. */
    public static String names() {
        return TabStrip.drawnNames;
    }

    /** Another way for the strip's names to stand, for pictures to compare: "under", which is the design, "beside" or "flow". */
    public static void sampleNames(String way) {
        TabStrip.way = TabStrip.sample(way);
    }

    /** A place on the screen in the pixels of the list as it is drawn now. */
    private static Rect unsized(Rect r) {
        return r == null || size == 1 ? r : new Rect(r.x() / size, r.y() / size, r.width() / size, r.height() / size);
    }

    /** Whether our list is asking for the rows right now; it draws the marks behind names itself. */
    public static boolean drawing() {
        return drawing;
    }

    /** The sections of the list as it is now, also before the key was held here; see {@link #sections(List)}. */
    static TabSheet.Plan seen() {
        List<String> lines = List.of();
        try {
            Minecraft client = Minecraft.getInstance();
            if (client != null && client.player != null) {
                PlayerTabOverlay overlay = client.gui.hud.getTabList();
                lines = plain(overlay, ((PlayerTabOverlayAccessor) overlay).sbu$playerInfos());
            }
        } catch (RuntimeException | LinkageError e) {
            lines = List.of(); // the hook is missing: what was drawn last has to do
        }
        return sections(lines);
    }

    /** The sections of these lines; where they are no usual list (a dungeon, a loading server) those known last, or null. */
    static TabSheet.Plan sections(List<String> lines) {
        if (sheet != null) {
            sheet.plan(lines).ifPresent(plan -> seen = plan);
        }
        return seen;
    }

    private static List<String> plain(PlayerTabOverlay overlay, List<PlayerInfo> infos) {
        List<String> plain = new ArrayList<>(infos.size());
        for (PlayerInfo info : infos) {
            plain.add(StyledText.plain(overlay.getNameForDisplay(info).getVisualOrderText()));
        }
        return plain;
    }

    /**
     * What the two halves last said, for the game test: the player lists, the top line and the sections, then
     * the first player's line as drawn and the width of the sheet.
     */
    public static String report() {
        Read list = read;
        if (list == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        list.plan().players().forEach(group -> out.append(group.title()).append(' '));
        out.append("| ");
        list.plan().strip().forEach(block -> out.append(block.title()).append(' '));
        out.append("| ");
        list.plan().groups().forEach(group -> out.append(group.title()).append(", "));
        for (Row row : list.rows()) {
            if (row != null && row.kind() == Kind.PLAYER) {
                out.append("| ").append(row.head() == null ? "" : "head ").append(row.left())
                        .append(row.right() == null ? "" : " " + row.right());
                break;
            }
        }
        return out.append(" | width ").append((int) TabHalves.drawnWidth).toString();
    }

    /** Where the tab list's patterns live; set once the session is up. */
    public static void setCatalog(PatternCatalog catalog) {
        sheet = new TabSheet(catalog);
    }

    /** Hypixel's list as last read: sorted, with its large numbers, and each row worked out when it is first drawn. */
    private record Read(long at, TabSheet.Plan plan, List<TabFigures.Figure> figures, List<PlayerInfo> infos, Row[] rows, StyledText.Look look, int scale) {
    }

    enum Kind {
        HEADING, PLAYER, LABELLED, TEXT, GAP
    }

    /** One line. For a player: {@code rank} is the colour of the name, 0 for none, {@code near} is you or your party. */
    record Row(Kind kind, String left, String right, FormattedCharSequence text, PlayerInfo head,
            float width, NameTagText.Span mark, int rank, boolean near) {
        Row(Kind kind, String left, String right, FormattedCharSequence text, PlayerInfo head, float width) {
            this(kind, left, right, text, head, width, null, 0, false);
        }

        int height(int line) {
            return switch (kind) {
                case GAP -> GAP;
                case HEADING -> line + 2;
                default -> line;
            };
        }
    }

    /** Draws the tab list as our sheet and returns {@code true}, or {@code false} for the game to draw it. */
    public static boolean draw(GuiGraphicsExtractor graphics, PlayerTabOverlay overlay, int screenWidth,
            boolean listObjective) {
        if (servers(overlay)) {
            return false; // and the rest of the HUD stays, as with any list of the game's
        }
        shownAt = System.nanoTime();
        Id before = CostMeter.enter(COST);
        drawing = true;
        try {
            return drawMeasured(graphics, overlay, screenWidth, listObjective);
        } finally {
            drawing = false;
            CostMeter.leave(before);
        }
    }

    /** Whether the list is a picture of the server's own HUD ({@link ServerArt}). */
    private static boolean servers(PlayerTabOverlay overlay) {
        if (StatBars.onSkyblock()) {
            return false;
        }
        for (PlayerInfo info : ((PlayerTabOverlayAccessor) overlay).sbu$playerInfos()) {
            if (ServerArt.in(overlay.getNameForDisplay(info).getVisualOrderText())) {
                return true;
            }
        }
        return false;
    }

    private static boolean drawMeasured(GuiGraphicsExtractor graphics, PlayerTabOverlay overlay, int screenWidth,
            boolean listObjective) {
        if (listObjective || !VanillaStyle.on(VanillaStyle.Area.TAB_LIST)) {
            return false;
        }
        try {
            // The list comes down its last pixels as the key goes down; it is readable at once.
            float there = VanillaStyle.host() == null ? 1 : ARRIVAL.time(VanillaStyle.host().clock(), Motion.POP_MS);
            if (there >= 1) {
                return sized(graphics, overlay, screenWidth, VanillaStyle.theme());
            }
            graphics.pose().pushMatrix();
            try {
                boolean pixel = Surfaces.pixel(VanillaStyle.theme());
                MotionStyle style = VanillaStyle.host().clock().style();
                float way = style.way(there);
                boolean strip = VanillaStyle.choice(VanillaStyle.TAB_DESIGN).equals("strip");
                float far = strip ? TabStrip.SLIDE : Motion.SLIDE_MENU;
                graphics.pose().translate(Motion.px(style.x(way, far, strip ? -1 : 0), pixel),
                        Motion.px(style.y(way, Math.min(far, Motion.SLIDE_PANEL), strip ? 0 : -1), pixel));
                return sized(graphics, overlay, screenWidth, VanillaStyle.theme());
            } finally {
                graphics.pose().popMatrix();
            }
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.TAB_LIST, e);
            return false;
        }
    }

    /** The largest size the list had room in, and what for; asked again once a second. */
    private static float fits;
    private static Object fitsFor;

    /** In the player's size, or the largest under it that the screen has room for. */
    private static boolean sized(GuiGraphicsExtractor graphics, PlayerTabOverlay overlay, int screenWidth, Theme theme) {
        float wanted = Sizes.of(Sizes.TAB_LIST);
        size = 1;
        if (wanted == 1) {
            return layoutAndDraw(graphics, overlay, screenWidth, graphics.guiHeight(), theme);
        }
        var now = List.of(wanted, screenWidth, graphics.guiHeight(), System.nanoTime() / 1_000_000_000L);
        float from = now.equals(fitsFor) ? fits : wanted;
        for (float scale = from; ; scale = wanted < 1 ? 1 : Math.max(1, scale - 0.1f)) {
            graphics.pose().pushMatrix();
            try {
                graphics.pose().scale(scale);
                size = scale;
                if (layoutAndDraw(graphics, overlay, (int) (screenWidth / scale), (int) (graphics.guiHeight() / scale), theme)) {
                    Rect drawn = TabHalves.panel;
                    TabHalves.panel = new Rect(drawn.x() * scale, drawn.y() * scale, drawn.width() * scale, drawn.height() * scale);
                    fits = scale;
                    fitsFor = now;
                    return true;
                }
            } finally {
                graphics.pose().popMatrix();
            }
            if (scale == 1) {
                return false;
            }
        }
    }

    /** The size the list is being drawn in. */
    private static float size = 1;

    private static boolean layoutAndDraw(GuiGraphicsExtractor graphics, PlayerTabOverlay overlay, int screenWidth, int screenHeight,
            Theme theme) {
        PlayerTabOverlayAccessor access = (PlayerTabOverlayAccessor) overlay;
        List<PlayerInfo> infos = access.sbu$playerInfos();
        if (infos.isEmpty()) {
            return false;
        }
        Font font = Minecraft.getInstance().font;
        boolean smooth = UiFonts.smooth();
        StyledText.Look look = new StyledText.Look(ServerColors.Where.HUD, smooth ? TextStyle.BODY : null,
                theme.color(ThemeTokens.TEXT) & 0xFFFFFF);

        if (halves(graphics, overlay, screenWidth, screenHeight, theme, infos, font, look)) {
            VanillaStyle.drawn(VanillaStyle.Area.TAB_LIST);
            return true;
        }
        int slots = infos.size();
        int rows = slots;
        int cols = 1;
        while (rows > MAX_ROWS) {
            cols++;
            rows = (slots + cols - 1) / cols;
        }
        List<List<Row>> columns = new ArrayList<>();
        for (int c = 0; c < cols; c++) {
            List<Row> column = new ArrayList<>();
            for (int i = c * rows; i < Math.min(slots, (c + 1) * rows); i++) {
                PlayerInfo info = infos.get(i);
                Row row = classify(overlay.getNameForDisplay(info), info, font, look);
                if (row.kind() == Kind.GAP && (column.isEmpty() || column.getLast().kind() == Kind.GAP)) {
                    continue;
                }
                column.add(row);
            }
            while (!column.isEmpty() && column.getLast().kind() == Kind.GAP) {
                column.removeLast();
            }
            if (!column.isEmpty()) {
                columns.add(column);
            }
        }
        if (columns.isEmpty() || columns.stream().flatMap(List::stream).noneMatch(TabListStyle::structured)) {
            return false; // not Hypixel's layout (a plain server list keeps vanilla's pings and heads)
        }

        columns.removeIf(column -> column.stream().allMatch(row -> row.kind() == Kind.HEADING || row.kind() == Kind.GAP));
        if (columns.isEmpty()) {
            return false;
        }

        float[] widths = new float[columns.size()];
        float columnsWidth = 0;
        for (int c = 0; c < columns.size(); c++) {
            for (Row row : columns.get(c)) {
                widths[c] = Math.max(widths[c], row.width());
            }
            columnsWidth += widths[c];
        }
        boolean narrow = VanillaStyle.setting(VanillaStyle.TAB_NARROW);
        int columnGap = narrow ? TabListFit.GAP_NARROW : TabListFit.columnGap(columnsWidth, columns.size(), screenWidth, PAD);
        float contentWidth = columnsWidth + columnGap * (columns.size() - 1);

        // Hypixel's header and footer (ads, store links), only when the player asks for them.
        List<FormattedCharSequence> header = new ArrayList<>();
        List<FormattedCharSequence> footer = new ArrayList<>();
        if (VanillaStyle.setting(VanillaStyle.TAB_HEADER)) {
            StyledText.Look quiet = new StyledText.Look(ServerColors.Where.HUD, look.inter(),
                    theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF);
            int wrap = (int) Math.max(contentWidth, 200);
            if (access.sbu$header() != null) {
                font.split(access.sbu$header(), wrap).forEach(line -> header.add(StyledText.restyle(line, quiet)));
            }
            if (access.sbu$footer() != null) {
                font.split(access.sbu$footer(), wrap).forEach(line -> footer.add(StyledText.restyle(line, quiet)));
            }
            for (FormattedCharSequence line : header) {
                contentWidth = Math.max(contentWidth, font.width(line));
            }
            for (FormattedCharSequence line : footer) {
                contentWidth = Math.max(contentWidth, font.width(line));
            }
        }
        // 11 gp rows, or 9 gp (the game font's) when a full column would not fit the screen.
        int line = LINE;
        int contentHeight = 0;
        int headerHeight = 0;
        int footerHeight = 0;
        float sheetHeight = 0;
        int room = screenHeight - 8 - 4;
        for (int candidate : narrow ? new int[] {LINE_COMPACT} : new int[] {LINE, LINE_COMPACT}) {
            line = candidate;
            contentHeight = columnHeight(columns, candidate);
            headerHeight = header.isEmpty() ? 0 : header.size() * candidate + PAD;
            footerHeight = footer.isEmpty() ? 0 : footer.size() * candidate + PAD;
            sheetHeight = contentHeight + headerHeight + footerHeight + 2 * PAD;
            if (sheetHeight <= room) {
                break;
            }
        }

        float sheetWidth = (float) Math.ceil(contentWidth + 2 * PAD);
        if (sheetWidth > TabListFit.room(screenWidth) || sheetHeight > room) {
            return false; // vanilla's layout fits more; it is used instead
        }
        float x = Math.round((screenWidth - sheetWidth) / 2);
        float y = 8;

        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            float radius = theme.number(ThemeTokens.RADIUS_LARGE, 5);
            int background = theme.color(ThemeTokens.HUD_BACKGROUND);
            background = Math.max(background >>> 24, SHEET_ALPHA) << 24 | (background & 0xFFFFFF);
            Surfaces.fill(painter, theme, Surfaces.Kind.HUD, x, y, sheetWidth, sheetHeight, radius, background);
            Surfaces.hudEdge(painter, theme, x, y, sheetWidth, sheetHeight, radius, theme.color(ThemeTokens.HUD_BORDER));

            float cy = y + PAD;
            for (FormattedCharSequence text : header) {
                graphics.text(font, text, Math.round(x + (sheetWidth - font.width(text)) / 2), Math.round(cy + 1), -1, false);
                cy += line;
            }
            if (!header.isEmpty()) {
                cy += PAD;
            }
            float cx = x + PAD;
            for (int c = 0; c < columns.size(); c++) {
                float ry = cy;
                for (Row row : columns.get(c)) {
                    drawRow(graphics, painter, font, theme, row, cx, ry, widths[c], line);
                    ry += row.height(line);
                }
                cx += widths[c] + columnGap;
            }
            cy += contentHeight;
            if (!footer.isEmpty()) {
                cy += PAD;
                for (FormattedCharSequence text : footer) {
                    graphics.text(font, text, Math.round(x + (sheetWidth - font.width(text)) / 2), Math.round(cy + 1), -1,
                            false);
                    cy += line;
                }
            }
        } finally {
            painter.end();
        }
        TabHalves.panel = new Rect(x, y, sheetWidth, sheetHeight);
        VanillaStyle.drawn(VanillaStyle.Area.TAB_LIST);
        return true;
    }

    /** Hypixel's usual SkyBlock list, sorted into our two halves; {@code false} for any other list. */
    private static boolean halves(GuiGraphicsExtractor graphics, PlayerTabOverlay overlay, int screenWidth, int screenHeight, Theme theme,
            List<PlayerInfo> infos, Font font, StyledText.Look look) {
        if (sheet == null || VanillaStyle.setting(VanillaStyle.TAB_HEADER)) {
            return false; // with Hypixel's header and footer on, its own columns stay under them
        }
        long now = System.nanoTime();
        Read list = read;
        if (list == null || now - list.at() >= READ_NANOS || !list.look().equals(look) || list.scale() != UiFonts.guiScale()) {
            List<String> lines = plain(overlay, infos);
            var plan = sheet.plan(lines);
            if (plan.isEmpty()) {
                read = null;
                return false;
            }
            seen = plan.get();
            near = VanillaStyle.company();
            // With nothing chosen this is the same plan.
            TabSheet.Plan chosen = VanillaStyle.tabChoice().apply(seen);
            list = new Read(now, chosen, TabFigures.pick(chosen, lines, TabNumbers.MOST), List.copyOf(infos), new Row[infos.size()], look,
                    UiFonts.guiScale());
            read = list;
        }
        Read shown = list;
        IntFunction<Row> rows = slot -> {
            Row row = shown.rows()[slot];
            if (row == null) {
                PlayerInfo info = shown.infos().get(slot);
                row = classify(overlay.getNameForDisplay(info), info, font, look);
                shown.rows()[slot] = row;
            }
            return row;
        };
        boolean narrow = VanillaStyle.setting(VanillaStyle.TAB_NARROW);
        boolean bare = VanillaStyle.tabChoice().hidden().contains(TabChoice.STRIP);
        String design = VanillaStyle.choice(VanillaStyle.TAB_DESIGN);
        // A design without room for all of the list leaves it to the two halves, which hold the most.
        if (design.equals("strip") && TabStrip.draw(graphics, shown.plan(), rows, screenWidth, screenHeight,
                        theme, narrow, bare, unsized(bars()))
                || design.equals("numbers") && TabNumbers.draw(graphics, shown.plan(), shown.figures(), rows, screenWidth,
                        screenHeight, theme, narrow, bare)) {
            drawnDesign = design;
            return true;
        }
        drawnDesign = "halves";
        return TabHalves.draw(graphics, shown.plan(), rows, screenWidth, screenHeight, theme, narrow,
                "right".equals(VanillaStyle.choice(VanillaStyle.TAB_PLAYERS)), bare);
    }

    // ---- the setup tour's sample ----------------------------------------------------------------

    /** The four columns of a Garden list with made-up names and numbers, as Hypixel sends them. */
    static final String[][] SAMPLE = {
        {"         §a§lPlayers §f(6)", "§8[§b214§8] §bOakstep", "§8[§a186§8] §6BlueWisp", "§8[§a153§8] §aMallow",
            "§8[§a128§8] §7Sunfinch", "§8[§e97§8] §7Corvid", "§8[§f63§8] §7Lumen"},
        {"         §a§lPlayers §f(6)"},
        {"               §3§lInfo", "§b§lArea: §7Garden", " Server: §8mini12AB", " Gems: §a1,204", " Garden Level: §aXV", "",
            "§e§lProfile: §aKiwi", " SB Level: §8[§b246§8] §b64§3/§b100 §bXP", " Bank: §624.6M", " Interest: §e14 Hours", "",
            "§e§lPet:", " §7[Lvl 100] §6Bee", " §b§lMAX LEVEL", "", "§e§lSkills:", " Farming 54: §a100%",
            " Mining 45: §a12.5%", " Fishing 32: §a35%"},
        {"               §3§lInfo", "§e§lStats:", " Speed: §f320", " Farming Fortune: §6410", "", "§b§lVisitors: §f(5)",
            " §aPearl Dealer", " Next Visitor: §cQueue Full!", "", "§4§lPests:", " Alive: §c8", " Plots: §b2§f, §b4§f, §b9"}};

    private static List<PlayerInfo> sampleInfos;
    private static List<Component> sampleNames;

    /**
     * The sample list in one of our designs, for a screen of this size.
     *
     * @return {@code false} when it has no room there, or the list's patterns are not read yet
     */
    static boolean sample(GuiGraphicsExtractor graphics, String design, int width, int height, Theme theme) {
        if (sheet == null) {
            return false;
        }
        if (sampleInfos == null) {
            List<PlayerInfo> infos = new ArrayList<>();
            List<Component> names = new ArrayList<>();
            for (String[] column : SAMPLE) {
                for (int i = 0; i < MAX_ROWS; i++) {
                    String name = "sample" + infos.size();
                    infos.add(new PlayerInfo(new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(
                            name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name), false));
                    names.add(Component.literal(i < column.length ? column[i] : ""));
                }
            }
            sampleInfos = infos;
            sampleNames = names;
        }
        List<String> lines = sampleNames.stream().map(name -> StyledText.plain(name.getVisualOrderText())).toList();
        TabSheet.Plan plan = sheet.plan(lines).orElse(null);
        if (plan == null) {
            return false;
        }
        Font font = Minecraft.getInstance().font;
        StyledText.Look look = new StyledText.Look(ServerColors.Where.HUD, UiFonts.smooth() ? TextStyle.BODY : null,
                theme.color(ThemeTokens.TEXT) & 0xFFFFFF);
        Row[] known = new Row[sampleInfos.size()];
        IntFunction<Row> rows = slot -> {
            if (known[slot] == null) {
                known[slot] = classify(sampleNames.get(slot), sampleInfos.get(slot), font, look);
            }
            return known[slot];
        };
        return switch (design) {
            case "strip" -> TabStrip.draw(graphics, plan, rows, width, height, theme, false, false, null);
            case "numbers" -> TabNumbers.draw(graphics, plan, TabFigures.pick(plan, lines, TabNumbers.MOST), rows, width,
                    height, theme, false, false);
            default -> TabHalves.draw(graphics, plan, rows, width, height, theme, false, false, false);
        };
    }

    static void drawRow(GuiGraphicsExtractor graphics, MinecraftPainter painter, Theme theme, Row row, float x, float y,
            float columnWidth, int line) {
        drawRow(graphics, painter, Minecraft.getInstance().font, theme, row, x, y, columnWidth, line);
    }

    private static void drawRow(GuiGraphicsExtractor graphics, MinecraftPainter painter, Font font, Theme theme, Row row,
            float x, float y, float columnWidth, int line) {
        float textY = y + (line - 9) / 2f;
        float right = x + columnWidth;
        switch (row.kind()) {
            case HEADING -> painter.text(row.left(), x, textY, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT_MUTED),
                    TextShadow.NONE);
            case LABELLED -> {
                painter.text(row.left(), x, textY, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.NONE);
                painter.text(row.right(), right - MEASURE.width(row.right(), TextStyle.MEDIUM), textY, TextStyle.MEDIUM,
                        theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            }
            case PLAYER -> {
                float tx = x;
                if (row.head() != null) {
                    face(graphics, row.head(), x, y + (line - HEAD) / 2f);
                    tx += HEAD + 4;
                }
                painter.text(row.left(), tx, textY, TextStyle.BODY, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
                if (row.mark() != null) {
                    painter.text(row.mark().text(), tx + MEASURE.width(row.left(), TextStyle.BODY) + MARK_GAP, textY,
                            TextStyle.MEDIUM, 0xFF000000 | row.mark().rgb(), TextShadow.NONE);
                }
                if (row.right() != null) {
                    painter.text(row.right(), right - MEASURE.width(row.right(), TextStyle.MEDIUM), textY, TextStyle.MEDIUM,
                            LevelPlate.color(Long.parseLong(row.right())), TextShadow.NONE);
                }
            }
            case TEXT -> {
                float tx = x;
                if (row.head() != null) {
                    face(graphics, row.head(), x, y + (line - HEAD) / 2f);
                    tx += HEAD + 4;
                }
                graphics.text(font, row.text(), Math.round(tx), Math.round(textY), -1, false);
            }
            case GAP -> {
            }
        }
    }

    private static void face(GuiGraphicsExtractor graphics, PlayerInfo info, float x, float y) {
        face(graphics, info, x, y, HEAD);
    }

    static void face(GuiGraphicsExtractor graphics, PlayerInfo info, float x, float y, int size) {
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            PlayerFaceExtractor.extractRenderState(graphics, info.getSkin(), 0, 0, size);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    /** The height of the tallest column with rows {@code line} gp high. */
    private static int columnHeight(List<List<Row>> columns, int line) {
        int tallest = 0;
        for (List<Row> column : columns) {
            int height = 0;
            for (Row row : column) {
                height += row.height(line);
            }
            tallest = Math.max(tallest, height);
        }
        return tallest;
    }

    /** Whether a row is part of Hypixel's layout (a heading, a player or a label and value). */
    private static boolean structured(Row row) {
        return row.kind() == Kind.HEADING || row.kind() == Kind.PLAYER || row.kind() == Kind.LABELLED;
    }

    /** The colour of the letter at this place, or 0 when it has none of its own. */
    private static int colour(FormattedCharSequence text, int at) {
        int[] found = {0, 0};
        text.accept((index, style, codepoint) -> {
            if (found[0] >= at) {
                found[1] = style.getColor() == null ? 0 : 0xFF000000 | style.getColor().getValue();
                return false;
            }
            found[0] += Character.charCount(codepoint);
            return true;
        });
        return found[1];
    }

    private static Row classify(Component name, PlayerInfo info, Font font, StyledText.Look look) {
        FormattedCharSequence text = name.getVisualOrderText();
        String plain = StyledText.plain(text);
        String stripped = plain.strip();
        if (stripped.isEmpty()) {
            return new Row(Kind.GAP, null, null, null, null, 0);
        }
        if (StyledText.firstStyle(text).isBold() && !stripped.contains(": ")) {
            String heading = stripped.endsWith(":") ? stripped.substring(0, stripped.length() - 1).strip() : stripped;
            return new Row(Kind.HEADING, heading, null, null, null, MEASURE.width(heading, TextStyle.MEDIUM));
        }
        Matcher player = PLAYER.matcher(stripped);
        if (player.matches()) {
            // The player's choices; with none of them made, the head, all Hypixel sends after the name, and the level.
            boolean heads = VanillaStyle.choice(VanillaStyle.TAB_HEADS);
            boolean levels = VanillaStyle.choice(VanillaStyle.TAB_LEVELS);
            String who = player.group(2);
            int clutter = who.indexOf(' ');
            if (clutter > 0 && "name".equals(VanillaStyle.choice(VanillaStyle.TAB_NAMES))) {
                who = who.substring(0, clutter);
            }
            String level = levels ? player.group(1) : null;
            float width = (heads ? HEAD + 4 : 0) + MEASURE.width(who, TextStyle.BODY)
                    + (levels ? LABEL_GAP + MEASURE.width(level, TextStyle.MEDIUM) : 0);
            var mark = NameTagTextHook.tabMark(stripped);
            if (mark != null) {
                width += MARK_GAP + MEASURE.width(mark.text(), TextStyle.MEDIUM);
            }
            int end = player.group(2).indexOf(' ');
            String first = end > 0 ? player.group(2).substring(0, end) : player.group(2);
            return new Row(Kind.PLAYER, who, level, null, heads ? info : null, width, mark,
                    colour(StyledText.restyle(text, look), plain.indexOf(player.group(2), plain.indexOf(']'))), near.contains(first));
        }
        Matcher labelled = LABELLED.matcher(stripped);
        if (labelled.matches()) {
            String label = labelled.group(1).strip();
            String value = labelled.group(2);
            if (value.startsWith("|")) {
                // Hypixel draws a vote as a row of strokes before its share: the share says it.
                value = value.replace("|", "").replace("(", "").replace(")", "").strip();
            }
            float width = MEASURE.width(label, TextStyle.BODY) + LABEL_GAP + MEASURE.width(value, TextStyle.MEDIUM);
            return new Row(Kind.LABELLED, label, value, null, null, width);
        }
        FormattedCharSequence styled = StyledText.restyle(StyledText.stripLeading(text), look);
        // A real player's own entry (outside Hypixel's layout) shows the head as vanilla does.
        boolean realPlayer = stripped.equals(info.getProfile().name());
        return new Row(Kind.TEXT, null, null, styled, realPlayer ? info : null,
                font.width(styled) + (realPlayer ? HEAD + 4 : 0));
    }
}
