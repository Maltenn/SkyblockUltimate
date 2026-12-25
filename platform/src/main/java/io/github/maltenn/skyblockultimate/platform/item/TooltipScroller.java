package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.TooltipScroll.Rules;

/** One hover session. Only observation advances the animation, even when placement is queried twice. */
final class TooltipScroller {
    static final long GAP_MS = 200;
    private final Axis x = new Axis();
    private final Axis y = new Axis();
    private final int[] position = new int[2];
    private Rules rules;
    private long identity;
    private long lastObserved = Long.MIN_VALUE;
    private boolean chat;
    private int view;
    private long moves;

    void rules(Rules next) {
        rules = next;
    }

    void close() {
        rules = null;
        lastObserved = Long.MIN_VALUE;
        x.reset();
        y.reset();
        view = 0;
        moves = 0;
    }

    void observe(long id, long now, boolean inChat, boolean reducedMotion) {
        if (rules == null) return;
        if (identity != id || !fresh(now)) {
            x.reset();
            y.reset();
        } else {
            double fraction = reducedMotion ? 1 : Math.clamp((now - lastObserved) / 60.0, 0.05, 1);
            x.advance(fraction);
            y.advance(fraction);
        }
        identity = id;
        lastObserved = now;
        chat = inChat;
    }

    /** Borrowed result, valid until the next placement. */
    int[] place(int left, int top, int width, int height, int screenW, int screenH, int margin, long now) {
        position[0] = left;
        position[1] = top;
        if (rules != null && lastObserved == now) {
            view = screenH - 2 * margin;
            position[0] = x.place(left, width - (screenW - 2 * margin), margin);
            position[1] = y.place(top, height - view, margin);
        }
        return position;
    }

    private boolean fresh(long now) {
        return lastObserved != Long.MIN_VALUE && now >= lastObserved && now - lastObserved <= GAP_MS;
    }

    boolean wheel(double horizontal, double vertical, boolean shift, long now) {
        if (rules == null || !fresh(now) || (chat && !rules.inChat())) return false;
        boolean sideways = x.overflow > 0 && (horizontal != 0 || shift);
        Axis axis = sideways ? x : y;
        double amount = sideways && horizontal != 0 ? horizontal : vertical;
        if (axis.overflow == 0 || amount == 0 || !Double.isFinite(amount)) return false;
        move(axis, (rules.reversed() ? amount : -amount) * rules.step());
        // Keep the next notch at an edge from scrolling the menu underneath.
        return true;
    }

    boolean page(int direction, long now) {
        return rules != null && !chat && fresh(now) && y.overflow > 0
                && move(y, direction * Math.max(rules.step(), view - 20));
    }

    private boolean move(Axis axis, double delta) {
        double next = Math.clamp(axis.target + delta, 0, axis.overflow);
        if (next == axis.target) return false;
        axis.target = next;
        moves++;
        return true;
    }

    double scrollY() { return y.target; }
    int overflowY() { return y.overflow; }
    int overflowX() { return x.overflow; }
    long moves() { return moves; }

    private static final class Axis {
        private double target;
        private double shown;
        private int overflow;

        void reset() {
            target = shown = 0;
            overflow = 0;
        }

        void advance(double fraction) {
            overflow = 0;
            shown += (target - shown) * fraction;
            if (Math.abs(target - shown) < 0.5) shown = target;
        }

        int place(int base, int excess, int margin) {
            overflow = Math.max(0, excess);
            target = Math.clamp(target, 0, overflow);
            shown = Math.clamp(shown, 0, overflow);
            return overflow == 0 ? base : margin - (int) Math.round(shown);
        }
    }
}
