package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.domain.actionbar.ActionBarState;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer;
import io.github.maltenn.skyblockultimate.platform.ui.Sizes;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.VanillaMover;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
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
 * <p>2026-12-19 (Marc: "here is an example of health and mana bars to use in the mod"): pixel bars
 * after that screenshot, in our own art. A heart or a mana crystal, then a {@link #BAR_H} gp pill with
 * a black outline and a fill banded from light to dark, all on whole GUI pixels like the hotbar
 * under it; the current value sits across the bar's top edge, in the bar's colour with a thick black
 * outline. Both stay inside the hotbar's column. Health over the maximum (absorption) is a gold part
 * at the start of the bar, overflow mana a violet one, with {@code +N} after the number.
 * A hit flashes the fill and leaves a pale trail that holds {@link #HOLD_NANOS} (restarting on every
 * new hit) and then drains; a rise sends a band of light across the fill; under 30 % health the empty
 * part and the heart breathe on a 1.2 s cycle. Reduce motion freezes every effect. Client thread only.
 */
public final class StatBars {
    /** A stat older than this is not drawn, and the vanilla row comes back. */
    static final long FRESH_MS = 3000;
    /** Health and mana in the HUD editor before any were read. */
    private static final long SAMPLE = 100;
    /** Icon, gap and bar together: a little shorter than the vanilla rows, for the level between them (round 18). */
    static final int ROW_W = 77;
    /** The mana row from the middle of the screen; it ends where the hotbar does. */
    static final int MANA_X = 91 - ROW_W;
    /** The heart and the crystal, in gp. */
    static final int ICON = 9;
    /** The bar starts here, one gp after its icon. */
    static final int BAR_X = ICON + 1;
    static final int BAR_W = ROW_W - BAR_X;
    /** The experience bar is as wide as the hotbar. */
    static final int XP_W = 182;
    /** The bar with its outline: five rows of fill between two of outline. */
    static final int BAR_H = 7;
    /** The bar's bottom above the vanilla rows' bottom; the icon, one gp taller each way, ends on it. */
    static final int BAR_LIFT = 1;
    /** How far the digits reach down into the bar, in gp: onto its outline. */
    static final float NUMBER_DIP = 1;
    /** Distance from the screen's bottom to the vanilla rows' bottom; the XP bar starts one below. */
    static final int ROWS_BOTTOM = 30;
    /** A hit's trail holds this long before it drains; every new hit restarts the hold. */
    static final long HOLD_NANOS = 400_000_000L;
    private static final long FLASH_NANOS = 110_000_000L;
    private static final long SHIMMER_NANOS = 700_000_000L;
    /** Smaller than they were (Marc, 2026-12-30); {@link Sizes#NUMBERS} is on top of it. */
    private static final TextStyle VALUE = new TextStyle(TextStyle.Weight.SEMIBOLD, 8);
    /** The SkyBlock level between the two bars, a little larger than the two numbers. */
    private static final TextStyle LEVEL = new TextStyle(TextStyle.Weight.SEMIBOLD, 9);
    /** The outline's eight directions. */
    private static final float[][] RING = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    private static final int LINE = 0xFF08070C;
    /** The fills, one colour per pixel row from the top. */
    private static final int[] HEALTH_ROWS = {0xFFB81424, 0xFFFF4A50, 0xFFE8222F, 0xFFD01A28, 0xFF8A0D1B};
    private static final int[] MANA_ROWS = {0xFF1594B8, 0xFF5CEBFA, 0xFF22C9E4, 0xFF1AB2D0, 0xFF0E7390};
    private static final int[] GOLD_ROWS = {0xFFC08A12, 0xFFFFE066, 0xFFF5BE2C, 0xFFDDA21E, 0xFF96690E};
    private static final int[] OVERFLOW_ROWS = {0xFF6A22C4, 0xFFB873FF, 0xFF9340F0, 0xFF7F30DA, 0xFF521A99};
    private static final int[] XP_ROWS = {0xFF4F9E22, 0xFFC4F872, 0xFF8FE344, 0xFF76C632, 0xFF3F7F1E};
    private static final int[] EMPTY_ROWS = {0xFF15141C, 0xFF1E1D28, 0xFF24232F, 0xFF282734, 0xFF2E2D3B};
    private static final int HEALTH_TEXT = 0xFFFF7D7D;
    private static final int LOW_TEXT = 0xFFFFD6DC;
    private static final int MANA_TEXT = 0xFF74EAF8;
    private static final int XP_TEXT = 0xFFB4F26C;
    private static final int GOLD_TEXT = 0xFFFFDC6B;
    private static final int OVERFLOW_TEXT = 0xFFC99BFF;
    /** Our own pixel art: K outline, W glint, L light, M middle, D dark. */
    private static final String[] HEART = {
        ".KK...KK.",
        "KLLK.KLMK",
        "KLWLKLMMK",
        "KLLLMMMMK",
        "KLMMMMMDK",
        ".KMMMMDK.",
        "..KMMDK..",
        "...KDK...",
        "....K....",
    };
    private static final String[] CRYSTAL = {
        "...KKK...",
        "..KWLMK..",
        ".KWLLMMK.",
        "KLLLLMMMK",
        "KLLLMMMDK",
        ".KLLMMDK.",
        "..KLMDK..",
        "...KDK...",
        "....K....",
    };
    private static final MinecraftTextMeasurer MEASURE = new MinecraftTextMeasurer();

    private static PatternCatalog patterns;
    private static boolean lastBars;
    private static boolean lastGains;
    private static boolean lastVitality;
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
        return onSkyblock();
    }

    private static boolean onSkyblock() {
        GameContext where = context.get();
        return where != null && where.onSkyblock();
    }

    /**
     * The action bar arrives for a frame: reads its stats and returns the message without the
     * segments our bars now show and, unless the player wants them, Vitality and the small stats that come and go, or the message unchanged. {@code null} when nothing is left.
     */
    public static Component actionBar(Component message) {
        boolean bars = on();
        boolean ours = patterns != null && ChatStyle.actionBarOn() && VanillaStyle.on(VanillaStyle.Area.ACTION_BAR) && onSkyblock();
        boolean gains = ours && !ChatStyle.gains();
        boolean vitality = ours && !ChatStyle.vitality();
        if (message == null || !bars && !gains && !vitality) {
            return message;
        }
        try {
            FormattedCharSequence text = message.getVisualOrderText();
            String plain = StyledText.plain(text);
            ActionBarState.Stats stats = plain.equals(lastPlainIn) && lastBars == bars && lastGains == gains && lastVitality == vitality ? lastStats
                    : ActionBarState.stats(patterns, plain, bars, gains, vitality);
            lastPlainIn = plain;
            lastBars = bars;
            lastGains = gains;
            lastVitality = vitality;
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
        return editing() || value >= 0 && clock.now() - at <= FRESH_MS;
    }

    /**
     * Whether the HUD editor is open: the bars then stand where they will be, with the last values or
     * full ones, so cards are placed against them. The Rift has no health and mana to show.
     */
    private static boolean editing() {
        GameContext where = context.get();
        return Minecraft.getInstance().gui.screen() instanceof HudEditorScreen
                && where != null && !where.island().orElse("").equals("rift");
    }

    /**
     * How far the closed chat moves up so its panel stays off the health bar's number, in GUI pixels, or off the line
     * over the hotbar where that line holds health and mana (the Lite look): nothing where the chat ends before the hotbar.
     */
    public static float chatClearance(int screenWidth) {
        if (Minecraft.getInstance().gui.screen() instanceof ChatScreen || on() && !healthOn()) {
            return 0;
        }
        return chatLift(screenWidth);
    }

    /** {@link #chatClearance} whether or not the values are fresh, for places that must not jump. */
    static float chatLift(int screenWidth) {
        if (!chatMeetsBar(screenWidth)) {
            return 0;
        }
        return on() ? CHAT_CLEARANCE : textHolds() ? TEXT_CLEARANCE : 0;
    }

    /** Whether the game's own line over the hotbar carries health and mana: always on SkyBlock. The game's own chat stays where it is. */
    private static boolean textHolds() {
        return ChatStyle.on() && onSkyblock() && !VanillaMover.moved(VanillaElement.ACTION_BAR);
    }

    static final int CHAT_CLEARANCE = 9;
    /** From the chat's own place, 40 above the bottom, to clear of the text that starts 68 above it. */
    static final int TEXT_CLEARANCE = 38;

    /** Whether the chat reaches over to the health bar at this width. */
    static boolean chatMeetsBar(int screenWidth) {
        return ChatStyle.reach() > screenWidth / 2f - VanillaMover.halfBars() - 6;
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
            boolean read = health >= 0;
            draw(painter, HEALTH, read ? health : SAMPLE, read ? maxHealth : SAMPLE, 0,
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
            boolean read = mana >= 0;
            draw(painter, MANA, read ? mana : SAMPLE, read ? maxMana : SAMPLE, overflow,
                    graphics.guiWidth() / 2f + MANA_X, graphics.guiHeight() - ROWS_BOTTOM, motion());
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
    static void draw(MinecraftPainter painter, Bar bar, long rawValue, long rawMax, long extra,
            float x, float bottom, boolean motion) {
        long now = System.nanoTime();
        float dt = bar.lastNanos == 0 ? 1 : Math.min(0.1f, (now - bar.lastNanos) / 1e9f);
        bar.lastNanos = now;
        double time = now / 1e9;

        long max = Math.max(1, rawMax);
        long value = Math.max(0, rawValue);
        // What is over the maximum: absorption is part of the health read, overflow mana comes apart.
        long bonus = bar.health ? Math.max(0, value - max) : Math.max(0, extra);
        long capacity = max + bonus;
        float level = Math.min(1f, (bar.health ? value : value + bonus) / (float) capacity);
        float ratio = value / (float) max;

        // A change: a drop holds a trail (health always, mana only for a real spend) and every new
        // hit restarts the hold; a rise shimmers (health always, mana only for a real refill).
        if (bar.last >= 0 && value != bar.last) {
            float change = (value - bar.last) / (float) max;
            if (change < 0 && (bar.health || change < -0.08f)) {
                bar.holdUntil = now + HOLD_NANOS;
                // The game's own "Hide Lightning Flashes" speaks for ours too.
                if (bar.health && !Minecraft.getInstance().options.hideLightningFlash().get()) {
                    bar.flashUntil = now + FLASH_NANOS;
                }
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

        float bx = snap(x + BAR_X);
        float top = snap(bottom - BAR_LIFT - BAR_H);
        int[] tone = bar.health ? HEALTH_ROWS : MANA_ROWS;
        icon(painter, bar.health ? HEART : CRYSTAL, tone, snap(x), top - 1, 0.35f * flash + 0.35f * pulse);
        outline(painter, bx, top, BAR_W);

        float inner = BAR_W - 2;
        rows(painter, bx, top, BAR_W, 0, inner, EMPTY_ROWS, 0xFF8A0D1B, low ? 0.25f + 0.4f * pulse : 0);
        float shown = snap(inner * bar.shown);
        float light = 0.45f * flash;
        if (bar.trail > bar.shown + 0.002f) {
            rows(painter, bx, top, BAR_W, shown, snap(inner * bar.trail), tone, 0xFFFFF1EC, 0.65f);
        }
        float bonusEnd = Math.min(shown, snap(inner * (bonus / (float) capacity)));
        rows(painter, bx, top, BAR_W, 0, bonusEnd, bar.health ? GOLD_ROWS : OVERFLOW_ROWS, 0xFFFFFFFF, light);
        rows(painter, bx, top, BAR_W, bonusEnd, shown, tone, 0xFFFFFFFF, light);
        if (shimmer >= 0) {
            float at = snap(shimmer * (shown + 8) - 8);
            int[] glint = new int[EMPTY_ROWS.length];
            java.util.Arrays.fill(glint, Colors.withAlpha(0xFFFFFF, Math.round(0x80 * bar.shimmerStrength)));
            rows(painter, bx, top, BAR_W, Math.max(0, at), Math.min(shown, at + 8), glint, 0, 0);
        }
        if (ChatStyle.numbers()) {
            number(painter, bar, value, bonus, bx, top, low);
        }
    }

    /**
     * The experience bar as the third of the family (round 17): the same outline and bands in green, as wide as the
     * hotbar, and the level in the same letters.
     *
     * @param x the bar's left edge
     * @param top the top of its outline
     * @param level the number, or -1 for none
     * @param between whether the number stands between our health and mana bars, which leave it more room than the hearts
     */
    static void drawXp(MinecraftPainter painter, float x, float top, float progress, int level, boolean between) {
        outline(painter, x, top, XP_W);
        float inner = XP_W - 2;
        rows(painter, x, top, XP_W, 0, inner, EMPTY_ROWS, 0, 0);
        rows(painter, x, top, XP_W, 0, snap(inner * Math.clamp(progress, 0, 1)), XP_ROWS, 0, 0);
        if (level >= 0) {
            String text = Integer.toString(level);
            TextStyle style = between ? LEVEL : VALUE;
            float size = size(style);
            strong(painter, text, snap(x + (XP_W - MEASURE.width(text, style) * size) / 2), top + NUMBER_DIP, style, size, XP_TEXT);
        }
    }

    /**
     * How much larger or smaller than its style a number is drawn. The game's letters keep whole screen pixels, or their
     * strokes would be of different widths.
     */
    private static float size(TextStyle style) {
        float size = Sizes.of(Sizes.NUMBERS);
        if (UiFonts.smooth()) {
            return size;
        }
        int scale = UiFonts.guiScale();
        return Math.max(1, Math.round(style.scale() * size * scale)) / (scale * style.scale());
    }

    /** {@code v} on the device pixel grid. */
    private static float snap(float v) {
        int scale = UiFonts.guiScale();
        return Math.round(v * scale) / (float) scale;
    }

    /** The pill's outline: one gp of near-black, stepped at the four corners. */
    private static void outline(MinecraftPainter painter, float x, float y, float width) {
        painter.fillRect(x + 2, y, width - 4, 1, 0, LINE);
        painter.fillRect(x + 2, y + BAR_H - 1, width - 4, 1, 0, LINE);
        for (int side = 0; side < 2; side++) {
            painter.fillRect(side == 0 ? x : x + width - 1, y + 2, 1, BAR_H - 4, 0, LINE);
            float step = side == 0 ? x + 1 : x + width - 2;
            painter.fillRect(step, y + 1, 1, 1, 0, LINE);
            painter.fillRect(step, y + BAR_H - 2, 1, 1, 0, LINE);
        }
    }

    /**
     * Part of the bar's inside, {@code from} to {@code to} gp from its left end, one colour per
     * pixel row; the first and last rows stop one gp short so the fill follows the stepped corners.
     */
    private static void rows(MinecraftPainter painter, float x, float y, float width, float from, float to,
            int[] colors, int tint, float amount) {
        for (int row = 0; row < colors.length; row++) {
            int inset = row == 0 || row == colors.length - 1 ? 1 : 0;
            float start = Math.max(from, inset);
            float end = Math.min(to, width - 2 - inset);
            if (end > start) {
                int color = amount > 0 ? Colors.mix(colors[row], tint, Math.min(1, amount)) : colors[row];
                painter.fillRect(x + 1 + start, y + 1 + row, end - start, 1, 0, color);
            }
        }
    }

    /** One pixel icon in the bar's own colours, equal neighbours drawn as one run. */
    private static void icon(MinecraftPainter painter, String[] art, int[] tone, float x, float y, float brighten) {
        for (int row = 0; row < art.length; row++) {
            String line = art[row];
            for (int from = 0; from < line.length();) {
                char c = line.charAt(from);
                int to = from + 1;
                while (to < line.length() && line.charAt(to) == c) {
                    to++;
                }
                if (c != '.') {
                    int color = switch (c) {
                        case 'K' -> LINE;
                        case 'W' -> 0xFFFFFFFF;
                        case 'L' -> tone[1];
                        case 'M' -> tone[2];
                        default -> tone[4];
                    };
                    if (c != 'K' && brighten > 0) {
                        color = Colors.mix(color, 0xFFFFFFFF, Math.min(0.6f, brighten));
                    }
                    painter.fillRect(x + from, y + row, to - from, 1, 0, color);
                }
                from = to;
            }
        }
    }

    /**
     * The current value centred across the bar's top edge, in the bar's colour; overflow mana as
     * {@code +N} in violet after it. The bar itself shows how much of the maximum is left. Placed
     * from the font's measured digit box, not its line box. Full numbers when they fit, else {@code 12.4k}.
     */
    private static void number(MinecraftPainter painter, Bar bar, long value, long bonus, float x, float top,
            boolean low) {
        String v = String.format(Locale.ROOT, "%,d", value);
        String plus = !bar.health && bonus > 0 ? "+" + compact(bonus) : "";
        float gap = plus.isEmpty() ? 0 : 4;
        float size = size(VALUE);
        float plusWidth = plus.isEmpty() ? 0 : MEASURE.width(plus, VALUE) * size;
        if (MEASURE.width(v, VALUE) * size + gap + plusWidth > BAR_W - 4) {
            v = compact(value);
        }
        float width = MEASURE.width(v, VALUE) * size;
        float line = top + NUMBER_DIP;
        float tx = snap(x + (BAR_W - width - gap - plusWidth) / 2);
        int color = !bar.health ? MANA_TEXT : bonus > 0 ? GOLD_TEXT : low ? LOW_TEXT : HEALTH_TEXT;
        if (!plus.isEmpty()) {
            strong(painter, plus, snap(tx + width + gap), line, VALUE, size, OVERFLOW_TEXT);
        }
        strong(painter, v, tx, line, VALUE, size, color);
    }

    /** Both fonts stand their digits this far under a line's top, at every size of our own. */
    private static final float BASELINE = 7;

    /**
     * Text with a solid black outline about one gp thick, built from rings one device pixel apart,
     * so it reads over the fill, the empty part and whatever the world shows behind it.
     *
     * @param line what its digits stand on
     */
    private static void strong(MinecraftPainter painter, String text, float x, float line, TextStyle style, float size, int color) {
        boolean smooth = UiFonts.smooth();
        painter.pushTransform(x, snap(line - BASELINE * (smooth ? 1 : style.scale()) * size), size);
        if (smooth) {
            float pixel = UiFonts.guiScale() * size;
            int thick = Math.max(1, Math.round(UiFonts.guiScale() * 0.75f * Math.min(1, size)));
            for (int ring = 1; ring <= thick; ring++) {
                for (float[] step : RING) {
                    painter.text(text, step[0] * ring / pixel, step[1] * ring / pixel, style, LINE, TextShadow.NONE);
                }
            }
        }
        painter.text(text, 0, 0, style, color, smooth ? TextShadow.NONE : TextShadow.OUTLINE);
        painter.popTransform();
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
