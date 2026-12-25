package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.ReeledItem;
import io.github.maltenn.skyblockultimate.api.world.ReeledItems;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;

/** Holds the latest read and whether anybody wants one. */
public final class ReeledItemRegistry implements ReeledItems {
    private final ClientThread thread;
    private int needs;
    private List<ReeledItem> current = List.of();
    private boolean available;

    public ReeledItemRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Subscription need() {
        thread.check("ReeledItems.need");
        needs++;
        return new Subscription() {
            private boolean open = true;

            @Override
            public void close() {
                thread.check("ReeledItems.close");
                if (!open) return;
                open = false;
                if (--needs == 0) current = List.of();
            }
        };
    }

    public boolean wanted() {
        thread.check("ReeledItems.wanted");
        return needs > 0;
    }

    public void update(List<ReeledItem> items) {
        thread.check("ReeledItems.update");
        if (needs > 0 && !current.equals(items)) current = List.copyOf(items);
    }

    public void report(boolean value) {
        thread.check("ReeledItems.report");
        available = value;
    }

    @Override
    public List<ReeledItem> current() {
        thread.check("ReeledItems.current");
        return current;
    }

    @Override
    public boolean available() {
        thread.check("ReeledItems.available");
        return available;
    }
}
