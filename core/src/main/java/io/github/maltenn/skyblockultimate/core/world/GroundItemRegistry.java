package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Holds the latest read and whether anybody wants one. */
public final class GroundItemRegistry implements GroundItems {
    private final ClientThread thread;
    private int needs;
    private List<GroundItem> current = List.of();
    private final List<Claim> claims = new ArrayList<>();
    private Set<Integer> labelled = Set.of();
    private boolean available;

    public GroundItemRegistry(ClientThread thread) {
        this.thread = thread;
    }

    @Override
    public Subscription need() {
        thread.check("GroundItems.need");
        needs++;
        return new Subscription() {
            private boolean open = true;

            @Override
            public void close() {
                thread.check("GroundItems.close");
                if (!open) return;
                open = false;
                if (--needs == 0) current = List.of();
            }
        };
    }

    public boolean wanted() {
        thread.check("GroundItems.wanted");
        return needs > 0;
    }

    /** An unchanged read keeps the list that is there, so a feature can tell by identity. */
    public void update(List<GroundItem> items) {
        thread.check("GroundItems.update");
        if (needs > 0 && !current.equals(items)) current = List.copyOf(items);
    }

    private final class Claim implements Labels {
        private Set<Integer> ids = Set.of();
        private boolean open = true;

        @Override
        public void set(Set<Integer> next) {
            thread.check("GroundItems.label");
            if (!open || ids.equals(next)) return;
            ids = Set.copyOf(next);
            var all = new HashSet<Integer>();
            claims.forEach(claim -> all.addAll(claim.ids));
            if (!labelled.equals(all)) labelled = Set.copyOf(all);
        }

        @Override
        public void close() {
            set(Set.of());
            open = false;
            claims.remove(this);
        }
    }

    @Override
    public Labels label() {
        thread.check("GroundItems.label");
        var claim = new Claim();
        claims.add(claim);
        return claim;
    }

    @Override
    public Set<Integer> labelled() {
        thread.check("GroundItems.labelled");
        return labelled;
    }

    public void report(boolean value) {
        thread.check("GroundItems.report");
        available = value;
    }

    @Override
    public List<GroundItem> current() {
        thread.check("GroundItems.current");
        return current;
    }

    @Override
    public boolean available() {
        thread.check("GroundItems.available");
        return available;
    }
}
