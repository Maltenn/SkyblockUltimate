package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * Health, mana and defence as bars (Marc, round 4): in SkyBlock the hearts become one health bar
 * with its numbers on it, the hunger row a mana bar, and the armour row the defence number with a
 * shield. The values come from the action bar (the {@code actionbar.*} patterns); while a stat was
 * read in the last {@link #FRESH_MS} its segment leaves the action bar text and our bar takes the
 * vanilla row's place. A stat that was not read, anywhere outside SkyBlock, with the setting off or
 * after an error, leaves the game's own row. Client thread only.
 */
public final class StatBars {
    /** A stat older than this is not drawn, and the vanilla row comes back. */
    static final long FRESH_MS = 3000;
    /** The vanilla rows: 81 wide (ten 8 px icons plus one), 9 high. */
    static final int ROW_W = 81;
    static final int ROW_H = 9;
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();
    private static final NumberFormat NUMBERS = NumberFormat.getIntegerInstance(Locale.ROOT);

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
    private static long defenseAt;

    /** Shown fill, eased toward the value; the trail lags behind a drop like a damage ghost. */
    private static float healthShown = Float.NaN;
    private static float healthTrail = Float.NaN;
    private static float manaShown = Float.NaN;
    private static long lastNanos;
    private static long healthFrames;
    private static long manaFrames;
    private static long defenseFrames;

    private static String lastPlainIn;
    private static ActionBarState.Stats lastStats = ActionBarState.Stats.NONE;

    /** Milliseconds now; the game test can hold time still. */
    interface Clock {
        long now();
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
                defenseAt = now;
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

    public static boolean defenseOn() {
        return on() && fresh(defenseAt, defense);
    }

    /** Draws the health bar where the hearts are; {@code false} for the game's hearts. */
    public static boolean drawHealth(GuiGraphicsExtractor graphics) {
        if (!healthOn()) {
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            float dt = tick();
            float ratio = Math.min(1f, health / (float) maxHealth);
            boolean motion = motion();
            healthShown = ease(healthShown, ratio, dt, 14, motion);
            // The trail holds briefly, then follows: a lighter band shows what was just lost.
            healthTrail = Float.isNaN(healthTrail) || healthTrail < healthShown || !motion ? healthShown
                    : healthTrail + (healthShown - healthTrail) * (1 - (float) Math.exp(-dt * 3));
            int x = graphics.guiWidth() / 2 - 91;
            int y = graphics.guiHeight() - 39;
            boolean over = health > maxHealth;
            int color = theme.color(over ? ThemeTokens.WARNING : ThemeTokens.DANGER);
            boolean low = ratio < 0.3f;
            if (low) {
                // A slow warning glow under the bar, stronger the lower the health.
                float pulse = motion ? 0.5f + 0.5f * (float) Math.sin(System.nanoTime() / 1e9 * 4.0) : 0.6f;
                int glow = Colors.withAlpha(theme.color(ThemeTokens.DANGER), Math.round(90 * pulse * (1.3f - ratio)));
                painter.shadow(x, y, ROW_W, ROW_H, ROW_H / 2f, 4, 0, glow);
            }
            bar(painter, theme, x, y, healthShown, healthTrail, color, over);
            String label = NUMBERS.format(health) + "/" + NUMBERS.format(maxHealth);
            label(painter, theme, label, null, x, y, 0);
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
            Theme theme = VanillaStyle.theme();
            float dt = tick();
            float ratio = maxMana <= 0 ? 0 : Math.min(1f, mana / (float) maxMana);
            manaShown = ease(manaShown, ratio, dt, 14, motion());
            int x = graphics.guiWidth() / 2 + 10;
            int y = graphics.guiHeight() - 39;
            bar(painter, theme, x, y, manaShown, manaShown, theme.color(ThemeTokens.INFO), false);
            String label = NUMBERS.format(mana) + "/" + NUMBERS.format(maxMana);
            String extra = overflow > 0 ? "+" + NUMBERS.format(overflow) : null;
            label(painter, theme, label, extra, x, y, theme.color(ThemeTokens.ACCENT_TEXT));
            manaFrames++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /** Draws the defence number with a shield where the armour row is; {@code false} for the game's. */
    public static boolean drawDefense(GuiGraphicsExtractor graphics) {
        if (!defenseOn()) {
            return false;
        }
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        try {
            Theme theme = VanillaStyle.theme();
            int x = graphics.guiWidth() / 2 - 91;
            int y = graphics.guiHeight() - 50;
            String text = NUMBERS.format(defense);
            float textW = MEASURE.width(text, TextStyle.CHIP);
            float w = 3 + 7 + 3 + textW + 5;
            float h = 10;
            int background = theme.color(ThemeTokens.HUD_BACKGROUND);
            Surfaces.fill(painter, theme, Surfaces.Kind.HUD, x, y, w, h, h / 2f,
                    Colors.withAlpha(background, Math.round((background >>> 24) * 0.85f)));
            Surfaces.hudEdge(painter, theme, x, y, w, h, h / 2f, theme.color(ThemeTokens.HUD_BORDER));
            shield(painter, x + 3, y + 1.5f, theme.color(ThemeTokens.SUCCESS));
            painter.text(text, x + 13, y + 1, TextStyle.CHIP, theme.color(ThemeTokens.TEXT), TextShadow.NONE);
            defenseFrames++;
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return false;
        } finally {
            painter.end();
        }
    }

    /**
     * One bar: a sunken capsule, the fill lit from above with a top sheen, the trail (a lighter
     * band of what was just lost) and, past the maximum, a gold edge.
     */
    private static void bar(MinecraftPainter painter, Theme theme, float x, float y, float shown, float trail,
            int color, boolean over) {
        float radius = ROW_H / 2f;
        int well = theme.color(ThemeTokens.SURFACE_SUNKEN);
        Surfaces.fill(painter, theme, Surfaces.Kind.SUNKEN, x, y, ROW_W, ROW_H, radius,
                Colors.withAlpha(well, Math.round(255 * 0.88f)));
        float inner = ROW_W - 2;
        float min = ROW_H - 2;
        if (trail > shown + 0.002f) {
            float tw = Math.max(min, inner * trail);
            painter.fillRect(x + 1, y + 1, tw, ROW_H - 2, (ROW_H - 2) / 2f, Colors.withAlpha(0xFFFFFF, 0x70));
        }
        if (shown > 0.001f) {
            float fw = Math.max(min, inner * shown);
            int top = mix(color, 0xFFFFFF, 0.35f);
            int bottom = mix(color, 0x000000, 0.28f);
            painter.fillGradient(x + 1, y + 1, fw, ROW_H - 2, (ROW_H - 2) / 2f, top, color, 0.45f, bottom);
            // The sheen: a thin light line along the top of the fill.
            painter.fillRect(x + 1 + radius - 1, y + 1.5f, Math.max(0, fw - 2 * (radius - 1)), 1, 0,
                    Colors.withAlpha(0xFFFFFF, 0x55));
            if (motion()) {
                // A slow light sweep across the fill every few seconds: ambient, not busy.
                double t = (System.nanoTime() / 1e9) % 6.0;
                if (t < 1.2) {
                    float sx = (float) (t / 1.2) * (fw + 16) - 8;
                    painter.pushClip(x + 1, y + 1, fw, ROW_H - 2);
                    painter.fillHorizontalGradient(x + 1 + sx - 6, y + 1, 12, ROW_H - 2, 0, 0x00FFFFFF,
                            0x30FFFFFF, 0.5f, 0x00FFFFFF);
                    painter.popClip();
                }
            }
        }
        if (over) {
            painter.strokeRect(x, y, ROW_W, ROW_H, 1, radius, Colors.withAlpha(theme.color(ThemeTokens.WARNING), 0xB0));
        }
    }

    /** The numbers on a bar, centred, outlined so they read on any fill. */
    private static void label(MinecraftPainter painter, Theme theme, String text, String extra, float x, float y,
            int extraColor) {
        float w = MEASURE.width(text, TextStyle.CHIP);
        float ew = extra == null ? 0 : MEASURE.width(extra, TextStyle.CHIP) + 3;
        float tx = Math.round(x + (ROW_W - w - ew) / 2f);
        int color = theme.color(ThemeTokens.TEXT);
        painter.text(text, tx, y + 0.5f, TextStyle.CHIP, color, TextShadow.OUTLINE);
        if (extra != null) {
            painter.text(extra, tx + w + 3, y + 0.5f, TextStyle.CHIP, extraColor, TextShadow.OUTLINE);
        }
    }

    /** A 7 x 7 pixel shield, lit on its left half. */
    private static void shield(MinecraftPainter painter, float x, float y, int color) {
        int[] widths = {7, 7, 7, 7, 5, 3, 1};
        int light = mix(color, 0xFFFFFF, 0.3f);
        int dark = mix(color, 0x000000, 0.2f);
        for (int row = 0; row < widths.length; row++) {
            float rw = widths[row];
            float rx = x + (7 - rw) / 2f;
            float half = (float) Math.ceil(rw / 2f);
            painter.fillRect(rx, y + row, half, 1, 0, light);
            painter.fillRect(rx + half, y + row, rw - half, 1, 0, dark);
        }
    }

    private static int mix(int argb, int rgb, float k) {
        int a = argb >>> 24;
        int r = Math.round(((argb >> 16) & 0xFF) * (1 - k) + ((rgb >> 16) & 0xFF) * k);
        int g = Math.round(((argb >> 8) & 0xFF) * (1 - k) + ((rgb >> 8) & 0xFF) * k);
        int b = Math.round((argb & 0xFF) * (1 - k) + (rgb & 0xFF) * k);
        return a << 24 | r << 16 | g << 8 | b;
    }

    private static boolean motion() {
        return VanillaStyle.host() != null && !VanillaStyle.host().clock().reducedMotion();
    }

    private static float tick() {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 1 : Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        return dt;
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
        healthShown = Float.NaN;
        healthTrail = Float.NaN;
        manaShown = Float.NaN;
        lastPlainIn = null;
        lastStats = ActionBarState.Stats.NONE;
    }

    /** Frames drawn per bar and the last values, for the game test report. */
    public static String report() {
        return "health " + health + "/" + maxHealth + " (" + healthFrames + " frames), mana " + mana + "/" + maxMana
                + " +" + overflow + " (" + manaFrames + " frames), defense " + defense + " (" + defenseFrames + " frames)";
    }

    public static long healthFrames() {
        return healthFrames;
    }

    public static long manaFrames() {
        return manaFrames;
    }

    public static long defenseFrames() {
        return defenseFrames;
    }
}
