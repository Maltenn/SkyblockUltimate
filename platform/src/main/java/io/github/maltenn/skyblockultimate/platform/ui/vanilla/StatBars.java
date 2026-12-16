package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Health and mana in SkyBlock (Marc, rounds 4 and 5: "No not orb sorry i wanted a bar"): the hearts
 * become the health bar and the hunger row the mana bar, in the Sleek direction of
 * mocks/r4-bars.html (research/ui-overhaul/round4-mmo-bars.md). Defence is gone entirely: its action
 * bar segment is taken out and the armour row is hidden. The values come from the action bar (the
 * {@code actionbar.*} patterns); while a stat was read in the last {@link #FRESH_MS} its segment
 * leaves the action bar text and our bar takes the vanilla row's place. A stat that was not read,
 * anywhere outside SkyBlock, with the setting off (the Lite and Classic looks) or after an error,
 * leaves the game's own row.
 *
 * <p>Each bar is a sunken capsule with the fill lit from above, a top sheen and a slow light sweep;
 * a hit flashes the fill and leaves a warm trail that holds {@link #HOLD_NANOS} (restarting on
 * every new hit) and then drains; a rise sends a bright shimmer across the fill; under 30 % health
 * the bar breathes a red glow on a 1.2 s cycle and its number turns pale red. Health over its
 * maximum (absorption) is a gold band at the end of the same bar with a gold edge; overflow mana is
 * an accent line on top of the mana bar with {@code +N} after it. Reduce motion freezes every
 * effect. The numbers are Semibold 10, white, with a dark two-pixel outline and a drop shadow.
 * Client thread only.
 */
public final class StatBars {
    /** A stat older than this is not drawn, and the vanilla row comes back. */
    static final long FRESH_MS = 3000;
    /** The bars: as wide as the vanilla rows (ten 8 px icons plus one), 11 high, bottom on the rows' bottom. */
    static final int ROW_W = 81;
    static final int ROW_H = 11;
    /** Distance from the screen's bottom to the bars' top (the vanilla rows' bottom is 30 up). */
    static final int ROW_Y = 41;
    /** A hit's trail holds this long before it drains; every new hit restarts the hold. */
    static final long HOLD_NANOS = 400_000_000L;
    private static final long FLASH_NANOS = 110_000_000L;
    private static final long SHIMMER_NANOS = 700_000_000L;
    private static final TextStyle VALUE = new TextStyle(TextStyle.Weight.SEMIBOLD, 10);
    private static final TextStyle SMALL = new TextStyle(TextStyle.Weight.SEMIBOLD, 9);
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static PatternCatalog patterns;
    private static Supplier<GameContext> context = () -> null;
    private static Clock clock = System::currentTimeMillis;

    private static long health = -1;
    private static long maxHealth;
    private static long healthAt;
    private static long mana = -1;
    private static long maxMana;
    private static long overflow;
    private static long manaAt;
    private static long defense = -1;

    private static long healthFrames;
    private static long manaFrames;
    private static long armorHidden;
    private static final Bar HEALTH = new Bar(true);
    private static final Bar MANA = new Bar(false);

    private static String lastPlainIn;
    private static ActionBarState.Stats lastStats = ActionBarState.Stats.NONE;

    /** Milliseconds now; the game test can hold time still. */
    interface Clock {
        long now();
    }

    /** One bar's animation state. */
    static final class Bar {
        final boolean health;
        float shown = Float.NaN;
        float trail = Float.NaN;
        long last = -1;
        long holdUntil;
        long flashUntil;
        long shimmerUntil;
        float shimmerStrength;
        long lastNanos;
        int hits;

        Bar(boolean health) {
            this.health = health;
        }

        void reset() {
            shown = Float.NaN;
            trail = Float.NaN;
            last = -1;
            holdUntil = 0;
            flashUntil = 0;
            shimmerUntil = 0;
            lastNanos = 0;
        }
    }

    private StatBars() {
    }

    /** The patterns that read the action bar (the session's, so data-repo overrides apply) and where the player is. */
    public static void setSource(PatternCatalog catalog, Supplier<GameContext> where) {
        patterns = catalog;
        context = where;
    }

    /** Whether bars may replace vanilla rows now: setting on, our look on, in SkyBlock. */
    static boolean on() {
        if (patterns == null || !ChatStyle.actionBarOn() || !VanillaStyle.on(VanillaStyle.Area.ACTION_BAR)
                || !ChatStyle.barsSetting()) {
            return false;
        }
        GameContext where = context.get();
        return where != null && where.onSkyblock();
    }

    /**
     * The action bar arrives for a frame: reads its stats and returns the message without the
     * segments our bars now show, or the message unchanged. {@code null} when nothing is left.
     */
    public static Component actionBar(Component message) {
        if (message == null || !on()) {
            return message;
        }
        try {
            FormattedCharSequence text = message.getVisualOrderText();
            String plain = StyledText.plain(text);
            ActionBarState.Stats stats = plain.equals(lastPlainIn) ? lastStats : ActionBarState.stats(patterns, plain);
            lastPlainIn = plain;
            lastStats = stats;
            if (stats.spans().isEmpty()) {
                return message;
            }
            long now = clock.now();
            if (stats.hasHealth()) {
                health = stats.health();
                maxHealth = stats.maxHealth();
                healthAt = now;
            }
            if (stats.hasMana()) {
                mana = stats.mana();
                maxMana = stats.maxMana();
                overflow = Math.max(0, stats.overflowMana());
                manaAt = now;
            }
            if (stats.hasDefense()) {
                defense = stats.defense();
            }
            return without(text, plain, stats);
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return message;
        }
    }

    /** {@code text} without the stat spans; {@code null} when only spaces are left. */
    private static Component without(FormattedCharSequence text, String plain, ActionBarState.Stats stats) {
        boolean[] drop = new boolean[plain.length()];
        for (ActionBarState.Span span : stats.spans()) {
            for (int i = span.start(); i < span.end() && i < drop.length; i++) {
                drop[i] = true;
            }
        }
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        Style[] current = {null};
        int[] at = {0};
        boolean[] any = {false};
        text.accept((index, style, codepoint) -> {
            int i = at[0];
            at[0] += Character.charCount(codepoint);
            if (i < drop.length && drop[i]) {
                return true;
            }
            if (current[0] != null && !style.equals(current[0])) {
                out.append(Component.literal(run.toString()).setStyle(current[0]));
                run.setLength(0);
            }
            current[0] = style;
            run.appendCodePoint(codepoint);
            any[0] |= !Character.isWhitespace(codepoint);
            return true;
        });
        if (!any[0]) {
            return null;
        }
        out.append(Component.literal(run.toString()).setStyle(current[0]));
        return out;
    }

    private static boolean fresh(long at, long value) {
        return value >= 0 && clock.now() - at <= FRESH_MS;
    }

    /** Whether the health bar replaces the hearts now. */
    public static boolean healthOn() {
        return on() && fresh(healthAt, health);
    }

    public static boolean manaOn() {
        return on() && fresh(manaAt, mana);
    }

    /** Draws the health bar where the hearts are; {@code false} for the game's hearts. */
    public static boolean drawHealth(GuiGraphicsExtractor graphics) {
        if (!healthOn()) {
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            draw(painter, VanillaStyle.theme(), HEALTH, health, maxHealth, 0,
                    graphics.guiWidth() / 2f - 91, graphics.guiHeight() - ROW_Y, motion());
            healthFrames++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** Draws the mana bar where the hunger row is; {@code false} for the game's food row. */
    public static boolean drawMana(GuiGraphicsExtractor graphics) {
        if (!manaOn()) {
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            draw(painter, VanillaStyle.theme(), MANA, mana, maxMana, overflow,
                    graphics.guiWidth() / 2f + 10, graphics.guiHeight() - ROW_Y, motion());
            manaFrames++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /**
     * Hides the armour row in SkyBlock (round 5, Marc: no armour or defence at all); {@code false}
     * leaves the game's row (outside SkyBlock, the Lite and Classic looks, setting off).
     */
    public static boolean hideArmor() {
        if (!on()) {
            return false;
        }
        armorHidden++;
        return true;
    }

    /** One bar with its top left at ({@code x}, {@code y}): state, capsule, fills, effects, numbers. */
    static void draw(MinecraftPainter painter, Theme theme, Bar bar, long rawValue, long rawMax, long extra,
            float x, float y, boolean motion) {
        long now = System.nanoTime();
        float dt = bar.lastNanos == 0 ? 1 : Math.min(0.1f, (now - bar.lastNanos) / 1e9f);
        bar.lastNanos = now;
        double time = now / 1e9;

        long max = Math.max(1, rawMax);
        long value = Math.max(0, rawValue);
        long capacity = bar.health ? Math.max(value, max) : max;
        float level = Math.min(1f, value / (float) capacity);
        float ratio = value / (float) max;
        boolean over = bar.health && value > max;

        // A change: a drop holds a trail (health always, mana only for a real spend) and every new
        // hit restarts the hold; a rise shimmers (health always, mana only for a real refill).
        if (bar.last >= 0 && value != bar.last) {
            float change = (value - bar.last) / (float) max;
            if (change < 0 && (bar.health || change < -0.08f)) {
                bar.holdUntil = now + HOLD_NANOS;
                bar.flashUntil = bar.health ? now + FLASH_NANOS : bar.flashUntil;
                bar.hits++;
            } else if (change > 0 && (bar.health || change > 0.05f)) {
                bar.shimmerUntil = now + SHIMMER_NANOS;
                bar.shimmerStrength = Math.min(1f, 0.45f + change * 4);
            }
        }
        bar.last = value;
        bar.shown = ease(bar.shown, level, dt, 12, motion);
        if (Float.isNaN(bar.trail) || bar.trail < bar.shown || !motion) {
            bar.trail = bar.shown;
        } else if (now >= bar.holdUntil) {
            bar.trail += (bar.shown - bar.trail) * (1 - (float) Math.exp(-dt * 3.5));
            if (bar.trail - bar.shown < 0.002f) {
                bar.trail = bar.shown;
            }
        }
        float flash = motion && now < bar.flashUntil ? (bar.flashUntil - now) / (float) FLASH_NANOS : 0;
        float shimmer = motion && now < bar.shimmerUntil
                ? 1 - (bar.shimmerUntil - now) / (float) SHIMMER_NANOS : -1;
        boolean low = bar.health && ratio < 0.3f;
        float pulse = !low ? 0 : motion ? 0.5f + 0.5f * (float) Math.sin(time * 2 * Math.PI / 1.2) : 0.6f;

        int base = theme.color(bar.health ? ThemeTokens.DANGER : ThemeTokens.INFO);
        int gold = theme.color(ThemeTokens.WARNING);
        float r = ROW_H / 2f;

        // Ground shadow, and the low-health glow breathing around the capsule.
        painter.shadow(x, y + 1, ROW_W, ROW_H, r, 3, 1, 0x70000000);
        if (low) {
            int glow = Colors.withAlpha(base, Math.round(255 * (0.30f + 0.60f * pulse) * Math.min(1, 1.3f - ratio)));
            painter.shadow(x - 1, y - 1, ROW_W + 2, ROW_H + 2, r + 1, 6, 0, glow);
        }
        // The capsule: a near-black bezel, then the sunken well, darker at the top (inner shadow).
        painter.fillRect(x - 1, y - 1, ROW_W + 2, ROW_H + 2, r + 1, 0xE8070814);
        painter.fillGradient(x, y, ROW_W, ROW_H, r, 0xFF07081A, 0xFF0B0C1D, 0.5f, 0xFF10122A);

        float ix = x + 1;
        float iy = y + 1;
        float iw = ROW_W - 2;
        float ih = ROW_H - 2;
        float ir = ih / 2f;
        float minW = ih;
        if (bar.trail > bar.shown + 0.002f) {
            float tw = Math.max(minW, iw * bar.trail);
            int warm = bar.health ? 0xFFFFF6E8 : 0xFFEAF7FF;
            int warmLow = bar.health ? 0xFFFFE2C2 : 0xFFCDEAFF;
            painter.fillGradient(ix, iy, tw, ih, ir, warm, warm, 0.5f, warmLow);
        }
        if (bar.shown > 0.001f) {
            float fw = Math.max(minW, iw * bar.shown);
            float brighten = 0.45f * flash + 0.22f * pulse;
            float maxLine = over ? iw * (max / (float) capacity) : fw;
            if (over) {
                fill(painter, ix, iy, fw, ih, ir, gold, brighten);
                painter.pushClip(ix, iy, maxLine, ih);
                fill(painter, ix, iy, fw, ih, ir, base, brighten);
                painter.popClip();
                // A light seam where the maximum is.
                painter.fillRect(ix + maxLine, iy, 1, ih, 0, 0x90FFFFFF);
            } else {
                fill(painter, ix, iy, fw, ih, ir, base, brighten);
            }
            // The sheen: a thin light line along the top of the fill.
            painter.fillRect(ix + ir - 1, iy + 0.5f, Math.max(0, fw - 2 * (ir - 1)), 1, 0.5f, 0x70FFFFFF);
            if (motion) {
                painter.pushClip(ix, iy, fw, ih);
                // A slow light sweep every six seconds: ambient, not busy.
                double t = time % 6.0;
                if (t < 1.2) {
                    float sx = (float) (t / 1.2) * (fw + 20) - 10;
                    painter.fillHorizontalGradient(ix + sx - 8, iy, 16, ih, 0, 0x00FFFFFF, 0x38FFFFFF, 0.5f,
                            0x00FFFFFF);
                }
                // Regen: a bright shimmer runs across the fill once.
                if (shimmer >= 0) {
                    float sx = shimmer * (fw + 24) - 12;
                    int peak = Colors.withAlpha(0xFFFFFF, Math.round(0xA0 * bar.shimmerStrength * (1 - shimmer * 0.5f)));
                    painter.fillHorizontalGradient(ix + sx - 12, iy, 24, ih, 0, 0x00FFFFFF, peak, 0.5f, 0x00FFFFFF);
                }
                painter.popClip();
            }
        }
        // Inner rim: a faint light line round the well, gold past the maximum, red when low.
        int rim = over ? Colors.withAlpha(gold, 0xD0) : 0x50363C78;
        if (low) {
            rim = Colors.withAlpha(Colors.mix(0xFF363C78, base | 0xFF000000, 0.5f + 0.5f * pulse),
                    Math.round(0x90 + 0x60 * pulse));
        }
        painter.strokeRect(x, y, ROW_W, ROW_H, 1, r, rim);

        // Overflow mana: an accent line on top of the bar as long as overflow over maximum.
        if (!bar.health && extra > 0) {
            float ow = Math.max(3, ROW_W * Math.min(1f, extra / (float) max));
            int start = theme.color(ThemeTokens.ACCENT_START);
            int end = theme.color(ThemeTokens.ACCENT_END);
            painter.shadow(x, y - 3, ow, 2, 1, 3, 0, Colors.withAlpha(end, 0x90));
            painter.fillHorizontalGradient(x, y - 3, ow, 2, 1, start, Colors.mix(start, end, 0.5f), 0.5f, end);
        }
        numbers(painter, theme, bar, value, max, extra, x, y, low, over);
    }

    /** One fill: the colour lit from above (lighter top, darker bottom), brightened for a hit or a pulse. */
    private static void fill(MinecraftPainter painter, float x, float y, float w, float h, float radius, int color,
            float brighten) {
        int c = brighten > 0 ? Colors.mix(color | 0xFF000000, 0xFFFFFFFF, Math.min(0.6f, brighten)) : color | 0xFF000000;
        int top = Colors.mix(c, 0xFFFFFFFF, 0.38f);
        int bottom = Colors.mix(c, 0xFF000000, 0.25f);
        painter.fillGradient(x, y, w, h, radius, top, c, 0.45f, bottom);
    }

    /**
     * The numbers, centred: the value in white, {@code /max} a little dimmer; overflow mana as
     * {@code +N} after the bar in the accent text colour. Full numbers when they fit, else
     * {@code 12.4k}.
     */
    private static void numbers(MinecraftPainter painter, Theme theme, Bar bar, long value, long max, long extra,
            float x, float y, boolean low, boolean over) {
        String v = String.format(Locale.ROOT, "%,d", value);
        String m = "/" + String.format(Locale.ROOT, "%,d", max);
        TextStyle style = VALUE;
        float vw = MEASURE.width(v, style);
        float mw = MEASURE.width(m, style);
        if (vw + mw > ROW_W - 8) {
            v = compact(value);
            m = "/" + compact(max);
            vw = MEASURE.width(v, style);
            mw = MEASURE.width(m, style);
        }
        if (vw + mw > ROW_W - 8) {
            style = SMALL;
            vw = MEASURE.width(v, style);
            mw = MEASURE.width(m, style);
        }
        float tx = Math.round(x + (ROW_W - vw - mw) / 2f);
        float ty = textTop(y, style);
        int color = over ? 0xFFFFE6B0 : low ? 0xFFFFD0D9 : 0xFFFFFFFF;
        strong(painter, v, tx, ty, style, color);
        strong(painter, m, tx + vw, ty, style, Colors.withAlpha(color, 0xD8));
        if (!bar.health && extra > 0) {
            strong(painter, "+" + compact(extra), x + ROW_W + 4, ty, style, theme.color(ThemeTokens.ACCENT_TEXT));
        }
    }

    /**
     * The text's top so its digits sit in the middle of the bar: Space Grotesk's digits are about
     * 0.7 of the size tall and start 0.025 of it below the line's top (measured in the game test).
     */
    private static float textTop(float y, TextStyle style) {
        if (!UiFonts.smooth()) {
            return y + 2;
        }
        float top = y + (ROW_H - 0.7f * style.size()) / 2f - 0.025f * style.size();
        return Math.round(top * UiFonts.guiScale()) / (float) UiFonts.guiScale();
    }

    /** Text with a two-pixel dark outline and a drop shadow: readable over red, blue, gold, the trail or empty well. */
    private static void strong(MinecraftPainter painter, String text, float x, float y, TextStyle style, int color) {
        if (!UiFonts.smooth()) {
            painter.text(text, x, y, style, color, TextShadow.OUTLINE);
            return;
        }
        float px = 1f / UiFonts.guiScale();
        int alpha = color >>> 24;
        int dark = Colors.withAlpha(0xFF070814, Math.round(alpha * 0.95f));
        painter.text(text, x + px, y + 2 * px, style, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.7f)),
                TextShadow.NONE);
        float[][] ring = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1},
                {-2, 0}, {2, 0}, {0, -2}, {0, 2}};
        for (float[] step : ring) {
            painter.text(text, x + step[0] * px, y + step[1] * px, style, dark, TextShadow.NONE);
        }
        painter.text(text, x, y, style, color, TextShadow.NONE);
    }

    /** {@code 2,450}, {@code 12.4k}, {@code 124k}, {@code 1.2M}. */
    static String compact(long value) {
        if (value < 10_000) {
            return String.format(Locale.ROOT, "%,d", value);
        }
        if (value < 100_000) {
            return String.format(Locale.ROOT, "%.1fk", Math.floor(value / 100.0) / 10);
        }
        if (value < 1_000_000) {
            return (value / 1000) + "k";
        }
        return String.format(Locale.ROOT, "%.1fM", Math.floor(value / 100_000.0) / 10);
    }

    private static boolean motion() {
        return VanillaStyle.host() != null && !VanillaStyle.host().clock().reducedMotion();
    }

    private static float ease(float shown, float target, float dt, float speed, boolean motion) {
        if (Float.isNaN(shown) || !motion) {
            return target;
        }
        float next = shown + (target - shown) * (1 - (float) Math.exp(-dt * speed));
        return Math.abs(target - next) < 0.001f ? target : next;
    }

    /** Clears read stats (the game test starts from nothing; leaving a server). */
    public static void reset() {
        health = -1;
        mana = -1;
        defense = -1;
        HEALTH.reset();
        MANA.reset();
        lastPlainIn = null;
        lastStats = ActionBarState.Stats.NONE;
    }

    /** Whether the health trail is holding or draining behind the fill now, for the game test. */
    public static boolean healthTrailShowing() {
        return HEALTH.trail > HEALTH.shown + 0.002f;
    }

    /** Hits the health bar has counted (each restarts the trail's hold), for the game test. */
    public static int healthHits() {
        return HEALTH.hits;
    }

    /** Frames drawn per bar and the last values, for the game test report. */
    public static String report() {
        return "health " + health + "/" + maxHealth + " (" + healthFrames + " frames), mana " + mana + "/" + maxMana
                + " +" + overflow + " (" + manaFrames + " frames), bars, defense " + defense
                + " read and hidden, armour row hidden " + armorHidden + " frames";
    }

    public static long healthFrames() {
        return healthFrames;
    }

    public static long manaFrames() {
        return manaFrames;
    }

    public static long armorHidden() {
        return armorHidden;
    }
}
