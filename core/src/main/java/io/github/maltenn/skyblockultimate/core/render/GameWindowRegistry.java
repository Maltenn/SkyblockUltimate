package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.render.GameWindow;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class GameWindowRegistry implements GameWindow {
    /** No limit of ours. */
    public static final int NONE = Integer.MAX_VALUE;
    private final ClientThread thread;
    private final Map<Object, Integer> limits = new LinkedHashMap<>();
    private final Map<Object, Runnable> borderless = new LinkedHashMap<>();
    private int limit = NONE;
    private boolean pending;

    public GameWindowRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Subscription limitUnfocused(int framesPerSecond) {
        thread.check("GameWindow.limitUnfocused");
        if (framesPerSecond < 1) throw new IllegalArgumentException("At least one frame per second");
        var entry = new Object();
        limits.put(entry, framesPerSecond);
        lowest();
        return () -> {
            thread.check("GameWindow.limitUnfocused.close");
            limits.remove(entry);
            lowest();
        };
    }

    private void lowest() {
        limit = limits.values().stream().mapToInt(Integer::intValue).min().orElse(NONE);
    }

    /** The frame limit while another window has the focus, or {@link #NONE}. */
    public int unfocusedLimit() {
        return limit;
    }

    @Override
    public Subscription borderless(Runnable pickedExclusive) {
        thread.check("GameWindow.borderless");
        var entry = new Object();
        borderless.put(entry, Objects.requireNonNull(pickedExclusive));
        pending = true;
        return () -> {
            thread.check("GameWindow.borderless.close");
            borderless.remove(entry);
            if (borderless.isEmpty()) pending = false;
        };
    }

    /**
     * Once per tick with the game's own choice.
     *
     * @return whether to switch exclusive full screen off now
     */
    public boolean leaveExclusive(boolean exclusive) {
        thread.check("GameWindow.leaveExclusive");
        if (borderless.isEmpty()) return false;
        boolean first = pending;
        pending = false;
        if (!exclusive) return false;
        if (first) return true;
        for (Runnable picked : List.copyOf(borderless.values())) picked.run();
        return false;
    }
}
