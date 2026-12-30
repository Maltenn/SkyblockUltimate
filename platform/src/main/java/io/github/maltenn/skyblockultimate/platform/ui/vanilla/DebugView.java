package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Pair;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.Arrival;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.board.Board;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.ui.board.DebugSheet;
import io.github.maltenn.skyblockultimate.core.ui.board.IslandLook;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugCustomRenderer;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import net.minecraft.client.gui.components.debug.DebugGroups;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The F3 screen (docs/design/f3.md): one small board with what a player looks up, drawn like the scoreboard. While
 * Shift is held, or once Shift + Ctrl locked it, everything the game and other mods have to say stands beside it. The
 * game still collects its groups; {@code DebugScreenMixin} hands them over instead of drawing them. Key combinations
 * with F3 and the charts stay the game's. Client thread only.
 */
public final class DebugView {
    private static final Id COST = Id.of("drawing.f3");
    /** Published by the Connection feature, in another module. */
    private static final ValueKey<Long> PING = ValueKey.of("connection.ping", Long.class);
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private static final float MARGIN = 4;
    /** The numbers are read as often as the game ticks: faster nobody can read them. */
    private static final long READ_NANOS = 50_000_000L;
    /** The game's charts stand on the bottom edge and are about this high. */
    private static final float CHARTS = 80;
    private static final double RANGE = 20;
    private static final double FADE_MS = 120;
    private static final long DAY = 24_000;

    /** A board with its place and size on the screen, in GUI pixels. {@code extra} is drawn by the game under it. */
    private record Panel(BoardLook.Drawn drawn, List<DebugCustomRenderer> extra, float x, float y, float scale) {
        Rect rect() {
            int high = extra.stream().mapToInt(DebugCustomRenderer::height).sum();
            int wide = extra.stream().mapToInt(one -> one.width(0)).max().orElse(0);
            return new Rect(x, y, Math.max(wide, drawn.width()) * scale, (drawn.height() + high) * scale);
        }
    }

    private static final List<DebugGroupContents> GROUPS = new ArrayList<>();
    private static final Arrival ARRIVAL = new Arrival();
    private static final Arrival MORE = new Arrival();
    private static final AlphaPainter FADER = new AlphaPainter();
    private static List<Panel> panels = List.of();
    private static List<Rect> places = List.of();
    private static List<String> words = List.of();
    private static boolean wide;
    private static boolean drawnWide;
    private static long readAt;
    private static float cleanWidth;
    private static int cleanScale;
    private static long drawnAt = System.nanoTime() - 1_000_000_000L;
    /** Whether the hook that draws has run: before that the game's groups are left to the game. */
    private static boolean applied;

    private DebugView() {
    }

    private static boolean on() {
        Minecraft client = Minecraft.getInstance();
        return client.debugEntries.isOverlayVisible() && client.player != null && VanillaStyle.on(VanillaStyle.Area.F3);
    }

    /** One group the game was about to draw: true when this class draws it. */
    public static boolean take(DebugGroupContents contents) {
        if (!applied || !on()) {
            return false;
        }
        GROUPS.add(contents);
        return true;
    }

    /** Whether everything is shown now: held open by Shift, or locked. */
    private static boolean everything() {
        Minecraft client = Minecraft.getInstance();
        return VanillaStyle.setting(VanillaStyle.F3_ALL) || client.gui.screen() == null && client.hasShiftDown();
    }

    /**
     * Ctrl while Shift is held locks everything open, and again back. Shift stays the game's, so sneaking works as ever.
     * True when this press was that, and so must not also start sprinting.
     */
    public static boolean key(KeyEvent event) {
        if (event.key() != InputConstants.KEY_LCONTROL && event.key() != InputConstants.KEY_RCONTROL) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (!applied || !on() || client.gui.screen() != null || !client.hasShiftDown()) {
            return false;
        }
        Settings settings = VanillaStyle.host().kernel().settings();
        settings.set(VanillaStyle.F3_ALL, !settings.get(VanillaStyle.F3_ALL));
        readAt = 0;
        return true;
    }

    /** What the boards cover now, in GUI pixels: nothing of ours is drawn under them. Empty while F3 is closed. */
    public static List<Rect> places() {
        return System.nanoTime() - drawnAt < 250_000_000L && Minecraft.getInstance().debugEntries.isOverlayVisible() ? places : List.of();
    }

    public static boolean covers(Rect part) {
        if (part != null) {
            for (Rect place : places()) {
                if (place.intersects(part)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether the chat steps aside: only while Shift is held, as a locked screen may stay open for hours. */
    public static boolean coversChat(int guiWidth, int guiHeight) {
        return wide && !VanillaStyle.setting(VanillaStyle.F3_ALL) && covers(ChatStyle.closedPlace(guiWidth, guiHeight));
    }

    /** Whether they lie over the scoreboard, ours or the game's: then it leaves, as numbers under numbers cannot be read. */
    public static boolean coversScoreboard(int guiWidth, int guiHeight) {
        return !places().isEmpty() && covers(VanillaStyle.host().vanilla().at(guiWidth, guiHeight)
                .get(VanillaElement.SIDEBAR));
    }

    /** What the boards last said, one entry each, for the game test. */
    public static List<String> report() {
        return words;
    }

    /** Draws the boards; called once a frame when the game is done with its own part of the screen. */
    public static void draw(GuiGraphicsExtractor graphics, DebugScreenOverlay overlay) {
        applied = true;
        if (GROUPS.isEmpty() && !on()) {
            return;
        }
        Id before = CostMeter.enter(COST);
        // The game's font for Hypixel's own look, and the player's again afterwards.
        boolean gameFont = !UiFonts.smooth();
        BoardLook look = BoardLook.of(VanillaStyle.choice(VanillaStyle.SCOREBOARD_STYLE));
        if (look == BoardLook.HYPIXEL) {
            UiFonts.setGameFont(true);
        }
        MinecraftPainter painter = VanillaStyle.painter();
        try {
            if (!on() || TabListStyle.open()) {
                return;
            }
            long now = System.nanoTime();
            wide = everything();
            if (now - readAt >= READ_NANOS || wide != drawnWide) {
                boolean charts = overlay.showFpsCharts() || overlay.showNetworkCharts();
                read(look, graphics.guiWidth(), graphics.guiHeight() - (charts ? CHARTS : 0));
                readAt = now;
                drawnWide = wide;
            }
            graphics.nextStratum();
            var clock = VanillaStyle.host().clock();
            boolean crisp = !UiFonts.smooth();
            float way = ARRIVAL.time(clock, Motion.PAGE_MS);
            MotionStyle style = way >= 1 ? MotionStyle.SLIDE : clock.style();
            float away = 1 - style.way(way);
            float shown = wide ? MORE.of(clock, FADE_MS) : 1;
            Painter target = painter.begin(graphics).withEdge(VanillaStyle.edge());
            for (int i = 0; i < panels.size(); i++) {
                Panel panel = panels.get(i);
                boolean first = i == 0;
                painter.pushTransform(panel.x() + (first ? Motion.px(style.cardX(away, -1), crisp) : 0),
                        panel.y() + (first ? Motion.px(style.cardY(away, -1, false), crisp) : 0), panel.scale());
                panel.drawn().list().replay(first || shown >= 1 ? target : FADER.wrap(target, shown));
                painter.popTransform();
            }
            painter.end();
            for (Panel panel : panels) {
                extra(graphics, panel);
            }
            drawnAt = now;
            VanillaStyle.drawn(VanillaStyle.Area.F3);
        } catch (RuntimeException | LinkageError e) {
            painter.begin(graphics).end();
            VanillaStyle.fail(VanillaStyle.Area.F3, e);
        } finally {
            GROUPS.clear();
            if (look == BoardLook.HYPIXEL) {
                UiFonts.setGameFont(gameFont);
            }
            CostMeter.leave(before);
        }
    }

    /** Pictures among the groups, such as the light map of F3 + 4. */
    private static void extra(GuiGraphicsExtractor graphics, Panel panel) {
        if (panel.extra().isEmpty()) {
            return;
        }
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(panel.x(), panel.y() + panel.drawn().height() * panel.scale());
        pose.scale(panel.scale(), panel.scale());
        int y = 0;
        for (DebugCustomRenderer one : panel.extra()) {
            one.extract(graphics, 0, y, DebugColumn.Side.LEFT);
            y += one.height();
        }
        pose.popMatrix();
    }

    // ---- Reading ------------------------------------------------------------------------------------

    private static void read(BoardLook look, float width, float height) {
        Theme theme = VanillaStyle.theme();
        BoardLook.Pen pen = new BoardLook.Pen(MEASURE, theme, !UiFonts.smooth(), TextShadow.NONE,
                (theme.color(ThemeTokens.HUD_BACKGROUND) >>> 24) / 255f, BoardLook.Rise.STILL);
        int tint = IslandLook.of(VanillaStyle.host().island()).argb();
        List<Panel> out = new ArrayList<>();
        List<String> said = new ArrayList<>();

        Board clean = clean(tint);
        // It widens with what it says, but does not shrink again: a place name would make it twitch at every step.
        if (cleanScale != UiFonts.guiScale() || System.nanoTime() - drawnAt > 250_000_000L) {
            cleanScale = UiFonts.guiScale();
            cleanWidth = 0;
        }
        cleanWidth = Math.max(cleanWidth, look.width(clean, pen));
        BoardLook.Drawn first = look.draw(clean, pen, cleanWidth);
        float scale = Math.min(1, (height - 2 * MARGIN) / first.height());
        Panel top = new Panel(first, List.of(), MARGIN, MARGIN, scale);
        out.add(top);
        said.add(words(clean));

        // Blocks for every number are too wide for this many: they get the plain list with the same header.
        BoardLook rest = look == BoardLook.TILES ? BoardLook.HEADER : look;
        List<BoardLook.Drawn> drawn = new ArrayList<>();
        List<List<DebugCustomRenderer>> extras = new ArrayList<>();
        List<DebugSheet.Size> sizes = new ArrayList<>();
        for (DebugGroupContents group : groups()) {
            // A picture was asked for by its own key, so it also stands on the small view.
            if (!wide && group.customRenderers().isEmpty()) {
                continue;
            }
            Board board = board(group, tint);
            BoardLook.Drawn one = rest.draw(board, pen, rest.width(board, pen));
            List<DebugCustomRenderer> pictures = List.copyOf(group.customRenderers());
            Rect size = new Panel(one, pictures, 0, 0, 1).rect();
            drawn.add(one);
            extras.add(pictures);
            sizes.add(new DebugSheet.Size(size.width(), size.height(), group.group().preferredColumn()
                    .map(side -> side == DebugColumn.Side.LEFT ? -1 : 1).orElse(0)));
            said.add(words(board));
        }
        if (!drawn.isEmpty()) {
            Fit fit = fit(sizes, top.rect(), width, height);
            for (int i = 0; fit != null && i < fit.spots().size(); i++) {
                float s = fit.scale();
                out.add(new Panel(drawn.get(i), extras.get(i), fit.spots().get(i).x() * s, fit.spots().get(i).y() * s, s));
            }
        }
        panels = out;
        places = out.stream().map(Panel::rect).toList();
        words = said;
    }

    /** Where the boards stand, in their own pixels, and how large those are. */
    private record Fit(List<DebugSheet.Spot> spots, float scale) {
    }

    /**
     * As large as they fit beside the chat and the bars over the hotbar: one column on each side, then more. Where the
     * screen is too small for that, first the older chat lines, then all of it are given up, and at last their size.
     */
    private static Fit fit(List<DebugSheet.Size> sizes, Rect taken, float width, float height) {
        int full = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        float unit = UiFonts.guiScale();
        float step = UiFonts.smooth() ? 0.5f : 1;
        float largest = Math.max(1, unit > 2 ? unit - 1 : unit);
        float least = Math.max(1, unit / 2);
        List<Rect> bars = bars(Math.round(width));
        Rect newest = ChatStyle.leastPlace(Math.round(width), full);
        float whole = height - MARGIN;
        float[] bottoms = newest == null ? new float[] {whole}
                : new float[] {Math.min(whole, ChatStyle.closedPlace(Math.round(width), full).y()), Math.min(whole, newest.y()), whole};
        for (float bottom : bottoms) {
            for (int columns = 1; columns <= 3; columns += 2) {
                for (float pixels = largest; pixels >= least; pixels -= step) {
                    Fit fit = at(sizes, taken, width, height, bottom, columns, pixels / unit);
                    if (fit != null && clear(fit, sizes, bars)) {
                        return fit;
                    }
                }
            }
        }
        for (float scale = largest / unit; scale > 0.1f; scale *= 0.85f) {
            Fit fit = at(sizes, taken, width, height, height - MARGIN, 3, scale);
            if (fit != null) {
                return fit;
            }
        }
        return null;
    }

    private static Fit at(List<DebugSheet.Size> sizes, Rect taken, float width, float height, float bottom, int columns, float s) {
        List<DebugSheet.Spot> spots = DebugSheet.place(sizes, width / s, height / s, MARGIN / s, taken.bottom() / s + DebugSheet.GAP,
                taken.width() / s, bottom / s, columns);
        return spots == null ? null : new Fit(spots, s);
    }

    private static boolean clear(Fit fit, List<DebugSheet.Size> sizes, List<Rect> bars) {
        float s = fit.scale();
        for (int i = 0; i < sizes.size(); i++) {
            Rect board = new Rect(fit.spots().get(i).x() * s, fit.spots().get(i).y() * s, sizes.get(i).width() * s, sizes.get(i).height() * s);
            for (Rect bar : bars) {
                if (bar.intersects(board)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<Rect> bars(int width) {
        var parts = VanillaStyle.host().vanilla().at(width, Minecraft.getInstance().getWindow().getGuiScaledHeight());
        return Stream.of(VanillaElement.HOTBAR, VanillaElement.EXPERIENCE_BAR, VanillaElement.HEALTH_AND_FOOD).map(parts::get)
                .filter(Objects::nonNull).toList();
    }

    /** The game's groups, its two loose ones over the columns as one, first. */
    private static List<DebugGroupContents> groups() {
        List<DebugGroupContents> out = new ArrayList<>();
        DebugGroupContents loose = new DebugGroupContents(DebugGroups.PRIORITY);
        for (DebugGroupContents group : GROUPS) {
            if (group.group() == DebugGroups.PRIORITY) {
                loose.lines().addAll(group.lines());
            } else {
                out.add(group);
            }
        }
        if (!loose.lines().isEmpty()) {
            out.addFirst(loose);
        }
        return out;
    }

    /** What a player opens F3 for. */
    private static Board clean(int tint) {
        Minecraft client = Minecraft.getInstance();
        Values values = VanillaStyle.host().values();
        int text = 0xFFFFFFFF;
        List<Board.Row> rows = new ArrayList<>();
        rows.add(row("FPS", String.valueOf(client.getFps()), text));
        Entity eyes = client.getCameraEntity();
        // Streamer mode hides places, and a server may ask the game for less.
        boolean where = eyes != null && !client.showOnlyReducedInfo() && !DisplayMaskHook.blocks().debug().equals("coords");
        if (where) {
            var feet = eyes.blockPosition();
            rows.add(row("XYZ", minus(feet.getX() + " " + feet.getY() + " " + feet.getZ()), text));
            rows.add(row("Facing", capital(eyes.getDirection().getName()) + "  " + minus(String.format(Locale.ROOT, "%.1f / %.1f",
                    Mth.wrapDegrees(eyes.getYRot()), Mth.wrapDegrees(eyes.getXRot()))), text));
            HitResult hit = eyes.pick(RANGE, 0, false);
            rows.add(row("Looking at", hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult block
                    ? client.level.getBlockState(block.getBlockPos()).getBlock().getName().getString() : "Nothing near", text));
        }
        // The lobby is private while streaming.
        Optional<String> server = DisplayMaskHook.enabled() ? Optional.empty() : values.get(SkyblockValues.SERVER);
        server.filter(id -> !id.isBlank()).ifPresent(id -> rows.add(row("Server", id, text)));
        rows.add(row("World day", String.valueOf(Math.max(0, client.level.getDefaultClockTime()) / DAY), text));
        values.get(PING).ifPresent(ms -> rows.add(row("Ping", ms + " ms", text)));
        Runtime java = Runtime.getRuntime();
        rows.add(row("Memory", memory(java.totalMemory() - java.freeMemory()) + " of " + memory(java.maxMemory()), text));
        String hint = VanillaStyle.setting(VanillaStyle.F3_ALL) ? "Shift + Ctrl for less"
                : wide ? "Add Ctrl to keep it open" : "Hold Shift for more";
        rows.add(new Board.Line(List.of(new Board.Run(hint, quiet())), null, false));
        String place = values.get(SkyblockValues.AREA).filter(area -> !area.isBlank())
                .orElseGet(() -> capital(client.level.dimension().identifier().getPath().replace('_', ' ')));
        return new Board(null, place, null, null, tint, rows);
    }

    private static Board board(DebugGroupContents group, int tint) {
        int text = 0xFFFFFFFF;
        if (group.group() == DebugGroups.HELP) {
            return DebugSheet.keys("Keys", group.lines(), "Choose lines", tint, text, quiet(),
                    VanillaStyle.theme().color(ThemeTokens.SUCCESS) | 0xFF000000);
        }
        List<DebugSheet.Fact> facts = new ArrayList<>(group.facts().size());
        for (Pair<String, Component> fact : group.facts()) {
            facts.add(new DebugSheet.Fact(fact.getFirst(), fact.getSecond().getString(), color(fact.getSecond())));
        }
        if (group.group() == DebugGroups.PRIORITY) {
            // Loose words such as "437 fps T: inf (immediate) @500Hz": a colon there does not make a name and a value.
            return new Board(null, "Game", null, null, tint, group.lines().stream().filter(line -> !line.isBlank())
                    .<Board.Row>map(line -> new Board.Line(List.of(new Board.Run(line.strip(), text)), null, false)).toList());
        }
        String title = group.group().title().getString();
        return DebugSheet.board(new DebugSheet.Group(title, facts, group.lines()), tint, text, quiet());
    }

    /** The first real colour of a value, such as the green of a version that is up to date; 0 for the game's greys. */
    private static int color(Component value) {
        return value.<Integer>visitUnbounded((style, text) -> {
            if (style.getColor() == null || text.isBlank()) {
                return Optional.empty();
            }
            int rgb = style.getColor().getValue() & 0xFFFFFF;
            int r = rgb >> 16, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
            return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 16 ? Optional.empty()
                    : Optional.of(0xFF000000 | VanillaStyle.color(rgb, ServerColors.Where.HUD));
        }, Style.EMPTY).orElse(0);
    }

    private static int quiet() {
        return VanillaStyle.theme().color(ThemeTokens.TEXT_SECONDARY) | 0xFF000000;
    }

    private static Board.Value row(String name, String value, int argb) {
        return new Board.Value(name, value, argb, null, false);
    }

    private static String minus(String numbers) {
        return numbers.replace('-', '−');
    }

    private static String capital(String word) {
        return word.isEmpty() ? word : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }

    static String memory(long bytes) {
        double mega = bytes / 1048576.0;
        return mega < 1000 ? Math.round(mega) + " MB" : String.format(Locale.ROOT, "%.1f GB", mega / 1024).replace(".0 GB", " GB");
    }

    private static String words(Board board) {
        StringBuilder out = new StringBuilder(board.place() == null ? "" : board.place());
        for (Board.Row row : board.rows()) {
            switch (row) {
                case Board.Value v -> out.append(" | ").append(v.label()).append(": ").append(v.value());
                case Board.Line l -> out.append(" | ").append(l.text());
                case Board.Heading h -> out.append(" | ").append(h.word());
            }
        }
        return out.toString();
    }
}
