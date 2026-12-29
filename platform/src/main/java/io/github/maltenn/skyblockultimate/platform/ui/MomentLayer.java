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
 * Draws the moments of {@link MomentStage} over the HUD (round 17): a new level over the experience bar
 * ({@link LevelScene}), and the player's best hit landing beside the crosshair. Both last a few seconds, stay off the crosshair ({@link MomentPlace}) and take no input.
 */
public final class MomentLayer {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final Id LINE = Id.of("sbu.alert.line");
    private static final int GOLD = 0xFFFFC870;
    private static final int KEY = 0xFF05061A;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PIXELS = 16;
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
        Map<VanillaElement, Rect> parts = host.places(width, height);
        Rect action = parts.get(VanillaElement.ACTION_BAR);
        float ceiling = Math.min(height - 72, action == null ? height : action.y()) - 3;
        Rect line = host.runtime().onScreen(LINE) ? host.card(LINE) : null;
        if (line != null && line.y() > height / 2f) {
            ceiling = Math.min(ceiling, line.y() - 3);
        }
        Rect bar = VanillaMover.moved(VanillaElement.EXPERIENCE_BAR) ? parts.get(VanillaElement.EXPERIENCE_BAR) : null;
        last = LevelScene.draw(painter, fader, theme, host.kernel().settings().get(Looks.LEVEL_MOMENT), moment, age, still,
                width, height, ceiling, bar);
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
     * @param look which design: lift, band or crest
     * @param age how long it has been playing, in ms
     * @param ceiling the top of what stands above the hotbar
     */
    public static void sampleLevel(Painter out, Theme theme, String look, Moment moment, double age, boolean still, int width,
            int height, float ceiling) {
        LevelScene.draw(out, new AlphaPainter(), theme, look, moment, age, still, width, height, ceiling, null);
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
    record Digits(TextStyle style, float scale, float height) {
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
