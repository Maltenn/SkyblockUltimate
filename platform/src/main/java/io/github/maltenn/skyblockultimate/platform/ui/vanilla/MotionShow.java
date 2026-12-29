package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.alert.NoticeSample;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.hud.HudRuntime;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Entrance;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextEdge;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Feel;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.Toggle;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.util.List;

/**
 * The setup tour's motion part (round 18, Marc: "a constantly rotating menu of different ways the movement would pop up
 * and look"): one kind of thing after the other comes, stays and goes on the stage, in the style of motion being tried
 * and at its real speed, with the same painters and the same {@link MotionStyle} as in play. Without motion the
 * scenes still take turns, each standing still. Client thread only.
 */
final class MotionShow {
    /** What is shown, in this order, and for how long. */
    enum Scene {
        MENU("Chest menus", 2600),
        SETTINGS("Settings", 2500),
        CARDS("HUD cards", 2700),
        NOTICE("Notices", 2500),
        PAGES("Tabs and pages", 2900),
        CONTROLS("Switches and buttons", 2900);

        final String label;
        final double ms;

        Scene(String label, double ms) {
            this.label = label;
            this.ms = ms;
        }
    }

    private static final Scene[] SCENES = Scene.values();
    /** Something is on its way out for this long. */
    private static final double LEAVE_MS = 110;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private static final String[] AREAS = {"Everyday", "Garden", "Mining", "Dungeons", "Fishing"};
    private static final String[] AREA_ICONS = {"clock", "golden_hoe", "iron_pickaxe", "wither_skeleton_skull", "fishing_rod"};
    private static final String[][] PAGES = {
        {"spider_eye", "rotten_flesh", "ender_pearl", "blaze_powder", "bone", "string", "gold_nugget", "book"},
        {"nether_star", "wither_skeleton_skull", "bow", "arrow", "iron_ingot", "chest"},
        {"cod", "salmon", "prismarine_shard", "ink_sac", "nautilus_shell", "sponge", "tropical_fish"}};
    /** When the open tab changes, and to which. */
    private static final int[][] TURNS = {{500, 1}, {1250, 2}, {2000, 0}};

    private final TourStage stage;
    private final HudHost host;
    private final Entrance entrance = new Entrance();
    private final Entrance inner = new Entrance();
    private final AlphaPainter fader = new AlphaPainter();
    private final AlphaPainter innerFader = new AlphaPainter();
    private final DrawList list = new DrawList();
    private final Toggle[] areas = new Toggle[AREAS.length];
    private final Toggle clockSwitch = new Toggle("Event timers", false, on -> { });
    private final Toggle soundSwitch = new Toggle("Play a sound", true, on -> { });
    private final TabRow tabs = new TabRow("Tabs", List.of("Slayers", "Dungeons", "Fishing"), 0, i -> { });
    private final Feel button;
    private UiContext context;
    private Scene scene = Scene.MENU;
    private double since = Double.NaN;
    private double seen = Double.NaN;
    private MotionStyle last;
    private boolean lastStill;

    private MinecraftPainter out;
    private Theme theme;
    private MotionStyle style;
    private boolean pixel;
    private float w;
    private float h;

    MotionShow(TourStage stage, HudHost host) {
        this.stage = stage;
        this.host = host;
        button = new Feel(host.clock());
        for (int i = 0; i < areas.length; i++) {
            areas[i] = new Toggle("", i != 2, on -> { }, true);
        }
    }

    private boolean still() {
        return host.clock().reducedMotion();
    }

    /** Which scene is on, for the game test. */
    Scene scene() {
        return scene;
    }

    /** Draws the running scene on a stage of {@code w} by {@code h}. */
    void draw(MinecraftPainter painter, Theme look, float w, float h) {
        AnimationClock clock = host.clock();
        double now = clock.now();
        style = clock.style();
        if (Double.isNaN(seen) || now - seen > 500) {
            scene = Scene.MENU;
            since = now;
        } else if (style != last || still() != lastStill) {
            since = now; // the style just pointed at begins at once, with what is on
        }
        seen = now;
        last = style;
        lastStill = still();
        while (now - since >= scene.ms) {
            since += scene.ms;
            scene = SCENES[(scene.ordinal() + 1) % SCENES.length];
        }
        out = painter;
        theme = Themes.blocky(look);
        pixel = Surfaces.pixel(theme);
        this.w = w;
        this.h = h - 24;
        if (context == null || context.theme() != theme) {
            context = new UiContext(MEASURE, theme, clock, new Clipboard.Memory());
        }
        double at = still() ? scene.ms / 2 : now - since;
        switch (scene) {
            case MENU -> menu(at);
            case SETTINGS -> settings(at);
            case CARDS -> cards(at, look);
            case NOTICE -> notice(at, look);
            case PAGES -> pages(at);
            case CONTROLS -> controls(at);
        }
        label(h);
    }

    /** What is shown, and how far through the round it is: quiet, it is not what to look at. */
    private void label(float h) {
        float wide = MEASURE.width(scene.label, TextStyle.BODY);
        float x = Math.round((w - wide) / 2);
        out.text(scene.label, x, h - 21, TextStyle.BODY, theme.color(ThemeTokens.TEXT_SECONDARY), TextShadow.SHADOW);
        float dots = Math.round((w - SCENES.length * 7 + 4) / 2);
        for (int i = 0; i < SCENES.length; i++) {
            out.fillRect(dots + i * 7, h - 8, 3, 3, 0, i == scene.ordinal() ? theme.color(ThemeTokens.ACCENT) | 0xFF000000
                    : Colors.withAlpha(theme.color(ThemeTokens.TEXT_MUTED), 110));
        }
    }

    // ---- scenes ---------------------------------------------------------------------------------

    /** A chest as the server opens it: twice, the second time as after a click in it. */
    private void menu(double at) {
        double from = at % 1300;
        double gone = still() ? 0 : (from - (1300 - 160)) / LEAVE_MS;
        if (gone >= 1) {
            return;
        }
        float way = still() ? 1 : style.way((float) (from / style.ms(Motion.POP_MS)));
        way -= gone > 0 ? Easing.EASE_IN.apply((float) gone) : 0;
        out.pushTransform(Motion.px(style.menuX(way), pixel), Motion.px(style.menuY(way), pixel), 1);
        stage.chest(stage.menuTheme(), Math.round((w - 176) / 2), Math.round((h - 78) / 2 + 10), false);
        out.popTransform();
    }

    /** Our settings: the sheet, then its rows one after the other. */
    private void settings(double at) {
        Rect s = sheet(232, 152);
        double gone = still() ? 0 : (at - (Scene.SETTINGS.ms - 300)) / LEAVE_MS;
        if (gone >= 1) {
            return;
        }
        if (gone > 0) {
            entrance.leave(out, style, (float) gone, Motion.SLIDE_PANEL, -1, s, pixel);
        } else {
            entrance.open(out, style, still() ? 1 : style.part(at, 0), Easing.EASE_OUT, Motion.SLIDE_PANEL, -1, s, pixel);
        }
        Painter pen = faded(fader, out, entrance.solid());
        ground(pen, s);
        pen.text("Settings", s.x() + 10, s.y() + 8, TextStyle.TITLE, theme.color(ThemeTokens.ACCENT_TEXT), TextShadow.NONE);
        // What is still on its way comes out from under the heading, never over it.
        out.pushClip(s.x() + 1, s.y() + 24, s.width() - 2, s.height() - 26);
        for (int i = 0; i < AREAS.length; i++) {
            Rect r = new Rect(s.x() + 8, s.y() + 28 + i * 24, s.width() - 16, 21);
            inner.part(pen, style, still() ? 1 : style.part(at, 1 + i * 2), Motion.SLIDE_PART, -1, r, pixel);
            row(faded(innerFader, pen, inner.solid()), r, i);
            inner.end(pen, theme);
        }
        out.popClip();
        entrance.end(out, theme);
    }

    private void row(Painter pen, Rect r, int i) {
        Surfaces.control(pen, theme, Surfaces.Kind.RAISED, r.x(), r.y(), r.width(), r.height(), 1, 0,
                theme.color(ThemeTokens.SURFACE_RAISED));
        pen.item("minecraft:" + AREA_ICONS[i], r.x() + 4, r.y() + 2, 16);
        pen.text(AREAS[i], r.x() + 25, r.y() + 5, TextStyle.MEDIUM, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
        Size size = areas[i].measure(context, Constraints.UNBOUNDED);
        put(pen, areas[i], new Rect(r.right() - size.width() - 5, r.y() + Math.round((r.height() - size.height()) / 2),
                size.width(), size.height()));
    }

    /** Cards of the HUD at both sides of the screen. */
    private void cards(double at, Theme look) {
        Settings settings = host.kernel().settings();
        CardLook design = CardLook.of(settings.get(Appearance.CARD_LOOK));
        out.withEdge(TextEdge.of(settings.get(Appearance.TEXT_EDGE)));
        float y = 26;
        for (int i = 0; i < 3; i++) {
            // Like the parts of a menu, dropped cards land from the bottom up, or they would fall through each other.
            y += card(at - 140 * (style == MotionStyle.DROP ? 2 - i : i), at, i, look, design, -1, y) + 8;
        }
        if (y + 50 < h) { // on a small screen it would stand on the others or on the name of the scene
            card(at - 560, at, 1, look, design, 1, y + 4);
        }
        out.withEdge(null);
    }

    /** One card on its side ({@code -1} left, {@code 1} right), {@code from} after it came; returns its height. */
    private float card(double from, double at, int i, Theme look, CardLook design, int side, float y) {
        list.clear();
        Size size = CardSample.record(TourStage.card(i), TourStage.CARDS[i], design,
                host.kernel().settings().get(Appearance.DROP_SHADOW).intValue(), look, MEASURE, list);
        float scale = 1.4f;
        double gone = still() ? 0 : (at - (Scene.CARDS.ms - 420) - 60 * i) / LEAVE_MS;
        if (gone < 1 && (from > 0 || still())) {
            float t = still() ? 1 : (float) (from / style.ms(Motion.CARD_MS));
            float leaving = gone > 0 ? Easing.EASE_IN.apply((float) gone) : 0;
            float away = gone > 0 ? leaving : 1 - style.way(t, HudRuntime.ENTER);
            float solid = gone > 0 ? 1 - leaving : style.solid(t, HudRuntime.ENTER);
            float x = side < 0 ? 8 : w - 8 - size.width() * scale;
            out.pushTransform(Math.round(x) + Motion.px(style.cardX(away, side) * scale, pixel),
                    Math.round(y) + Motion.px(style.cardY(away, side, gone > 0) * scale, pixel), scale);
            boolean uncovered = style == MotionStyle.PAGE && away > 0;
            if (uncovered) {
                inner.uncover(out, 1 - away, side, new Rect(0, 0, size.width(), size.height()), 2, pixel);
            }
            list.replay(faded(fader, out, solid));
            if (uncovered) {
                inner.end(out, theme);
            }
            out.popTransform();
        }
        return size.height() * scale;
    }

    /** News at the edge of the screen. */
    private void notice(double at, Theme look) {
        float scale = Math.min(1.5f, w / 230);
        out.pushTransform(0, Math.round(h * 0.3f), scale);
        NoticeSample.unroll(out, MEASURE, look, at, Scene.NOTICE.ms - 250, still(), (w - 1) / scale, 0, style);
        out.popTransform();
    }

    /** A sheet that stands, while its tabs and what is under them change. */
    private void pages(double at) {
        Rect s = sheet(222, 118);
        ground(out, s);
        int open = 0;
        int before = 0;
        double turned = Double.NEGATIVE_INFINITY;
        for (int[] turn : TURNS) {
            if (at >= turn[0]) {
                before = open;
                open = turn[1];
                turned = turn[0];
            }
        }
        tabs.show(open);
        put(out, tabs, new Rect(s.x() + 10, s.y() + 5, s.width() - 20, 18));
        Rect page = new Rect(s.x() + 10, s.y() + 32, 9 * 22 + 2, 74);
        float t = still() ? 1 : (float) Math.min(1, (at - turned) / style.ms(Motion.PAGE_MS));
        out.pushClip(page.x() - 2, page.y() - 2, page.width() + 4, page.height() + 4);
        int side = open > before ? 1 : -1;
        inner.page(out, style, t, Easing.EASE_OUT, 34, side, page, pixel);
        Painter pen = faded(fader, out, inner.solid());
        String[] items = PAGES[open];
        for (int i = 0; i < 27; i++) {
            float x = page.x() + i % 9 * 22;
            float y = page.y() + i / 9 * 24;
            Surfaces.fill(pen, theme, Surfaces.Kind.SUNKEN, x, y, 20, 22, 0, theme.color(ThemeTokens.SURFACE_SUNKEN));
            if (i < items.length * 2 + open) {
                pen.item("minecraft:" + items[i % items.length], x + 2, y + 3, 16);
            }
        }
        inner.end(out, theme);
        out.popClip();
    }

    /** Two switches flipped and a button pressed, twice the size, for the last pixels are what tells them apart. */
    private void controls(double at) {
        clockSwitch.setOn(still() || at >= 350 && at < 2000);
        soundSwitch.setOn(!still() && (at < 800 || at >= 2300));
        boolean pressed = !still() && (at >= 1300 && at < 1420 || at >= 1700 && at < 1820);
        if (pressed) {
            button.press();
        } else {
            button.release();
        }
        button.update(at >= 1100 && at < 2100);
        float scale = Math.min(2, w / 160);
        out.pushTransform(Math.round((w - 140 * scale) / 2), Math.round((h - 78 * scale) / 2), scale);
        ground(out, new Rect(0, 0, 140, 78));
        put(out, clockSwitch, new Rect(10, 8, 120, 16));
        put(out, soundSwitch, new Rect(10, 27, 120, 16));
        int rest = theme.color(ThemeTokens.ACCENT);
        float top = Surfaces.control(out, theme, Surfaces.Kind.ACCENT, 10, 50, 120, 19, Surfaces.BUTTON_DEPTH,
                button.offset(pixel), Colors.mix(rest, theme.color(ThemeTokens.ACCENT_HOVER), button.light()));
        String word = "Save";
        out.text(word, Math.round(70 - MEASURE.width(word, TextStyle.MEDIUM) / 2), top + 4, TextStyle.MEDIUM,
                theme.color(ThemeTokens.TEXT_ON_ACCENT), TextShadow.NONE);
        out.popTransform();
    }

    // ---- pieces ---------------------------------------------------------------------------------

    private Rect sheet(float wide, float tall) {
        return new Rect(Math.round((w - wide) / 2), Math.round((h - tall) / 2), wide, tall);
    }

    private void ground(Painter pen, Rect s) {
        Surfaces.sheet(pen, theme, s.x(), s.y(), s.width(), s.height(), 0, theme.color(ThemeTokens.SURFACE) | 0xFF000000, true);
    }

    private static Painter faded(AlphaPainter fader, Painter pen, float solid) {
        return solid >= 1 ? pen : fader.wrap(pen, solid);
    }

    private void put(Painter pen, Component part, Rect at) {
        list.clear();
        part.setBounds(at, context);
        part.paint(list, context);
        list.replay(pen);
    }

    // ---- the pictures on the options --------------------------------------------------------------

    private static final double LOOP_MS = 1900;
    /** A picture this small needs a little longer to be followed by the eye. */
    private static final double SLOWER = 1.7;

    /** A little menu that comes and goes in one style, or stands for no motion at all ({@code style} null). */
    void picture(Painter pen, Theme look, MotionStyle style, Rect r) {
        Theme theme = Themes.blocky(look);
        float wide = Math.min(46, r.width() - 14);
        float tall = Math.min(26, r.height() - 6);
        Rect s = new Rect(Math.round(r.centerX() - wide / 2), Math.round(r.centerY() - tall / 2), wide, tall);
        boolean still = style == null || still();
        MotionStyle own = style == null ? MotionStyle.SLIDE : style;
        double at = still ? LOOP_MS / 2 : host.clock().now() % LOOP_MS;
        double gone = (at - (LOOP_MS - 380)) / (LEAVE_MS * SLOWER);
        if (!still && gone >= 1) {
            return;
        }
        if (!still && gone > 0) {
            entrance.leave(pen, own, (float) gone, 22, -1, s, false);
        } else {
            entrance.open(pen, own, still ? 1 : own.part(at / SLOWER, 0), Easing.EASE_OUT, 22, -1, s, false);
        }
        Painter ink = faded(fader, pen, entrance.solid());
        ink.strokeRect(s.x() - 1, s.y() - 1, wide + 2, tall + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        Surfaces.fill(ink, theme, Surfaces.Kind.RAISED, s.x(), s.y(), wide, tall, 0, theme.color(ThemeTokens.SURFACE_RAISED) | 0xFF000000);
        ink.fillRect(s.x(), s.y(), wide, 2, 0, theme.color(ThemeTokens.ACCENT) | 0xFF000000);
        int rows = tall >= 22 ? 3 : 2;
        float step = (tall - 5) / rows;
        ink.pushClip(s.x(), s.y() + 2, wide, tall - 2);
        for (int i = 0; i < rows; i++) {
            Rect row = new Rect(s.x() + 4, Math.round(s.y() + 5 + i * step), wide - 8, Math.max(2, Math.round(step) - 3));
            inner.part(ink, own, still ? 1 : own.part(at / SLOWER, 2 + i * 3), 14, -1, row, false);
            Painter line = faded(innerFader, ink, inner.solid());
            line.fillRect(row.x(), row.y(), row.height(), row.height(), 0, theme.color(ThemeTokens.ACCENT) | 0xFF000000);
            line.fillRect(row.x() + row.height() + 2, row.y(), row.width() - row.height() - 2 - i * 5, row.height(), 0,
                    Colors.withAlpha(theme.color(ThemeTokens.TEXT_SECONDARY), 0xB0));
            inner.end(ink, theme);
        }
        ink.popClip();
        entrance.end(pen, theme);
    }
}
