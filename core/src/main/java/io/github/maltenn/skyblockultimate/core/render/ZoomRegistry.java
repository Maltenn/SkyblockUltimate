package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.CameraZoom;
import io.github.maltenn.skyblockultimate.api.render.ZoomEnded;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Client-thread input state, independent of Minecraft and of the frame rate. */
public final class ZoomRegistry implements CameraZoom {
    private final ClientThread thread;
    private final SimpleEventBus events;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;
    private boolean engaged;
    private boolean latched;
    private boolean pressed;
    private long pressStartNanos;
    private long lastFrameNanos = Long.MIN_VALUE;
    private double target = 1;
    private double current = 1;
    private double sessionLevel;
    private int transitionMillis;
    private long version;

    public ZoomRegistry(ClientThread thread, SimpleEventBus events) {
        this.thread = thread;
        this.events = events;
    }

    @Override
    public Handle apply(Config config) {
        thread.check("CameraZoom.apply");
        Entry entry = new Entry();
        entry.set(config);
        return entry;
    }

    private final class Entry implements Handle {
        private Config config;
        private boolean closed;

        @Override
        public void set(Config value) {
            thread.check("CameraZoom.set");
            if (closed) return;
            config = Objects.requireNonNull(value);
            entries.remove(this);
            entries.add(this);
            transitionMillis = config.transitionMillis();
            version++;
        }

        @Override
        public void close() {
            thread.check("CameraZoom.close");
            if (closed) return;
            closed = true;
            entries.remove(this);
            if (entries.isEmpty()) cancel();
            else transitionMillis = config().transitionMillis();
        }
    }

    public Config config() {
        thread.check("CameraZoom.config");
        return entries.isEmpty() ? null : entries.getLast().config;
    }

    public int handles() { thread.check("CameraZoom.handles"); return entries.size(); }
    public long version() { thread.check("CameraZoom.version"); return version; }

    @Override
    public boolean available() { thread.check("CameraZoom.available"); return available; }

    @Override
    public boolean zoomed() { thread.check("CameraZoom.zoomed"); return engaged; }

    @Override
    public double magnification() { thread.check("CameraZoom.magnification"); return current; }

    @Override
    public double target() { thread.check("CameraZoom.target"); return engaged ? target : 1; }

    @Override
    public double sessionLevel() {
        thread.check("CameraZoom.sessionLevel");
        return sessionLevel;
    }

    @Override
    public void rememberSession(double level) {
        thread.check("CameraZoom.rememberSession");
        if (level >= 2 && level <= 16) sessionLevel = level;
    }

    public void report(boolean value) {
        thread.check("CameraZoom.report");
        available = value;
    }

    public void key(boolean down, long nanos) {
        Config active = config();
        if (active == null || down == pressed) return;
        pressed = down;
        if (down) {
            pressStartNanos = nanos;
            if (latched) end();
            else engage(active, active.mode().equals("toggle"));
        } else if (engaged && !latched) {
            if (active.mode().equals("smart") && nanos - pressStartNanos < 250_000_000L) latched = true;
            else end();
        }
    }

    public void command() {
        Config active = config();
        if (active == null) return;
        if (engaged) end();
        else engage(active, true);
    }

    private void engage(Config active, boolean latch) {
        engaged = true;
        latched = latch;
        target = active.start();
    }

    public void cancel() {
        thread.check("CameraZoom.cancel");
        pressed = false;
        if (engaged) end();
    }

    private void end() {
        engaged = false;
        latched = false;
        events.post(new ZoomEnded(target));
    }

    public boolean scroll(double vertical) {
        Config active = config();
        if (!engaged || !active.scroll() || vertical == 0 || !Double.isFinite(vertical)) return false;
        // Keep every selectable target valid as a remembered Config.start.
        target = Math.clamp(ZoomMotion.stepped(target, active.step(), vertical > 0 ? 1 : -1), 2, 16);
        return true;
    }

    public double frame(long nanos) {
        return frame(nanos, false);
    }

    /** @param still reduced motion: the zoom is there at once */
    public double frame(long nanos, boolean still) {
        thread.check("CameraZoom.frame");
        long elapsed = lastFrameNanos == Long.MIN_VALUE ? 0 : nanos - lastFrameNanos;
        lastFrameNanos = nanos;
        current = ZoomMotion.follow(current, engaged ? target : 1, elapsed, still ? 0 : transitionMillis);
        return current;
    }

    public double sensitivity() {
        Config active = config();
        return active != null && current > 1 ? ZoomMotion.sensitivity(active.mouse(), current) : 1;
    }

    /** Whether the hand is left out now: from the press until the release, not during the glide back. */
    public boolean hidesHand() {
        thread.check("CameraZoom.hidesHand");
        return engaged && config().hideHand();
    }

    public boolean cinematic() {
        thread.check("CameraZoom.cinematic");
        return engaged && config().mouse().equals("cinematic");
    }
}
