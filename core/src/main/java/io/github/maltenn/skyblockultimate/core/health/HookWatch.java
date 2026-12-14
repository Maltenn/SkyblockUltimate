package io.github.maltenn.skyblockultimate.core.health;

import java.util.Objects;

/**
 * Tracks whether one hook into the game works, and tells its user when to fall back to polling.
 *
 * <p>A hook into Minecraft's code can fail to apply when another mod changes the same code or
 * Minecraft changed. That must degrade the mod, never crash the game: as long as a hook has not
 * proven itself by firing, whatever it was meant to announce is checked every few ticks instead.
 * Even a working hook is double-checked at a slow interval, which catches a hook that covers only
 * some of its targets. Client thread only.
 */
public final class HookWatch {
    /** Ticks between checks while the hook is missing or has not fired yet (half a second). */
    public static final int FAST_POLL_TICKS = 10;
    /** Ticks between safety checks while the hook works (five seconds). */
    public static final int SLOW_POLL_TICKS = 100;

    public enum Status { WORKING, UNPROVEN, MISSING }

    private final String name;
    private boolean applied = true;
    private boolean fired;

    public HookWatch(String name) {
        this.name = Objects.requireNonNull(name);
    }

    /** Records at startup whether the hook's code was installed at all. */
    public void applied(boolean isApplied) {
        applied = isApplied;
    }

    /** Called by the hook itself each time it runs. */
    public void fired() {
        fired = true;
    }

    public Status status() {
        if (!applied) {
            return Status.MISSING;
        }
        return fired ? Status.WORKING : Status.UNPROVEN;
    }

    /** Whether the state behind this hook should be re-read on this tick without waiting for it. */
    public boolean pollDue(long tick) {
        return tick % (status() == Status.WORKING ? SLOW_POLL_TICKS : FAST_POLL_TICKS) == 0;
    }

    public String name() {
        return name;
    }

    @Override
    public String toString() {
        return name + " " + switch (status()) {
            case WORKING -> "working";
            case UNPROVEN -> "not seen yet (polling)";
            case MISSING -> "MISSING (polling)";
        };
    }
}
