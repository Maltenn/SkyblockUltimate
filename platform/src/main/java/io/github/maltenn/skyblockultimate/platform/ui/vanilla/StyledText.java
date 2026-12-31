package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.ui.TextCopies;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

/**
 * Server text in our style without touching the game's font code: each character keeps its text,
 * click and hover data and gets a new {@link Style}. Named colours go through the server colour
 * table (2.7); when an Oxanium style is given, characters in the default font move to Oxanium at the
 * exact screen size, server bold becoming the next weight (Medium, so in a tooltip the name stays
 * the only SemiBold line, 3.1), and characters Oxanium lacks stay in the game's font. Styles are cached, so restyling a line every frame allocates little.
 */
public final class StyledText {
    private static final int CACHE_LIMIT = 2048;
    private static final Map<Key, Style> CACHE = new HashMap<>();
    private static int cachedTheme = -1;

    private StyledText() {
    }

    /**
     * How a line is restyled: where it sits, the Oxanium style (or none), the default colour and
     * whether the game's one-GUI-pixel shadow is dropped (text on our own backing needs none).
     */
    record Look(ServerColors.Where where, TextStyle inter, int defaultRgb, boolean noShadow) {
        Look(ServerColors.Where where, TextStyle inter, int defaultRgb) {
            this(where, inter, defaultRgb, false);
        }

        /** Colours only, in the game font. */
        static Look colors(ServerColors.Where where) {
            return new Look(where, null, -1);
        }
    }

    private record Key(Style style, Look look, int oversample, boolean remap, boolean covered) {
    }

    /** {@code text} restyled with {@code look}. */
    static FormattedCharSequence restyle(FormattedCharSequence text, Look look) {
        int oversample = look.inter() == null ? 0 : UiFonts.guiScale();
        boolean tooltip = look.where() == ServerColors.Where.TOOLTIP;
        // Lite's tooltips keep the game's own colours (round 7: "the plain Minecraft style").
        boolean remap = VanillaStyle.remapColors() && !(tooltip && Surfaces.pixel(VanillaStyle.tooltipTheme()));
        if (!remap && look.inter() == null && look.defaultRgb() < 0 && !look.noShadow() && !tooltip) {
            return text;
        }
        return sink -> {
            boolean[] level = {false};
            // The letters of a word share one style object, so most need no lookup.
            var last = new Run();
            return text.accept((index, style, codepoint) -> {
                boolean digit = codepoint >= '0' && codepoint <= '9';
                Style in = digit && level[0] ? exact(style) : style;
                level[0] = codepoint == '[' || digit && level[0];
                boolean covered = UiFonts.covers(codepoint) && !bar(style, codepoint);
                if (last.in != in || last.covered != covered) {
                    last.out = style(in, look, oversample, remap, covered);
                    last.in = in;
                    last.covered = covered;
                }
                return sink.accept(index, last.out, codepoint);
            });
        };
    }

    /** The style of the letter before and what became of it. Styles never change, so the same one gives the same result. */
    private static final class Run {
        Style in, out;
        boolean covered;
    }

    /** {@code text} with every style changed, once for each run of letters. */
    public static FormattedCharSequence each(FormattedCharSequence text, UnaryOperator<Style> change) {
        return sink -> {
            var last = new Run();
            return text.accept((index, style, codepoint) -> {
                if (last.in != style) {
                    last.out = change.apply(style);
                    last.in = style;
                }
                return sink.accept(index, last.out, codepoint);
            });
        };
    }

    /**
     * A SkyBlock level right after its bracket ({@code [264]}) keeps Hypixel's exact colour: the colour
     * is the level's rank, so our softer table would show the wrong one (Marc, 2026-12-19).
     */
    private static Style exact(Style style) {
        TextColor color = style.getColor();
        return color == null ? style : style.withColor(color.getValue());
    }

    /** {@code component} with its colours through the table, in the game font (for the action bar). */
    static Component colors(Component component, ServerColors.Where where) {
        if (!VanillaStyle.remapColors()) {
            return component;
        }
        // Through the character sequence, so legacy codes inside literal text are resolved too.
        MutableComponent out = Component.empty();
        Look look = Look.colors(where);
        StringBuilder run = new StringBuilder();
        Style[] current = {null};
        component.getVisualOrderText().accept((index, style, codepoint) -> {
            if (current[0] != null && !style.equals(current[0])) {
                out.append(Component.literal(run.toString()).setStyle(style(current[0], look, 0, true, true)));
                run.setLength(0);
            }
            current[0] = style;
            run.appendCodePoint(codepoint);
            return true;
        });
        if (current[0] != null) {
            out.append(Component.literal(run.toString()).setStyle(style(current[0], look, 0, true, true)));
        }
        return out;
    }

    private static Component lastIn;
    private static Component lastOut;
    private static int lastRevision;

    /**
     * The action bar's text with its colours through the table (design-language.md 9.10), still in
     * the game font; the last result is kept, since the same message is drawn for many frames.
     */
    public static Component actionBar(Component message) {
        if (message == null || !VanillaStyle.remapColors() || !VanillaStyle.on(VanillaStyle.Area.ACTION_BAR)
                || ServerArt.in(message)) {
            return message;
        }
        try {
            int revision = VanillaStyle.theme().revision();
            if (message != lastIn || revision != lastRevision) {
                lastOut = colors(message, ServerColors.Where.CHAT);
                lastIn = message;
                lastRevision = revision;
            }
            return lastOut;
        } catch (RuntimeException e) {
            VanillaStyle.fail(VanillaStyle.Area.ACTION_BAR, e);
            return message;
        }
    }

    private static Style style(Style style, Look look, int oversample, boolean remap, boolean covered) {
        int revision = VanillaStyle.theme().revision();
        if (revision != cachedTheme || CACHE.size() > CACHE_LIMIT) {
            CACHE.clear();
            cachedTheme = revision;
        }
        Key key = new Key(style, look, oversample, remap, covered);
        Style found = CACHE.get(key);
        if (found == null) {
            found = compute(style, look, oversample, remap, covered);
            CACHE.put(key, found);
        }
        return found;
    }

    private static Style compute(Style style, Look look, int oversample, boolean remap, boolean covered) {
        Style out = style;
        TextColor color = style.getColor();
        if (color == null) {
            if (look.defaultRgb() >= 0) {
                out = out.withColor(look.defaultRgb());
            }
        } else if (remap && !color.serialize().startsWith("#")) {
            int mapped = ServerColors.map(color.getValue(), VanillaStyle.theme(), look.where());
            if (mapped != color.getValue()) {
                out = out.withColor(mapped);
            }
        }
        TextStyle inter = look.inter();
        if (inter != null && Objects.equals(style.getFont(), FontDescription.DEFAULT)) {
            TextStyle.Weight weight = inter.weight();
            if (style.isBold() && weight == TextStyle.Weight.REGULAR) {
                weight = TextStyle.Weight.MEDIUM;
            } else if (style.isBold() && weight == TextStyle.Weight.MEDIUM && look.where() == ServerColors.Where.CHAT) {
                // Chat lines are Medium (round 4), so server bold there steps up once more.
                weight = TextStyle.Weight.SEMIBOLD;
            }
            // A progress bar's spaces keep the game's font and weight: they are the bar's length.
            out = covered ? out.withFont(UiFonts.font(inter.withWeight(weight), oversample)).withBold(false)
                    : out.withBold(style.isBold() && style.isStrikethrough());
        }
        if (look.noShadow()) {
            out = out.withoutShadow();
        }
        if (look.where() == ServerColors.Where.TOOLTIP && style.isItalic()) {
            // Round 7 (Marc: the italic "looks really ugly"): Hypixel draws item names and lore
            // upright; only a name the game marks as renamed comes out italic, so tooltips never are.
            out = out.withItalic(false);
        }
        return out;
    }

    /**
     * The game's floating text in our font at {@code pixels} screen pixels per letter pixel, as tall as the game's letters.
     * Scrambled letters, progress bars and signs our font lacks keep the game's.
     */
    public static Component floating(FormattedCharSequence text, int pixels) {
        return component(sink -> text.accept((index, style, codepoint) -> sink.accept(index,
                !FontDescription.DEFAULT.equals(style.getFont()) || style.isObfuscated() || !UiFonts.covers(codepoint)
                        || bar(style, codepoint) ? style
                        : style.withFont(UiFonts.font(style.isBold() ? FLOATING_BOLD : FLOATING, pixels)).withBold(false), codepoint)));
    }

    private static final TextStyle FLOATING = TextStyle.MEDIUM.withSize(10);
    private static final TextStyle FLOATING_BOLD = new TextStyle(TextStyle.Weight.SEMIBOLD, 10);

    /** {@code text} as a component with the same characters and styles (so the game can wrap it). */
    static Component component(FormattedCharSequence text) {
        MutableComponent out = Component.empty();
        StringBuilder run = new StringBuilder();
        Style[] current = {null};
        text.accept((index, style, codepoint) -> {
            if (current[0] != null && !style.equals(current[0])) {
                out.append(Component.literal(run.toString()).setStyle(current[0]));
                run.setLength(0);
            }
            current[0] = style;
            run.appendCodePoint(codepoint);
            return true;
        });
        if (current[0] != null) {
            out.append(Component.literal(run.toString()).setStyle(current[0]));
        }
        return out;
    }

    /** {@code text} in the player's language, or itself. */
    static FormattedCharSequence translated(FormattedCharSequence text, Glossary.Place place) {
        if (startsWithBar(text)) return text;
        Component line = component(text);
        Component shown = GlossaryHook.draw(place, line);
        return shown == line ? text : shown.getVisualOrderText();
    }

    /** The characters of {@code text} without styles. */
    static String plain(FormattedCharSequence text) {
        StringBuilder out = new StringBuilder();
        text.accept((index, style, codepoint) -> {
            out.appendCodePoint(codepoint);
            return true;
        });
        return out.toString();
    }

    /** The style of the first character that is not a space, or {@link Style#EMPTY}. */
    static Style firstStyle(FormattedCharSequence text) {
        Style[] found = {Style.EMPTY};
        text.accept((index, style, codepoint) -> {
            if (Character.isWhitespace(codepoint)) {
                return true;
            }
            found[0] = style;
            return false;
        });
        return found[0];
    }

    /** {@code text} without its leading spaces (Hypixel indents rows with them). */
    static FormattedCharSequence stripLeading(FormattedCharSequence text) {
        return sink -> {
            boolean[] started = {false};
            return text.accept((index, style, codepoint) -> {
                if (!started[0] && Character.isWhitespace(codepoint)) {
                    return true;
                }
                started[0] = true;
                return sink.accept(index, style, codepoint);
            });
        };
    }

    /** Hypixel draws progress bars as struck-through spaces. */
    private static boolean bar(Style style, int codepoint) {
        return style.isStrikethrough() && Character.isWhitespace(codepoint);
    }

    /** Whether {@code text} begins with a progress bar. */
    static boolean startsWithBar(FormattedCharSequence text) {
        boolean[] found = {false};
        text.accept((index, style, codepoint) -> {
            found[0] = bar(style, codepoint);
            return !found[0] && Character.isWhitespace(codepoint);
        });
        return found[0];
    }

    /** {@link #stripLeading}, but a progress bar stays: its spaces are the bar. */
    static FormattedCharSequence stripIndent(FormattedCharSequence text) {
        return sink -> {
            boolean[] started = {false};
            return text.accept((index, style, codepoint) -> {
                if (!started[0] && Character.isWhitespace(codepoint) && !bar(style, codepoint)) {
                    return true;
                }
                started[0] = true;
                return sink.accept(index, style, codepoint);
            });
        };
    }

    /** The part of {@code text} from character {@code from} (inclusive) to {@code to} (exclusive). */
    static FormattedCharSequence slice(FormattedCharSequence text, int from, int to) {
        return sink -> {
            int[] at = {0};
            return text.accept((index, style, codepoint) -> {
                int i = at[0]++;
                if (i < from) {
                    return true;
                }
                if (i >= to) {
                    return false;
                }
                return sink.accept(i - from, style, codepoint);
            });
        };
    }

    /** {@code text} without the game's own shadow. */
    static FormattedCharSequence unshadowed(FormattedCharSequence text) {
        return each(text, Style::withoutShadow);
    }

    /**
     * The player's edge under a line the game lays out itself: copies in one dark colour. A shadow in
     * the game font is left to the game.
     */
    static void edge(net.minecraft.client.gui.GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y,
            int alpha, io.github.maltenn.skyblockultimate.core.ui.TextEdge edge) {
        boolean smooth = UiFonts.smooth();
        // The game draws text with a very low alpha as opaque.
        if (alpha < 16) {
            return;
        }
        float px = smooth ? 1f / UiFonts.guiScale() : 1;
        if (edge.shadow() && (smooth || edge.outline())) {
            float drop = smooth ? Math.max(px, 0.5f) + (edge.outline() ? px : 0) : 1;
            int argb = Math.round(alpha * 0.6f) << 24;
            copy(graphics, dark(text, argb), x + drop, y + drop, argb);
        }
        if (edge.outline()) {
            int dark = alpha << 24 | EDGE_RGB;
            FormattedCharSequence copy = dark(text, dark);
            TextCopies.begin();
            try {
                for (float[] step : RING) {
                    copy(graphics, copy, x + step[0] * px, y + step[1] * px, dark);
                }
            } finally {
                TextCopies.end();
            }
        }
    }

    private static final int EDGE_RGB = 0x07061A;
    private static final float[][] RING = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

    private static FormattedCharSequence dark(FormattedCharSequence text, int argb) {
        return each(text, style -> style.withColor(argb & 0xFFFFFF).withoutShadow());
    }

    private static void copy(net.minecraft.client.gui.GuiGraphicsExtractor graphics, FormattedCharSequence text, float x,
            float y, int argb) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.text(net.minecraft.client.Minecraft.getInstance().font, text, 0, 0, argb, false);
        graphics.pose().popMatrix();
    }
}
