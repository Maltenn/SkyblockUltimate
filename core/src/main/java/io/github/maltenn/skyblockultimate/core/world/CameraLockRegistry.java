package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.world.CameraInput;
import io.github.maltenn.skyblockultimate.api.world.CameraLockReleased;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Recompute on owner changes so the platform can read a cached lock each tick. */
public final class CameraLockRegistry implements CameraInput {
    private final ClientThread thread;
    private final Consumer<CameraLockReleased> post;
    private final List<Entry> entries = new ArrayList<>();
    private Lock current = Lock.NONE;
    private boolean available, locked;

    public CameraLockRegistry(ClientThread thread, Consumer<CameraLockReleased> post) {
        this.thread = thread;
        this.post = post;
    }

    @Override
    public Handle lock(Lock lock) {
        thread.check("CameraInput.lock");
        Entry entry = new Entry();
        entry.lock = Objects.requireNonNull(lock);
        entries.add(entry);
        merge();
        return entry;
    }

    public Lock current() { return current; }

    @Override
    public boolean available() { return available; }

    @Override
    public boolean locked() { return locked; }

    public void report(boolean healthy, boolean applied) {
        thread.check("CameraInput.report");
        available = healthy;
        locked = applied;
    }

    public void released(String reason) {
        thread.check("CameraInput.released");
        if (!current.active()) return;
        for (Entry entry : entries) entry.lock = Lock.NONE;
        current = Lock.NONE;
        locked = false;
        post.accept(new CameraLockReleased(reason));
    }

    private void merge() {
        boolean yaw = false, pitch = false, menu = false;
        double kept = 1;
        for (Entry entry : entries) {
            Lock lock = entry.lock;
            yaw |= lock.yaw();
            pitch |= lock.pitch();
            menu |= lock.active() && lock.releaseOnMenu();
            if (lock.active()) kept = Math.min(kept, lock.kept());
        }
        current = yaw || pitch ? new Lock(yaw, pitch, menu, kept) : Lock.NONE;
    }

    private final class Entry implements Handle {
        private Lock lock;

        @Override
        public void set(Lock next) {
            thread.check("CameraInput.set");
            if (lock == null || lock.equals(next)) return;
            lock = Objects.requireNonNull(next);
            merge();
        }

        @Override
        public void close() {
            thread.check("CameraInput.close");
            if (entries.remove(this)) {
                lock = null;
                merge();
            }
        }
    }
}
