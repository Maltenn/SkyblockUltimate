package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.ui.anim.Tween;
import java.util.ArrayList;
import java.util.List;

/**
 * Small notices as blocks that unroll from the edge of the screen (round 17, "Unroll"): the picture slides
 * in, its words open to the left, and at the end they close again and the picture leaves. The blocks are an
 * ordinary HUD widget; this moves its finished drawing and changes nothing about where the player put it.
 */
public final class NewsRoll {
    /** A block's height, and the width of its picture. */
    static final int HEIGHT = 24;
    static final int TILE = 24;
    static final int GAP = 4;
    private static final int INSET = 7;
    private static final int TITLE = 46;
    private static final int TEXT = 60;
    private static final ColorRef TILE_BACK = ColorRef.argb(0x14FFFFFF);
    static final double SLIDE_MS = 160;
    static final double OPEN_AFTER_MS = 90;
    static final double OPEN_MS = 260;
    static final double CLOSE_MS = 150;
    static final double LEAVE_MS = 100;
    private static final float SLIDE = 26;
    /** A block this close to the right edge of the screen stands on it. */
    private static final float EDGE = 10;

    private static final class Roll {
        final String key;
        final double from;
        double closing = Double.NaN;
        final Tween y;

        Roll(String key, double from, Tween y) {
            this.key = key;
            this.from = from;
            this.y = y;
        }
    }

    private List<Roll> rolls = List.of();

    /** The blocks at rest, the newest on top, each as wide as its words. */
    static Element blocks(List<ToastStack.Card> cards) {
        List<Element> out = new ArrayList<>(cards.size());
        for (ToastStack.Card card : cards) {
            Element title = AlertCenter.title(card, title(card));
            Element words = card.text().isEmpty() ? title
                    : new Element.Flow(false, List.of(title, Ui.hint(text(card))), 0, Align.START);
            Element tile = new Element.Box(new Element.ItemIcon(card.item(), 16), BoxStyle.NONE.withBackground(TILE_BACK)
                    .withPadding(new Insets(4, 3, 4, 3)));
            Element row = new Element.Flow(true, List.of(new Element.Box(words, BoxStyle.NONE
                    .withPadding(new Insets(INSET, 0, INSET, 0))), tile), 0, Align.CENTER);
            Element time = new Element.Bar(card.left() / (float) ToastStack.STEPS, 0, 2, AlertCenter.tone(card).color(),
                    ThemeTokens.BAR_TRACK);
            out.add(new Element.Box(new Element.Flow(false, List.of(row, time), 0, Align.STRETCH),
                    BoxStyle.NONE.withBackground(ThemeTokens.HUD_BACKGROUND).withMinSize(0, HEIGHT)));
        }
        return new Element.Flow(false, out, GAP, Align.END);
    }

    private static String title(ToastStack.Card card) {
        return cut(card.title(), TITLE) + (card.count() > 1 ? "  ×" + card.count() : "");
    }

    private static String text(ToastStack.Card card) {
        // A block has room for one line.
        return cut(card.text().replace("\n", "  "), TEXT);
    }

    static String cut(String text, int most) {
        return text.length() <= most ? text : text.substring(0, most - 1).stripTrailing() + "…";
    }

    static float width(ToastStack.Card card, TextMeasurer measurer) {
        float words = Math.max(measurer.width(title(card), TextStyle.MEDIUM), measurer.width(text(card), TextStyle.BODY));
        return (float) Math.ceil(words + 2 * INSET + TILE);
    }

    private static List<ToastStack.Card> live(Values values) {
        List<ToastStack.Card> cards = new ArrayList<>(AlertCenter.SLOTS.size());
        for (var slot : AlertCenter.SLOTS) {
            values.get(slot).ifPresent(cards::add);
        }
        return cards;
    }

    /**
     * Draws the blocks where they are in their motion.
     *
     * @param list the widget's drawing, as {@link #blocks} lays it out, {@code width} wide
     * @param x where it stands on the screen, in GUI pixels, at {@code scale}
     * @param right the right edge of the screen
     * @return {@code false} when there is no live news, such as the sample in the HUD editor
     */
    public boolean paint(Painter painter, DrawList list, Values values, TextMeasurer measurer, Theme theme,
            AnimationClock clock, float x, float y, float scale, float width, float right) {
        List<ToastStack.Card> cards = live(values);
        if (cards.isEmpty()) {
            rolls = List.of();
            return false;
        }
        double now = clock.now();
        MotionStyle style = clock.style();
        boolean still = clock.reducedMotion() || theme.number(ThemeTokens.DURATION, 0) <= 0;
        boolean pixel = Surfaces.pixel(theme);
        List<Roll> next = new ArrayList<>(cards.size());
        for (int i = 0; i < cards.size(); i++) {
            next.add(roll(cards.get(i), i * (HEIGHT + GAP), now, clock, still));
        }
        rolls = next;
        float edge = right - (x + width * scale);
        painter.pushTransform(edge > 0 && edge <= EDGE * scale ? x + edge : x, y, scale);
        for (int i = 0; i < cards.size(); i++) {
            Roll roll = next.get(i);
            float whole = Math.min(width, width(cards.get(i), measurer));
            float open = still ? 1 : open(roll, now, style);
            float there = still ? 1 : there(roll, now, style);
            float slide = Motion.px(style.x(there, style.uncovers() ? 0 : SLIDE, 1), pixel);
            float shown = shown(style, there, open, whole, pixel);
            float top = still ? i * (HEIGHT + GAP) : Motion.px(roll.y.value() + style.y(there, SLIDE, 0), pixel);
            float left = width - shown + slide;
            painter.pushClip(left, top, shown, HEIGHT);
            painter.pushTransform(slide, top - i * (HEIGHT + GAP), 1);
            list.replay(painter);
            painter.popTransform();
            painter.popClip();
            painter.strokeRect(left - 1, top - 1, shown + 2, HEIGHT + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        }
        painter.popTransform();
        return true;
    }

    /**
     * One block as it unrolls, stays and closes again, its right edge at {@code right}: for the setup tour.
     *
     * @param age how long it has been on screen, in ms, and {@code length} how long it stays
     */
    static void sample(Painter painter, ToastStack.Card card, TextMeasurer measurer, Theme theme, double age, double length,
            boolean still, float right, float y, MotionStyle style) {
        ElementLayout layout = new ElementLayout(measurer, Ui.DEFAULT_ROWS, false);
        LayoutNode node = layout.layout(blocks(List.of(card)), Constraints.UNBOUNDED);
        DrawList list = new DrawList();
        layout.paint(node, 0, 0, theme, list);
        boolean pixel = Surfaces.pixel(theme);
        float whole = node.width();
        float close = share(age - length + CLOSE_MS + LEAVE_MS, CLOSE_MS);
        float gone = share(age - length + LEAVE_MS, LEAVE_MS);
        float open = still ? 1 : opened(age, style) * (1 - close);
        float there = still ? 1 : arrived(age, style) * (1 - gone);
        if (there <= 0) {
            return;
        }
        float slide = Motion.px(style.x(there, style.uncovers() ? 0 : SLIDE, 1), pixel);
        float shown = shown(style, there, open, whole, pixel);
        painter.pushTransform(right - whole, y + Motion.px(style.y(there, SLIDE, 0), pixel), 1);
        painter.pushClip(whole - shown + slide - 1, -1, shown + 2, HEIGHT + 2);
        painter.pushTransform(slide, 0, 1);
        list.replay(painter);
        painter.popTransform();
        painter.strokeRect(whole - shown + slide - 1, -1, shown + 2, HEIGHT + 2, 1, 0, theme.color(ThemeTokens.PIXEL_OUTLINE));
        painter.popClip();
        painter.popTransform();
    }

    private Roll roll(ToastStack.Card card, float y, double now, AnimationClock clock, boolean still) {
        String key = card.item() + card.title() + card.text();
        Roll roll = null;
        for (Roll known : rolls) {
            if (known.key.equals(key)) {
                roll = known;
                break;
            }
        }
        if (roll == null) {
            return new Roll(key, now, new Tween(clock, y));
        }
        if (!card.closing()) {
            roll.closing = Double.NaN;
        } else if (Double.isNaN(roll.closing)) {
            roll.closing = now;
        }
        roll.y.animateTo(y, still ? 0 : SLIDE_MS, Easing.EASE_OUT);
        return roll;
    }

    /** How far the picture has come in from the edge, 0 to 1. */
    private static float there(Roll roll, double now, MotionStyle style) {
        float in = arrived(now - roll.from, style);
        return Double.isNaN(roll.closing) ? in : in * (1 - share(now - roll.closing - CLOSE_MS, LEAVE_MS));
    }

    /** How far the words are open, 0 to 1. */
    private static float open(Roll roll, double now, MotionStyle style) {
        float open = opened(now - roll.from, style);
        return Double.isNaN(roll.closing) ? open : open * (1 - share(now - roll.closing, CLOSE_MS));
    }

    private static float arrived(double age, MotionStyle style) {
        return style.way((float) (age / style.ms(SLIDE_MS)));
    }

    private static float opened(double age, MotionStyle style) {
        return Math.min(1, style.way((float) ((age - OPEN_AFTER_MS) / style.ms(OPEN_MS))));
    }

    /** How wide a block is: its picture, then its words. One that is uncovered begins at nothing. */
    private static float shown(MotionStyle style, float there, float open, float whole, boolean pixel) {
        return Motion.px((style.uncovers() ? Math.min(1, there) * TILE : TILE) + open * (whole - TILE), pixel);
    }

    private static float share(double elapsed, double whole) {
        return Easing.EASE_OUT.apply((float) Math.clamp(elapsed / whole, 0, 1));
    }
}
