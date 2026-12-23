package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.render.Screenshots;
import io.github.maltenn.skyblockultimate.core.ClientThread;

public final class ScreenshotRegistry implements Screenshots {
    private final ClientThread thread;
    private int requests;
    private boolean available;

    public ScreenshotRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Subscription copyOnSave() {
        thread.check("Screenshots.copyOnSave");
        requests++;
        return new Subscription() {
            private boolean closed;
            @Override public void close() {
                thread.check("Screenshots.close");
                if (!closed) requests--;
                closed = true;
            }
        };
    }

    public boolean requested() {
        thread.check("Screenshots.requested");
        return requests > 0;
    }

    @Override public boolean available() {
        thread.check("Screenshots.available");
        return available;
    }

    public void report(boolean healthy) {
        thread.check("Screenshots.report");
        available = healthy;
    }
}
