package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.hud.LevelGrowth;
import io.github.maltenn.skyblockultimate.core.hud.MomentMotion;
import io.github.maltenn.skyblockultimate.core.hud.MomentPlace;
import io.github.maltenn.skyblockultimate.core.hud.MomentStage;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Confetti;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Rays;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Draws the moments of {@link MomentStage} over the HUD (round 17): a new level that lifts out of the experience
 * bar and turns from the old number to the new one, more of it the higher the level ({@link LevelGrowth}), and the player's best hit landing beside the crosshair. Both
 * last a few seconds, stay off the crosshair ({@link MomentPlace}) and take no input.
 */
public final class MomentLayer {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final Id LINE = Id.of("sbu.alert.line");
    private static final int GOLD = 0xFFFFC870;
    private static final int NIGHT = 0xFF10122A;
    private static final int KEY = 0xFF05061A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PIXELS = 16;
    private static final Rays RAYS = new Rays();
    /** Gold most of all, and every colour of the way up. */
    private static final int[] PEAK_COLORS = {LevelGrowth.GOLD, 0xFFFFF0C4, LevelGrowth.color(0.65f), LevelGrowth.color(0.35f), LevelGrowth.color(0)};
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private final HudHost host;
    private final MomentStage stage;
    private final MinecraftPainter painter = new MinecraftPainter();
    private final AlphaPainter fader = new AlphaPainter();
    private boolean broken;
    private static long frames;
    private static Rect last;

    private MomentLayer(HudHost host, MomentStage stage) {
        this.host = host;
        this.stage = stage;
    }

    public static void register(HudHost host, MomentStage stage) {
        MomentLayer layer = new MomentLayer(host, stage);
        HudElementRegistry.attachElementBefore(VanillaHudElements.PLAYER_LIST,
                Identifier.fromNamespaceAndPath("skyblockultimate", "moments"), layer::draw);
    }

    private void draw(GuiGraphicsExtractor graphics) {
        if (broken) {
            return;
        }
        var screen = Minecraft.getInstance().gui.screen();
        boolean open = !HudHost.staged() && !TabListStyle.open() && (screen == null || screen instanceof ChatScreen);
        double now = host.clock().now();
        var level = stage.playing(Kind.LEVEL_UP, now, open);
        var hit = stage.playing(Kind.BEST_HIT, now, open);
        if (level == null && hit == null) {
            return;
        }
        boolean still = host.clock().reducedMotion();
        painter.begin(graphics);
        try {
            Theme theme = host.runtime().theme();
            if (level != null) {
                level(theme, level.moment(), level.age(), still, graphics.guiWidth(), graphics.guiHeight());
            }
            if (hit != null) {
                last = hit(painter, fader, hit.moment(), MomentMotion.heavy(hit.age(), still), graphics.guiWidth(),
                        graphics.guiHeight());
            }
            frames++;
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            LOG.error("Skyblock Ultimate could not draw a level up or a best hit; none are shown until a restart", e);
        } finally {
            painter.end();
        }
    }

    private void level(Theme theme, Moment moment, double age, boolean still, int width, int height) {
        LevelGrowth growth = LevelGrowth.of(moment.level(), moment.top());
        Map<VanillaElement, Rect> parts = host.places(width, height);
        Rect action = parts.get(VanillaElement.ACTION_BAR);
        float ceiling = Math.min(height - 72, action == null ? height : action.y()) - 3;
        Rect line = host.runtime().onScreen(LINE) ? host.card(LINE) : null;
        if (line != null && line.y() > height / 2f) {
            ceiling = Math.min(ceiling, line.y() - 3);
        }
        Rect bar = VanillaMover.moved(VanillaElement.EXPERIENCE_BAR) ? parts.get(VanillaElement.EXPERIENCE_BAR) : null;
        last = level(painter, fader, theme, moment, growth, age, still, width, height, ceiling, bar);
    }

    /** Draws a new level and returns where its box stands. */
    private static Rect level(Painter painter, AlphaPainter fader, Theme theme, Moment moment, LevelGrowth growth, double age,
            boolean still, int width, int height, float ceiling, Rect bar) {
        Digits digits = Digits.of(growth);
        float before = moment.before().isEmpty() ? 0 : digits.width(moment.before());
        float after = digits.width(moment.after());
        float boxWidth = Math.max(44, Math.round(Math.max(before, after)) + 18 + Math.round(10 * growth.heat()));
        float boxHeight = growth.boxHeight();
        var place = MomentPlace.level(width, height, ceiling, bar, boxWidth, boxHeight);
        Rect box = new Rect(place.centerX() - boxWidth * place.scale() / 2, place.bottom() - boxHeight * place.scale(),
                boxWidth * place.scale(), boxHeight * place.scale());
        Rect room = MomentPlace.around(width, height, box);
        if (growth.peak()) {
            peak(painter, fader, theme, moment, growth, age, still, place, box, room, boxWidth);
            return box;
        }
        MomentMotion.Lift motion = MomentMotion.lift(age, still, growth);
        float cx = box.centerX();
        float cy = box.centerY();
        backdrop(painter, growth, age, still, cx, cy + motion.dy(), motion.alpha(), box, room);
        sparks(painter, growth, age, still, cx, cy, room);
        float scale = place.scale() * motion.scale();
        Painter out = fader.wrap(painter, motion.alpha());
        // Around the middle of the box, so that it grows out of its own place on the way up.
        out.pushTransform(cx + MomentPlace.shift(cx, boxWidth * scale, room.x(), room.right()),
                cy + motion.dy() + MomentPlace.shift(cy + motion.dy(), boxHeight * scale, room.y(), room.bottom()), scale);
        float x = -boxWidth / 2;
        float y = -boxHeight / 2;
        box(out, theme, growth, x, y, boxWidth, boxHeight);
        float turn = moment.before().isEmpty() ? 1 : motion.flip();
        float slide = boxHeight - 2;
        out.pushClip(x + 1, y + 1, boxWidth - 2, slide);
        if (turn < 1) {
            digits.draw(out, moment.before(), -before / 2, -digits.height() / 2 - turn * slide, WHITE, scale);
        }
        digits.draw(out, moment.after(), -after / 2, -digits.height() / 2 + (1 - turn) * slide, WHITE, scale);
        out.popClip();
        out.popTransform();
        rings(painter, fader, growth, age, still, box, room, motion.alpha());
        if (place.label() && motion.label() > 0) {
            fader.wrap(painter, motion.alpha() * motion.label());
            label(out, moment.label(), cx, place.bottom() + 4, Colors.mix(growth.color(), WHITE, 0.35f));
        }
        return box;
    }

    /** Light behind the box, and rays for a level that ends a ten. All of it fades out before the crosshair. */
    private static void backdrop(Painter out, LevelGrowth growth, double age, boolean still, float cx, float cy, float alpha,
            Rect box, Rect room) {
        float grown = still ? 1 : (float) Math.clamp((age - 120) / 420, 0, 1);
        float strength = alpha * grown * growth.light();
        if (strength <= 0) {
            return;
        }
        float tall = Math.min(Math.min(cy - room.y(), room.bottom() - cy), box.height() * (0.9f + 0.9f * growth.heat()));
        float wide = Math.min(Math.min(cx - room.x(), room.right() - cx), box.width() * (0.9f + 0.9f * growth.heat()));
        if (tall <= 0 || wide <= 0) {
            return;
        }
        if (growth.step() > 0) {
            float open = growth.peak() ? 1.5f : 1.15f;
            float high = box.height() * (0.9f + 0.9f * growth.heat());
            RAYS.paint(out, cx, cy, Math.min(wide * open, Math.min(cx - room.x(), room.right() - cx)) * grown,
                    Math.min(high, cy - room.y()) * grown, Math.min(high, MomentPlace.down(room, cy)) * grown,
                    10 + 2 * growth.step(), still ? 0 : age / 24_000,
                    Colors.withAlpha(Colors.mix(growth.color(), WHITE, 0.2f), Math.round(235 * strength)));
        }
        out.radialLight(cx, cy, wide * grown, tall * grown, Colors.withAlpha(growth.color(), Math.round(230 * strength)));
    }

    private static void rings(Painter painter, AlphaPainter fader, LevelGrowth growth, double age, boolean still, Rect box,
            Rect room, float alpha) {
        if (still) {
            return;
        }
        for (int i = 0; growth.ring(i) > 0; i++) {
            float r = MomentMotion.ring(age, i, growth);
            if (r < 0) {
                continue;
            }
            Painter out = fader.wrap(painter, alpha * (1 - r) * growth.ring(i));
            // It opens to the sides more than up and down, and never as far as the crosshair.
            float dx = 2 + (17 + 30 * growth.heat()) * r;
            float dy = Math.min(2 + (5 + 11 * growth.heat()) * r, Math.max(1, box.y() - room.y()));
            float thick = Math.max(1, 2 + growth.heat() - (1 + growth.heat()) * r);
            out.strokeRect(box.x() - dx, box.y() - dy, box.width() + 2 * dx, box.height() + 2 * dy, thick, 0, growth.color());
        }
    }

    /** Small blocks in the colour of the level fly out from behind the box; a second time for a level that ends a ten. */
    private static void sparks(Painter out, LevelGrowth growth, double age, boolean still, float cx, float cy, Rect room) {
        if (still) {
            return;
        }
        var area = new Confetti.Area(room.x(), room.y(), room.right(), room.bottom());
        int[] colors = {growth.color(), Colors.mix(growth.color(), WHITE, 0.45f), LevelGrowth.color(Math.max(0, growth.heat() - 0.25f))};
        float reach = 58 + 90 * growth.heat() + 24 * growth.step();
        float lift = 34 + 44 * growth.heat() + 6 * growth.step();
        int first = growth.step() > 0 ? growth.pixels() / 2 : growth.pixels();
        Confetti.burst(out, first, age - MomentMotion.BURST_AT, cx, cy, reach, lift, area, colors, 3);
        Confetti.burst(out, growth.pixels() - first, age - MomentMotion.AGAIN_AT, cx, cy, reach * 1.25f, lift * 1.2f, area, colors, 17);
    }

    /** The highest level there is: the climb in small blocks, which run together under the number that lands on them. */
    private static void peak(Painter painter, AlphaPainter fader, Theme theme, Moment moment, LevelGrowth growth, double age,
            boolean still, MomentPlace.Level place, Rect box, Rect room, float boxWidth) {
        MomentMotion.Peak motion = MomentMotion.peak(age, still);
        float cx = box.centerX();
        float cy = box.centerY();
        float scale = place.scale();
        if (motion.box() < 1) {
            climb(painter, motion, cx, cy, scale);
        }
        if (motion.box() <= 0) {
            return;
        }
        float half = Math.min(cx - room.x(), room.right() - cx);
        float tall = Math.min(cy - room.y(), room.bottom() - cy);
        float landed = still ? 1 : (float) Math.clamp((age - MomentMotion.PEAK_AT) / 380, 0, 1);
        if (landed > 0) {
            RAYS.paint(painter, cx, cy, Math.min(half, 160) * landed, Math.min(cy - room.y(), 78) * landed,
                    Math.min(MomentPlace.down(room, cy), 78) * landed, 14, still ? 0 : age / 20_000,
                    Colors.withAlpha(0xFFFFD878, Math.round(210 * motion.alpha())));
            painter.radialLight(cx, cy, Math.min(half, 110) * landed, Math.min(tall, 62) * landed,
                    Colors.withAlpha(growth.color(), Math.round(190 * motion.alpha())));
        }
        if (motion.flash() > 0) {
            painter.radialLight(cx, cy, Math.min(half, 170), tall, Colors.withAlpha(WHITE, Math.round(220 * motion.flash() * motion.flash())));
        }
        // A bar of gold runs out to both sides, with the climb's colours at its ends.
        Painter out = fader.wrap(painter, motion.alpha());
        float run = Math.min(half - 6, 74 * scale) * motion.line();
        if (run > 1) {
            float ly = cy - 1.5f * scale;
            float from = box.width() / 2;
            out.fillRect(cx - from - run, ly - 1, 2 * (from + run), 3 * scale + 2, 0, KEY);
            out.fillHorizontalGradient(cx - from - run, ly, run, 3 * scale, 0, LevelGrowth.color(0.3f), LevelGrowth.color(0.7f), 0.5f, growth.color());
            out.fillHorizontalGradient(cx + from, ly, run, 3 * scale, 0, growth.color(), LevelGrowth.color(0.7f), 0.5f, LevelGrowth.color(0.3f));
            for (int side = -1; side <= 1; side += 2) {
                block(out, cx + side * (from + run), cy, 7 * scale, LevelGrowth.color(0.3f));
            }
        }
        var area = new Confetti.Area(room.x(), room.y(), room.right(), room.bottom());
        if (!still) {
            Confetti.burst(painter, growth.pixels(), age - MomentMotion.PEAK_AT, cx, cy, 190, 80, area, PEAK_COLORS, 5);
            Confetti.burst(painter, 30, age - 1900, cx - box.width() / 2 - run, cy, 70, 60, area, PEAK_COLORS, 23);
            Confetti.burst(painter, 30, age - 2050, cx + box.width() / 2 + run, cy, 70, 60, area, PEAK_COLORS, 31);
            Confetti.burst(painter, 60, age - 2900, cx, cy, 170, 74, area, PEAK_COLORS, 47);
        }
        fader.wrap(painter, motion.alpha() * motion.box());
        // Large at first, but never over the crosshair: with little room it comes from below.
        float size = scale * motion.scale();
        float mid = cy + motion.dy();
        out.pushTransform(cx + MomentPlace.shift(cx, boxWidth * size, room.x(), room.right()),
                mid + MomentPlace.shift(mid, growth.boxHeight() * size, room.y(), room.bottom()), size);
        float x = -boxWidth / 2;
        float h = growth.boxHeight();
        box(out, theme, growth, x, -h / 2, boxWidth, h);
        // A second frame inside, and a stud in each corner.
        out.strokeRect(x + 3, -h / 2 + 3, boxWidth - 6, h - 6, 1, 0, Colors.withAlpha(0xFFFFE9B0, 0xA0));
        for (int corner = 0; corner < 4; corner++) {
            out.fillRect(corner % 2 == 0 ? x + 2 : x + boxWidth - 5, corner < 2 ? -h / 2 + 2 : h / 2 - 5, 3, 3, 0, 0xFFFFF0C4);
        }
        Digits digits = Digits.of(growth);
        digits.draw(out, moment.after(), -digits.width(moment.after()) / 2, -digits.height() / 2, 0xFFFFF6DC, scale * motion.scale());
        if (motion.shine() >= 0) {
            out.pushClip(x + 1, -h / 2 + 1, boxWidth - 2, h - 2);
            float at = x - 24 + (boxWidth + 24) * motion.shine();
            for (int i = 0; i < 6; i++) {
                // Steps of a slanted beam.
                out.fillRect(at + 12 - 2.4f * i, -h / 2 + i * h / 6, 9, h / 6, 0, 0x55FFFFFF);
            }
            out.popClip();
        }
        out.popTransform();
        rings(painter, fader, growth, age, still, box, room, motion.alpha());
        if (place.label() && motion.label() > 0) {
            fader.wrap(painter, motion.alpha() * motion.label());
            label(out, moment.label() + " maxed", cx, place.bottom() + 4, 0xFFFFDC8A);
        }
    }

    private static final int CLIMB = 6;

    /** One block for each stretch of the way, in its colour. */
    private static void climb(Painter out, MomentMotion.Peak motion, float cx, float cy, float scale) {
        for (int i = 0; i < CLIMB; i++) {
            float lit = Math.clamp(motion.lit() * CLIMB - i, 0f, 1f);
            if (lit <= 0) {
                continue;
            }
            int color = LevelGrowth.color((i + 0.5f) / CLIMB);
            float px = cx + (i - (CLIMB - 1) / 2f) * 17 * scale * (1 - motion.pull());
            float size = (9 + 0.8f * i) * scale * (1 + 0.5f * (1 - lit));
            float faint = lit * (1 - motion.box());
            out.radialLight(px, cy, size * 1.6f, size * 1.6f, Colors.withAlpha(color, Math.round(150 * faint)));
            block(out, px, cy, size, Colors.scaleAlpha(color, faint));
        }
    }

    /** A small block with a dark outline and light on its upper edge. */
    private static void block(Painter out, float cx, float cy, float size, int color) {
        float x = cx - size / 2;
        float y = cy - size / 2;
        out.fillRect(x - 1, y - 1, size + 2, size + 2, 0, Colors.scaleAlpha(KEY, (color >>> 24) / 255f));
        out.fillRect(x, y, size, size, 0, color);
        out.fillRect(x, y, size, 1, 0, Colors.mix(color, color & 0xFF000000 | 0xFFFFFF, 0.5f));
        out.fillRect(x, y + size - 1, size, 1, 0, Colors.mix(color, color & 0xFF000000, 0.4f));
    }

    /** The box in the colour of its level, in the look's own way of drawing a card. */
    private static void box(Painter out, Theme theme, LevelGrowth growth, float x, float y, float w, float h) {
        if (!Surfaces.hudBlocky(theme)) {
            out.fillRect(x, y, w, h, 0, 0xB0000000);
            out.strokeRect(x, y, w, h, 1, 0, Colors.withAlpha(growth.color(), Math.round(255 * growth.heat())));
            return;
        }
        // Gold over blue would be mud: toward the highest level the shade gets warm.
        int shade = Colors.mix(NIGHT, 0xFF4E2300, Math.max(0, growth.heat() - 0.7f) / 0.3f);
        int top = Colors.mix(growth.color(), shade, growth.peak() ? 0.12f : 0.45f - 0.2f * growth.heat());
        int bottom = Colors.mix(growth.color(), shade, growth.peak() ? 0.55f : 0.74f - 0.12f * growth.heat());
        out.fillRect(x - 1, y + h + 1, w + 2, 3, 0, 0x7005061A);
        if (Surfaces.pixel(theme)) {
            out.fillRect(x, y, w, h, 0, Colors.mix(top, bottom, 0.5f));
        } else {
            out.fillGradient(x, y, w, h, 0, top, Colors.mix(top, bottom, 0.5f), 0.5f, bottom);
            out.grain(x, y, w, h, 0, theme.number(ThemeTokens.GRAIN_RAISED, 0) / 1000f);
        }
        Surfaces.bevel(out, x, y, w, h, false, Colors.mix(growth.color(), WHITE, 0.2f), 0x77000000);
        out.strokeRect(x - 1, y - 1, w + 2, h + 2, 1, 0, KEY);
    }

    /** The levels the setup tour shows, one after the other, so that the way up can be seen. */
    private static final int[] SAMPLES = {12, 25, 40, 59, 60};
    private static final Moment SAMPLE_HIT = new Moment(Kind.BEST_HIT, "Your best hit", "", "12.3M");

    /** Sample {@code i} of a new level, for the setup tour; they go round. */
    public static Moment sampleLevel(int i) {
        return farming(SAMPLES[Math.floorMod(i, SAMPLES.length)]);
    }

    private static Moment farming(int level) {
        return new Moment(Kind.LEVEL_UP, "Farming", Integer.toString(level - 1), Integer.toString(level), level, 60);
    }

    /**
     * A new level as it plays, for the setup tour.
     *
     * @param age how long it has been playing, in ms
     * @param ceiling the top of what stands above the hotbar
     */
    public static void sampleLevel(Painter out, Theme theme, Moment moment, double age, boolean still, int width, int height,
            float ceiling) {
        level(out, new AlphaPainter(), theme, moment, LevelGrowth.of(moment.level(), moment.top()), age, still, width, height,
                ceiling, null);
    }

    /** A best hit as it lands, for the setup tour. */
    public static void sampleHit(Painter out, double age, boolean still, int width, int height) {
        hit(out, new AlphaPainter(), SAMPLE_HIT, MomentMotion.heavy(age, still), width, height);
    }

    /** Draws it and returns where its number stands. */
    private static Rect hit(Painter painter, AlphaPainter fader, Moment moment, MomentMotion.Heavy motion, int width,
            int height) {
        Digits digits = Digits.of(UiFonts.smooth() ? 38 : 27);
        float number = digits.width(moment.after());
        float size = MomentPlace.hitScale(width, number);
        float left = MomentPlace.hitLeft(width, number);
        float shown = number * size;
        // The words stand 8 over the middle of the screen, the number on them.
        float words = height / 2f - 8;
        float foot = words - 13;
        Rect place = new Rect(left, foot - digits.height() * size, shown, digits.height() * size);
        Painter out = fader.wrap(painter, motion.alpha());
        if (motion.burst() >= 0) {
            fader.wrap(painter, 1 - motion.burst());
            float cx = left + shown / 2;
            float cy = foot - digits.height() * size * 0.4f;
            for (int i = 0; i < PIXELS; i++) {
                double angle = i * 2.39996; // the golden angle: even all around, in no visible order
                float reach = 0.55f + 0.45f * ((i * 7) % PIXELS) / (PIXELS - 1f);
                float px = cx + (float) Math.cos(angle) * 62 * reach * motion.burst();
                float py = cy + (float) Math.sin(angle) * 34 * reach * motion.burst();
                float s = 2 + i % 3;
                if (px > width / 2f + MomentPlace.CLEAR) {
                    out.fillRect(px - s / 2, py - s / 2, s, s, 0, Colors.mix(GOLD, WHITE, (i % 4) * 0.2f));
                }
            }
            fader.wrap(painter, motion.alpha());
        }
        // It comes down from the upper right, so its left edge never crosses the crosshair.
        out.pushTransform(left, foot + motion.dy(), size * motion.scale());
        digits.draw(out, moment.after(), 0, -digits.height(), Colors.mix(GOLD, WHITE, 0.45f), size * motion.scale());
        out.popTransform();
        if (motion.label() > 0) {
            fader.wrap(painter, motion.alpha() * motion.label());
            // Under a short number the words are the wider ones: they keep off the crosshair too.
            float half = MEASURE.width(moment.label(), TextStyle.CARD_TITLE) / 2;
            label(out, moment.label(), Math.max(left + shown / 2, width / 2f + MomentPlace.CLEAR + half), words - 9, Colors.mix(GOLD, WHITE, 0.25f));
        }
        return place;
    }

    private static void label(Painter out, String text, float centerX, float y, int color) {
        float w = MEASURE.width(text, TextStyle.CARD_TITLE);
        out.text(text, Math.round(centerX - w / 2), Math.round(y), TextStyle.CARD_TITLE, color, TextShadow.OUTLINE);
    }

    /**
     * Large digits with a dark outline: the largest cut of our font drawn larger still, or the game's own font in
     * whole steps. {@code height} is the digits themselves, without the line's air.
     */
    private record Digits(TextStyle style, float scale, float height) {
        private static final TextStyle GAME = new TextStyle(TextStyle.Weight.REGULAR, 9);

        static Digits of(float size) {
            return UiFonts.smooth()
                    ? new Digits(TextStyle.DISPLAY, size / 20f, 0.7f * size)
                    : new Digits(GAME, Math.round(size / 9), 7 * Math.round(size / 9f));
        }

        static Digits of(LevelGrowth growth) {
            return UiFonts.smooth() ? of(growth.size()) : new Digits(GAME, growth.pixelSteps(), 7 * growth.pixelSteps());
        }

        float width(String text) {
            return MEASURE.width(text, style) * scale;
        }

        /** With the top of the digits at {@code y}; {@code outer} is the scale of everything around them. */
        void draw(Painter out, String text, float x, float y, int color, float outer) {
            float line = 7;
            if (UiFonts.smooth()) {
                // The game sets every font's foot 7 of the font's own units down, and the painter picks the font by
                // the final size: without this the number would jump while it grows.
                int raster = UiFonts.closestRaster(style.size(), UiFonts.guiScale() * outer * scale)[0];
                line = foot(style.size(), raster);
            }
            out.pushTransform(x, y + height - line * scale, scale);
            float step = 1 / scale;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx != 0 || dy != 0) {
                        out.text(text, dx * step, dy * step, style, KEY, TextShadow.NONE);
                    }
                }
            }
            out.text(text, 0, 0, style, color, TextShadow.NONE);
            out.popTransform();
        }
    }

    /** How far under its origin a text of this size stands, drawn from a font generated at {@code raster}. */
    private static float foot(float size, int raster) {
        return 7 * size / raster;
    }

    /** Frames with a moment on them so far, for the game test. */
    public static long frames() {
        return frames;
    }

    /** Where the last moment's number stood, for the game test. */
    public static Rect lastPlace() {
        return last;
    }
}
