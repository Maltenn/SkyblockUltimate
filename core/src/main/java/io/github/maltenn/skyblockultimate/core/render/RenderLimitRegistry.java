package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The {@link RenderLimits} service: merges every feature's limits into the strictest set.
 * {@code platform} reads {@link #current()} and {@link #version()} to know when to re-plan.
 */
public final class RenderLimitRegistry implements RenderLimits {
    private final ClientThread thread;
    private final Set<Entry> entries = new LinkedHashSet<>();
    private Limits merged = Limits.NONE;
    private long version;

    public RenderLimitRegistry(ClientThread thread) {
        this.thread = Objects.requireNonNull(thread);
    }

    @Override
    public Handle apply(Limits limits) {
        thread.check("RenderLimits.apply");
        Entry entry = new Entry(Objects.requireNonNull(limits));
        entries.add(entry);
        remerge();
        return entry;
    }

    @Override
    public Limits current() {
        return merged;
    }

    /** Goes up by one every time {@link #current()} changes. */
    public long version() {
        return version;
    }

    private void remerge() {
        Limits next = Limits.NONE;
        for (Entry e : entries) {
            next = strictest(next, e.limits);
        }
        if (!next.equals(merged)) {
            merged = next;
            version++;
        }
    }

    /** Of each limit the stricter one; keep-lists and hidden particles are joined. */
    static Limits strictest(Limits a, Limits b) {
        List<String> keep = new ArrayList<>(a.keepNames());
        b.keepNames().stream().filter(n -> !keep.contains(n)).forEach(keep::add);
        Set<String> particles = new HashSet<>(a.hiddenParticles());
        particles.addAll(b.hiddenParticles());
        return new Limits(a.hideDecorativeStands() || b.hideDecorativeStands(),
                min(a.nameTagDistance(), b.nameTagDistance()), min(a.maxNameTags(), b.maxNameTags()), keep,
                min(a.maxDamageNumbers(), b.maxDamageNumbers()), min(a.maxItems(), b.maxItems()),
                a.hideOtherPlayers() || b.hideOtherPlayers(), particles,
                Math.min(a.particlePercent(), b.particlePercent()), a.hideBiteMarker() || b.hideBiteMarker());
    }

    /** The smaller limit, where 0 means none. */
    private static int min(int a, int b) {
        if (a == 0) {
            return b;
        }
        if (b == 0) {
            return a;
        }
        return Math.min(a, b);
    }

    private final class Entry implements Handle {
        private Limits limits;
        private boolean closed;

        Entry(Limits limits) {
            this.limits = limits;
        }

        @Override
        public void set(Limits next) {
            thread.check("RenderLimits.set");
            if (!closed) {
                limits = Objects.requireNonNull(next);
                remerge();
            }
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                entries.remove(this);
                remerge();
            }
        }
    }
}
