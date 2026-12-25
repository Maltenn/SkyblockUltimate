package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import java.util.Arrays;

/**
 * What changed between two recordings of the same card, so the new one can settle instead of jump: a
 * new value rises the last few pixels into its place, and a meter eases to its new length. The value
 * itself is never counted up or blended: the number shown is the true one from the first frame.
 *
 * <p>Calm on purpose. A value that changes all the time (a countdown, a distance) stays still: only one
 * that stood for {@link #CALM_MS} rises. When most of a card changed at once it says something else now,
 * and nothing rises.
 *
 * <p>Compared once when a card is recorded; reading it while drawing is arithmetic. Nothing is
 * allocated after the first few changes.
 */
public final class ListChange {
    /** How long a value must have stood for its change to be worth a movement. */
    public static final double CALM_MS = 2500;
    /** A meter easing to its new length (design-language.md section 7). */
    public static final double GAUGE_MS = 160;
    private static final int MOST_AT_ONCE = 3;
    private static final double LONG_AGO = -1e12;

    private final DrawList.Cursor before = new DrawList.Cursor();
    private final DrawList.Cursor after = new DrawList.Cursor();
    /** When each text changed last, and when it began to rise. */
    private double[] changedAt = new double[8];
    private double[] risesAt = new double[8];
    /** What each meter eases from, and since when. */
    private float[] from = new float[2];
    private double[] easesAt = new double[2];
    private double until = LONG_AGO;
    private boolean pixel;

    /** Forgets everything: the next list is shown as it is. */
    public void reset() {
        until = LONG_AGO;
        Arrays.fill(changedAt, LONG_AGO);
        Arrays.fill(risesAt, LONG_AGO);
        Arrays.fill(easesAt, LONG_AGO);
    }

    /** Notes what {@code next} says differently from {@code last}, the list on screen until now. */
    public void note(DrawList last, DrawList next, double now, boolean wholePixels) {
        pixel = wholePixels;
        int texts = 0;
        int gauges = 0;
        int changed = 0;
        before.start(last);
        after.start(next);
        boolean same = true;
        while (true) {
            boolean had = before.next();
            boolean has = after.next();
            if (had != has || had && before.gauge != after.gauge) {
                same = false; // a line came or went: the card's own size moves instead
                break;
            }
            if (!had) {
                break;
            }
            if (after.gauge) {
                gauges++;
            } else {
                texts++;
                changed += before.text.equals(after.text) ? 0 : 1;
            }
        }
        if (!same) {
            reset();
            Arrays.fill(changedAt, now);
        } else {
            room(texts, gauges);
            settle(last, next, now, changed <= MOST_AT_ONCE);
        }
        before.end();
        after.end();
    }

    private void settle(DrawList last, DrawList next, double now, boolean few) {
        before.start(last);
        after.start(next);
        int text = 0;
        int gauge = 0;
        while (before.next() && after.next()) {
            if (after.gauge) {
                if (before.width != after.width) {
                    from[gauge] = width(gauge, before.width, now); // from where it is painted now
                    easesAt[gauge] = now;
                    until = Math.max(until, now + GAUGE_MS);
                }
                gauge++;
                continue;
            }
            if (!before.text.equals(after.text)) {
                boolean rises = few && now - changedAt[text] >= CALM_MS;
                risesAt[text] = rises ? now : LONG_AGO;
                changedAt[text] = now;
                until = rises ? Math.max(until, now + Motion.RISE_MS) : until;
            }
            text++;
        }
    }

    private void room(int texts, int gauges) {
        int had = changedAt.length;
        if (texts > had) {
            changedAt = Arrays.copyOf(changedAt, texts * 2);
            risesAt = Arrays.copyOf(risesAt, texts * 2);
            Arrays.fill(changedAt, had, changedAt.length, LONG_AGO);
            Arrays.fill(risesAt, had, risesAt.length, LONG_AGO);
        }
        int meters = from.length;
        if (gauges > meters) {
            from = Arrays.copyOf(from, gauges * 2);
            easesAt = Arrays.copyOf(easesAt, gauges * 2);
            Arrays.fill(easesAt, meters, easesAt.length, LONG_AGO);
        }
    }

    /** Whether anything is still on its way; when not, the list replays without this. */
    public boolean moving(double now) {
        return now < until;
    }

    /** How far text {@code index} has risen into its place, 0 to 1. */
    float risen(int index, double now) {
        if (index >= risesAt.length) {
            return 1;
        }
        double t = (now - risesAt[index]) / Motion.RISE_MS;
        return t >= 1 ? 1 : Easing.EASE_OUT.apply((float) Math.max(0, t));
    }

    /** How far below its place a text is. */
    float drop(float risen) {
        return Motion.px((1 - risen) * Motion.RISE, pixel);
    }

    /** Never fainter than a third: a new number is readable from its first frame. */
    static int arriving(int argb, float risen) {
        return Colors.scaleAlpha(argb, 0.35f + 0.65f * risen);
    }

    /** The length of meter {@code index} on its way to {@code to}. */
    float width(int index, float to, double now) {
        if (index >= easesAt.length) {
            return to;
        }
        double t = (now - easesAt[index]) / GAUGE_MS;
        return t >= 1 ? to : from[index] + (to - from[index]) * Easing.EASE_OUT.apply((float) Math.max(0, t));
    }

    /** A change starts with nothing known, so the first difference of a new card may move. */
    public ListChange() {
        reset();
    }
}
