package io.github.maltenn.skyblockultimate.features.combat;

/** Keep a speculative recast separate so a rejected click cannot extend a known burn. */
final class AbilityAreaVeil {
    private Long start, click;
    private boolean confirmed;
    private long confirmedAt;

    void cast(long now) {
        click = now;
        if (!confirmed) start = now;
    }

    boolean confirm(long now, long window, boolean held) {
        if (click != null && now >= click && now - click <= window) {
            start = click;
        } else {
            if (!held || (confirmed && now - confirmedAt <= window)) return false;
            start = now;
        }
        click = null;
        confirmed = true;
        confirmedAt = now;
        return true;
    }

    long left(long now, long duration) {
        return start == null ? 0 : Math.max(0, duration - Math.max(0, now - start));
    }

    boolean confirmed(long now) {
        return confirmed && now >= start;
    }

    boolean expire(long now, long duration) {
        if (start == null || left(now, duration) > 0) return false;
        start = null;
        confirmed = false;
        return true;
    }
}
