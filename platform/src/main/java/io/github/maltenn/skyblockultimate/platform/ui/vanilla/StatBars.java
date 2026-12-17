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
 * <p>Round 7 (Marc: "still ugly and flow out of their borders or something is going on above mana,
 * and the text also looks weirdly placed"): a thin MMO gauge, {@link #BAR_H} gp high, with the
 * numbers above it, health from the bar's left edge and mana to its right edge. Everything sits
 * inside the hotbar's column and clears the XP bar by {@link #BAR_LIFT} gp; every edge is on the
 * device pixel grid. The frame is a one-device-pixel near-black outline with its corner pixels left
 * out, around a recessed indigo well; the fill is a deep, slightly desaturated crimson or blue lit
 * from above, with fine grain, a glassy top half and crisp light and dark edge lines (no pattern).
 * A hit flashes the fill a little and leaves a pale ghost trail that holds {@link #HOLD_NANOS}
 * (restarting on every new hit) and then drains; a rise sends a soft shimmer across the fill; under
 * 30 % health the well breathes a muted red on a 1.2 s cycle and the number turns pale red. Health
 * over its maximum (absorption) is a gold band at the end of the same bar; overflow mana is
 * {@code +N} in the accent text colour before the mana numbers. Reduce motion freezes every effect.
 * The numbers are Semibold 8 with a crisp one-device-pixel dark outline. Client thread only.
 */
public final class StatBars {
    /** A stat older than this is not drawn, and the vanilla row comes back. */
    static final long FRESH_MS = 3000;
    /** The bars: as wide as the vanilla rows (ten 8 px icons plus one), so both together span the hotbar. */
    static final int ROW_W = 81;
    /** The bar's height in gp: a thin gauge, the numbers ride above it. */
    static final int BAR_H = 4;
    /** The bar's bottom above the vanilla rows' bottom, so two gp of air stay above the XP bar. */
    static final int BAR_LIFT = 1;
    /** Air between the digits' bottom and the bar's top, in gp. */
    static final float NUMBER_GAP = 1.5f;
    /** Distance from the screen's bottom to the vanilla rows' bottom; the XP bar starts one below. */
    static final int ROWS_BOTTOM = 30;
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
                    graphics.guiWidth() / 2f - 91, graphics.guiHeight() - ROWS_BOTTOM, motion());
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
                    graphics.guiWidth() / 2f + 10, graphics.guiHeight() - ROWS_BOTTOM, motion());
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

    /** One bar from its left edge {@code x}, above the vanilla rows' bottom {@code bottom}: state, frame, fills, effects, numbers. */
    static void draw(MinecraftPainter painter, Theme theme, Bar bar, long rawValue, long rawMax, long extra,
            float x, float bottom, boolean motion) {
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
        float px = 1f / UiFonts.guiScale();
        float h = BAR_H;
        float top = snap(bottom - BAR_LIFT - h);
        float bx = snap(x);

        // The frame sits entirely inside the bar's own box: nothing spills past the hotbar's column.
        painter.shadow(bx, top + px, ROW_W, h, 0, 1.5f, 0, 0x38000000);
        frame(painter, bx, top, ROW_W, h, px, low, pulse, over);

        float ix = bx + px;
        float iy = top + px;
        float iw = ROW_W - 2 * px;
        float ih = h - 2 * px;
        painter.pushClip(ix, iy, iw, ih);
        if (bar.trail > bar.shown + 0.002f) {
            float tw = snap(iw * bar.trail);
            int trail = bar.health ? 0xFFC99A93 : 0xFF97AEDB;
            painter.fillGradient(ix, iy, tw, ih, 0, Colors.withAlpha(trail, 0xC0), Colors.withAlpha(trail, 0xA8), 0.5f,
                    Colors.withAlpha(Colors.mix(trail, 0xFF000000, 0.35f), 0xA8));
        }
        if (bar.shown > 0.001f) {
            float fw = Math.max(px * 2, snap(iw * bar.shown));
            float brighten = 0.28f * flash + 0.10f * pulse;
            if (over) {
                float maxLine = snap(iw * (max / (float) capacity));
                fill(painter, ix, iy, fw, ih, GOLD_TONE, brighten, px);
                painter.pushClip(ix, iy, maxLine, ih);
                fill(painter, ix, iy, fw, ih, tone, brighten, px);
                painter.popClip();
                painter.fillRect(ix + maxLine - px, iy, px, ih, 0, 0xC0FFE7B0);
            } else {
                fill(painter, ix, iy, fw, ih, tone, brighten, px);
            }
            // The leading edge: one device pixel of light where the fill ends.
            if (fw < iw - px) {
                painter.fillRect(ix + fw - px, iy, px, ih, 0, 0x66FFFFFF);
            }
            if (motion) {
                painter.pushClip(ix, iy, fw, ih);
                double t = time % 8.0;
                if (t < 1.4) {
                    float sx = (float) (t / 1.4) * (fw + 20) - 10;
                    painter.fillHorizontalGradient(ix + sx - 8, iy, 16, ih, 0, 0x00FFFFFF, 0x18FFFFFF, 0.5f,
                            0x00FFFFFF);
                }
                if (shimmer >= 0) {
                    float sx = shimmer * (fw + 24) - 12;
                    int peak = Colors.withAlpha(0xFFFFFF, Math.round(0x50 * bar.shimmerStrength * (1 - shimmer * 0.5f)));
                    painter.fillHorizontalGradient(ix + sx - 12, iy, 24, ih, 0, 0x00FFFFFF, peak, 0.5f, 0x00FFFFFF);
                }
                painter.popClip();
            }
        }
        painter.popClip();
        numbers(painter, theme, bar, value, max, extra, bx, top, low, over);
    }

    /** {@code v} on the device pixel grid. */
    private static float snap(float v) {
        int scale = UiFonts.guiScale();
        return Math.round(v * scale) / (float) scale;
    }

    /**
     * The frame inside the box: a one-device-pixel near-black outline with its corner pixels left
     * out (a crisp chamfer instead of an anti-aliased radius), a recessed indigo well darkest at the
     * top, and a faint indigo light along the outline's bottom edge.
     */
    private static void frame(MinecraftPainter painter, float x, float y, float w, float h, float px, boolean low,
            float pulse, boolean over) {
        int line = over ? 0xF03A2A10 : 0xF205060D;
        painter.fillRect(x + px, y, w - 2 * px, px, 0, line);
        painter.fillRect(x + px, y + h - px, w - 2 * px, px, 0, line);
        painter.fillRect(x, y + px, px, h - 2 * px, 0, line);
        painter.fillRect(x + w - px, y + px, px, h - 2 * px, 0, line);
        float ix = x + px;
        float iy = y + px;
        float iw = w - 2 * px;
        float ih = h - 2 * px;
        painter.fillGradient(ix, iy, iw, ih, 0, 0xF0080914, 0xF00D0F20, 0.5f, 0xF0161A33);
        if (low) {
            painter.fillRect(ix, iy, iw, ih, 0, Colors.withAlpha(0xFF6A1622, Math.round(0x30 + 0x50 * pulse)));
        }
        painter.grain(ix, iy, iw, ih, 0, 0.04f);
        // The well's lower lip catches a little light.
        painter.fillRect(ix, iy + ih - px, iw, px, 0, over ? 0x60E2B864 : 0x40525A9C);
    }

    /**
     * One fill: the tone's three stops top to bottom (brightened a little for a hit or a pulse),
     * fine grain, a soft glassy top half, a crisp light line along the top and a dark one along the
     * bottom. No pattern: the texture is in the grain and the light, not in stripes.
     */
    private static void fill(MinecraftPainter painter, float x, float y, float w, float h, int[] tone, float brighten,
            float px) {
        int top = tone[0];
        int mid = tone[1];
        int bottom = tone[2];
        if (brighten > 0) {
            float k = Math.min(0.5f, brighten);
            top = Colors.mix(top, 0xFFFFFFFF, k);
            mid = Colors.mix(mid, 0xFFFFFFFF, k);
            bottom = Colors.mix(bottom, 0xFFFFFFFF, k * 0.6f);
        }
        painter.fillGradient(x, y, w, h, 0, top, mid, 0.45f, bottom);
        painter.grain(x, y, w, h, 0, 0.08f);
        painter.fillGradient(x, y, w, h * 0.5f, 0, 0x22FFFFFF, 0x0CFFFFFF, 0.6f, 0x00FFFFFF);
        painter.fillRect(x, y, w, px, 0, 0x55FFFFFF);
        if (h > 4 * px) {
            painter.fillRect(x, y + h - px, w, px, 0, 0x55000000);
        }
    }

    /**
     * The numbers above the bar, MMO style: health from the bar's left edge, mana to its right edge,
     * so they never run outside the hotbar's column. The value in white, {@code /max} dimmer; overflow
     * mana is {@code +N} in the accent text colour before the mana numbers. The digits' bottom sits
     * {@link #NUMBER_GAP} above the bar, placed from the font's measured digit box, not its line box.
     * Full numbers when they fit, else {@code 12.4k}.
     */
    private static void numbers(MinecraftPainter painter, Theme theme, Bar bar, long value, long max, long extra,
            float x, float top, boolean low, boolean over) {
        TextStyle style = VALUE;
        String v = String.format(Locale.ROOT, "%,d", value);
        String m = "/" + String.format(Locale.ROOT, "%,d", max);
        String plus = !bar.health && extra > 0 ? "+" + compact(extra) : "";
        float gapPlus = plus.isEmpty() ? 0 : 3;
        float plusWidth = plus.isEmpty() ? 0 : MEASURE.width(plus, style) + gapPlus;
        if (MEASURE.width(v + m, style) + plusWidth > ROW_W - 2) {
            v = compact(value);
            m = "/" + compact(max);
        }
        // Measured together, so "/max" sits right after the value with no rounding gap.
        float total = MEASURE.width(v + m, style);
        float mw = MEASURE.width(m, style);
        boolean smooth = UiFonts.smooth();
        float digitBottom = top - NUMBER_GAP;
        float ty = snap(digitBottom - (smooth ? DIGIT_TOP + DIGIT_H : GAME_DIGIT_H) * style.size());
        float tx = bar.health ? snap(x + 1) : snap(x + ROW_W - 1 - total);
        int color = over ? 0xFFFFE9BF : low ? 0xFFFFD6DC : 0xFFF6F7FC;
        strong(painter, v, tx, ty, style, color);
        strong(painter, m, tx + total - mw, ty, style, Colors.mix(color, 0xFF8E93B8, 0.45f));
        if (!plus.isEmpty()) {
            strong(painter, plus, snap(tx - plusWidth), ty, style, theme.color(ThemeTokens.ACCENT_TEXT));
        }
    }

    /**
     * Where Space Grotesk's digits sit in a line, as parts of the size: they start 0.19 below the
     * line's top and are 0.66 tall (measured in the game test at GUI scales 2, 3 and 4).
     */
    private static final float DIGIT_TOP = 0.19f;
    private static final float DIGIT_H = 0.66f;
    /** The game font's digits: 7 of its 9 pixels, from the line's top. */
    private static final float GAME_DIGIT_H = 7f / 9f;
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
        painter.text(text, x, y + 2 * px, style, Colors.withAlpha(0xFF000000, Math.round(alpha * 0.45f)),
                TextShadow.NONE);
        int dark = Colors.withAlpha(0xFF04050B, Math.round(alpha * 0.9f));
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
