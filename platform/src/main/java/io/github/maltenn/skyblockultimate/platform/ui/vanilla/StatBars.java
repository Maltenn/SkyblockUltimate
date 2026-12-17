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
 * <p>Round 6 (Marc: "too bright and cartoony and aren't textured"): each bar is a recessed dark
 * track in a near-black bezel with nearly square corners and a one-device-pixel rim; the fill is a
 * deep, slightly desaturated crimson or blue lit from above, with grain, a faint diagonal weave, a
 * glassy top half and crisp light and dark edge lines. A hit flashes the fill a little and leaves a
 * pale ghost trail that holds {@link #HOLD_NANOS} (restarting on every new hit) and then drains; a
 * rise sends a soft shimmer across the fill; under 30 % health the bar breathes a muted red glow on
 * a 1.2 s cycle and its number turns pale red. Health over its maximum (absorption) is a gold band
 * at the end of the same bar with a gold rim; overflow mana is an accent line on top of the mana bar
 * with {@code +N} after it. Reduce motion freezes every effect. The numbers are Semibold 8, white,
 * with a crisp one-device-pixel dark outline and a soft shadow. Client thread only.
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
    /** The numbers: Semibold 8 (round 6, Marc: smaller, but outlined so they read on anything). */
    private static final TextStyle VALUE = new TextStyle(TextStyle.Weight.SEMIBOLD, 8);
    /** The outline's eight one-device-pixel steps. */
    private static final float[][] RING = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    /**
     * The fills, top, middle and bottom stops (round 6, Marc: "too bright and cartoony"): deep,
     * a little desaturated, lit from above; their own colours, not the theme's pastel status tones.
     */
    private static final int[] HEALTH_TONE = {0xFFAE3A47, 0xFF86222F, 0xFF551420};
    private static final int[] MANA_TONE = {0xFF4C78C8, 0xFF2E539E, 0xFF1B3166};
    private static final int[] GOLD_TONE = {0xFFC9A04E, 0xFFA27A2E, 0xFF6B4C18};
    /** Nearly square corners (round 6: the round capsule read as cartoony). */
    private static final float RADIUS = 1.5f;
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

    /** One bar with its top left at ({@code x}, {@code y}): state, track, fills, effects, numbers. */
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

        int[] tone = bar.health ? HEALTH_TONE : MANA_TONE;
        int[] goldTone = GOLD_TONE;
        float px = 1f / UiFonts.guiScale();
        float r = RADIUS;

        // Ground shadow, and the low-health glow breathing softly around the bar.
        painter.shadow(x, y + 1, ROW_W, ROW_H, r, 3, 1, 0x60000000);
        if (low) {
            int glow = Colors.withAlpha(tone[0], Math.round(255 * (0.16f + 0.30f * pulse) * Math.min(1, 1.3f - ratio)));
            painter.shadow(x - 1, y - 1, ROW_W + 2, ROW_H + 2, r + 1, 5, 0, glow);
        }
        // The frame: a near-black bezel, then the recessed track, darkest at the top (inner shadow).
        painter.fillRect(x - 1, y - 1, ROW_W + 2, ROW_H + 2, r + 1, 0xF205060D);
        painter.fillGradient(x, y, ROW_W, ROW_H, r, 0xFF05060C, 0xFF0A0B17, 0.55f, 0xFF121427);
        painter.grain(x, y, ROW_W, ROW_H, r, 0.05f);

        float ix = x + 1;
        float iy = y + 1;
        float iw = ROW_W - 2;
        float ih = ROW_H - 2;
        float ir = Math.max(0, r - 1);
        float minW = Math.max(2, 2 * ir);
        if (bar.trail > bar.shown + 0.002f) {
            float tw = Math.max(minW, iw * bar.trail);
            // A pale, muted ghost of the fill: reads as "just lost" without a bright flash.
            int trail = bar.health ? 0xFFD9B4A6 : 0xFFAABDE4;
            painter.fillGradient(ix, iy, tw, ih, ir, Colors.withAlpha(trail, 0xB8), Colors.withAlpha(trail, 0xA0), 0.5f,
                    Colors.withAlpha(Colors.mix(trail, 0xFF000000, 0.4f), 0xA0));
        }
        if (bar.shown > 0.001f) {
            float fw = Math.max(minW, iw * bar.shown);
            float brighten = 0.30f * flash + 0.12f * pulse;
            float maxLine = over ? iw * (max / (float) capacity) : fw;
            if (over) {
                fill(painter, ix, iy, fw, ih, ir, goldTone, brighten);
                painter.pushClip(ix, iy, maxLine, ih);
                fill(painter, ix, iy, fw, ih, ir, tone, brighten);
                painter.popClip();
            } else {
                fill(painter, ix, iy, fw, ih, ir, tone, brighten);
            }
            texture(painter, ix, iy, fw, ih, ir, px);
            if (over) {
                // A light seam where the maximum is.
                painter.fillRect(ix + maxLine, iy, px, ih, 0, 0xB0FFE7B0);
            }
            // The leading edge: one device pixel of light where the fill ends.
            if (fw < iw - 0.5f) {
                painter.fillRect(ix + fw - px, iy + 1, px, ih - 2, 0, 0x50FFFFFF);
            }
            if (motion) {
                painter.pushClip(ix, iy, fw, ih);
                // A slow light sweep every eight seconds: ambient, barely there.
                double t = time % 8.0;
                if (t < 1.4) {
                    float sx = (float) (t / 1.4) * (fw + 20) - 10;
                    painter.fillHorizontalGradient(ix + sx - 8, iy, 16, ih, 0, 0x00FFFFFF, 0x1CFFFFFF, 0.5f,
                            0x00FFFFFF);
                }
                // Regen: a soft shimmer runs across the fill once.
                if (shimmer >= 0) {
                    float sx = shimmer * (fw + 24) - 12;
                    int peak = Colors.withAlpha(0xFFFFFF, Math.round(0x58 * bar.shimmerStrength * (1 - shimmer * 0.5f)));
                    painter.fillHorizontalGradient(ix + sx - 12, iy, 24, ih, 0, 0x00FFFFFF, peak, 0.5f, 0x00FFFFFF);
                }
                painter.popClip();
            }
        }
        // The rim: one crisp device pixel, gold past the maximum, a muted red when low.
        int rim = over ? 0xB0C9A35A : 0x704A5088;
        if (low) {
            rim = Colors.withAlpha(Colors.mix(0xFF4A5088, tone[0], 0.5f + 0.5f * pulse), Math.round(0x80 + 0x50 * pulse));
        }
        painter.strokeRect(x, y, ROW_W, ROW_H, px, r, rim);

        // Overflow mana: an accent line on top of the bar as long as overflow over maximum.
        if (!bar.health && extra > 0) {
            float ow = Math.max(3, ROW_W * Math.min(1f, extra / (float) max));
            int start = theme.color(ThemeTokens.ACCENT_START);
            int end = theme.color(ThemeTokens.ACCENT_END);
            painter.shadow(x, y - 3, ow, 2, 1, 3, 0, Colors.withAlpha(end, 0x70));
            painter.fillHorizontalGradient(x, y - 3, ow, 2, 1, start, Colors.mix(start, end, 0.5f), 0.5f, end);
        }
        numbers(painter, theme, bar, value, max, extra, x, y, low, over);
    }

    /**
     * The fill's surface: fine grain, a faint diagonal weave, a glassy highlight over the top half,
     * a crisp light line along the top and a dark one along the bottom.
     */
    private static void texture(MinecraftPainter painter, float x, float y, float w, float h, float r, float px) {
        painter.grain(x, y, w, h, r, 0.10f);
        painter.hatch(x + r, y, Math.max(0, w - 2 * r), h, 2.5f, px, 0x24000000);
        painter.fillGradient(x, y, w, h * 0.5f, r, 0x2CFFFFFF, 0x12FFFFFF, 0.6f, 0x04FFFFFF);
        painter.fillRect(x + r, y, Math.max(0, w - 2 * r), px, 0, 0x60FFFFFF);
        painter.fillRect(x + r, y + h - px, Math.max(0, w - 2 * r), px, 0, 0x60000000);
    }

    /** One fill: the tone's three stops top to bottom, brightened a little for a hit or a pulse. */
    private static void fill(MinecraftPainter painter, float x, float y, float w, float h, float radius, int[] tone,
            float brighten) {
        int top = tone[0];
        int mid = tone[1];
        int bottom = tone[2];
        if (brighten > 0) {
            float k = Math.min(0.5f, brighten);
            top = Colors.mix(top, 0xFFFFFFFF, k);
            mid = Colors.mix(mid, 0xFFFFFFFF, k);
            bottom = Colors.mix(bottom, 0xFFFFFFFF, k * 0.6f);
        }
        painter.fillGradient(x, y, w, h, radius, top, mid, 0.45f, bottom);
    }

    /**
     * The numbers, centred: the value in white, {@code /max} dimmer; overflow mana as {@code +N}
     * after the bar in the accent text colour. Full numbers when they fit, else {@code 12.4k}.
     */
    private static void numbers(MinecraftPainter painter, Theme theme, Bar bar, long value, long max, long extra,
            float x, float y, boolean low, boolean over) {
        String v = String.format(Locale.ROOT, "%,d", value);
        String m = "/" + String.format(Locale.ROOT, "%,d", max);
        TextStyle style = VALUE;
        if (MEASURE.width(v + m, style) > ROW_W - 8) {
            v = compact(value);
            m = "/" + compact(max);
        }
        float mw = MEASURE.width(m, style);
        // Measured together, so "/max" sits right after the value with no rounding gap.
        float total = MEASURE.width(v + m, style);
        float tx = Math.round(x + (ROW_W - total) / 2f);
        float mx = tx + total - mw;
        float ty = textTop(y, style);
        int color = over ? 0xFFFFE9BF : low ? 0xFFFFD6DC : 0xFFF6F7FC;
        strong(painter, v, tx, ty, style, color);
        strong(painter, m, mx, ty, style, Colors.mix(color, 0xFF8E93B8, 0.45f));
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

    /**
     * Text with a crisp one-device-pixel dark outline and a soft drop shadow under it: readable
     * over the fill, the trail, the empty track and whatever the world shows behind the bar.
     */
    private static void strong(MinecraftPainter painter, String text, float x, float y, TextStyle style, int color) {
        if (!UiFonts.smooth()) {
            painter.text(text, x, y, style, color, TextShadow.OUTLINE);
            return;
        }
        float px = 1f / UiFonts.guiScale();
        int alpha = color >>> 24;
        // The soft shadow: two faint copies below, the lower one fainter.
        painter.text(text, x, y + 2 * px, style, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.55f)),
                TextShadow.NONE);
        painter.text(text, x + px, y + 3 * px, style, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.3f)),
                TextShadow.NONE);
        int dark = Colors.withAlpha(0xFF04050B, Math.round(alpha * 0.92f));
        for (float[] step : RING) {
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
