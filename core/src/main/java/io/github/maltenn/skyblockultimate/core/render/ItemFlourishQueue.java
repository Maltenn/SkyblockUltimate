package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.ItemFlourish;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Optional;

/** Only the last request in a client tick can be drawn. */
public final class ItemFlourishQueue implements ItemFlourish {
    private final ClientThread thread;
    private Request pending;
    private boolean available;

    public ItemFlourishQueue(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public void play(Request request) {
        thread.check("ItemFlourish.play");
        pending = request;
    }

    public Optional<Request> take() {
        thread.check("ItemFlourish.take");
        var request = pending;
        pending = null;
        return Optional.ofNullable(request);
    }

    public void report(boolean value) {
        thread.check("ItemFlourish.report");
        available = value;
    }

    @Override
    public boolean available() {
        thread.check("ItemFlourish.available");
        return available;
    }
}
