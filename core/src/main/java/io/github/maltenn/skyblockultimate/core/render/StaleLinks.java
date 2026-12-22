package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stale;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

/** Client-thread history of body/label pairs. No game objects survive a scan. */
public final class StaleLinks {
    private static final int CAP = 4096;

    private static final class Key {
        int id;

        Key(int id) {
            this.id = id;
        }

        @Override
        public int hashCode() {
            return id;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && id == key.id;
        }
    }

    private final Key lookup = new Key(0);
    private final Map<Key, Track> tracks = new HashMap<>();
    private long tick;
    private boolean overflow;
    private int hiddenNow;
    private int newlyHidden;
    private final IntPredicate firstHide;

    public StaleLinks() {
        this(id -> true);
    }

    /** Share first-hide accounting with the draw-time flash check, outside the scan. */
    public StaleLinks(IntPredicate firstHide) {
        this.firstHide = firstHide;
    }

    private static final class Track {
        final int id;
        final boolean tag;
        double x, y, z;
        boolean nearOrDead;
        boolean model;
        boolean mobHealth;
        boolean seen;
        boolean paired;
        boolean linked;
        int partner;
        boolean lost;
        boolean waiting;
        long since;
        double startX, startY, startZ;
        boolean hidden;
        boolean counted;

        Track(int id, boolean tag) {
            this.id = id;
            this.tag = tag;
        }

        boolean frozen(long tick, int grace) {
            double dx = x - startX;
            double dy = y - startY;
            double dz = z - startZ;
            if (!waiting || dx * dx + dy * dy + dz * dz > 0.05 * 0.05) {
                waiting = true;
                since = tick;
                startX = x;
                startY = y;
                startZ = z;
            }
            return tick - since >= grace;
        }
    }

    public void begin(long tick) {
        this.tick = tick;
        overflow = false;
        for (Track track : tracks.values()) {
            track.seen = false;
            track.paired = false;
            track.model = false;
        }
    }

    private Track find(int id) {
        lookup.id = id;
        return tracks.get(lookup);
    }

    private Track see(int id, boolean tag, double x, double y, double z) {
        if (overflow) return null;
        Track track = find(id);
        if (track == null || track.tag != tag) {
            if (track == null && tracks.size() >= CAP) {
                clear();
                overflow = true; // A partial scan could manufacture missing partners.
                return null;
            }
            track = new Track(id, tag);
            tracks.put(new Key(id), track);
        }
        track.seen = true;
        track.x = x;
        track.y = y;
        track.z = z;
        return track;
    }

    public void body(int id, double x, double y, double z, double distance, boolean dead) {
        Track body = see(id, false, x, y, z);
        if (body != null) body.nearOrDead = dead || distance <= 40;
    }

    public void tag(int id, double x, double y, double z) {
        see(id, true, x, y, z);
    }

    /** Models are also bodies. Report body first for distance and death information. */
    public void model(int id, double x, double y, double z, boolean mobHealth) {
        Track model = see(id, false, x, y, z);
        if (model != null) {
            model.model = true;
            model.mobHealth = mobHealth;
        }
    }

    private void pair(Track tag) {
        for (int gap = 1; gap <= 4; gap++) {
            Track body = find(tag.id - gap);
            if (body == null || body.tag || tag.y < body.y || tag.y > body.y + 4) continue;
            double dx = tag.x - body.x;
            double dz = tag.z - body.z;
            if (dx * dx + dz * dz > 1.5 * 1.5) continue;
            tag.paired = true;
            tag.partner = body.id;
            tag.nearOrDead = body.nearOrDead;
            if (!body.paired || tag.id < body.partner) body.partner = tag.id;
            body.paired = true;
            return;
        }
    }

    public void end(Stale rule) {
        tracks.values().removeIf(track -> !track.seen);
        for (Track track : tracks.values()) {
            if (track.tag) pair(track);
        }
        hiddenNow = 0;
        newlyHidden = 0;
        for (Track track : tracks.values()) {
            if (track.paired) {
                track.linked = true;
                track.lost = false;
            } else if (track.linked) {
                track.lost = find(track.partner) == null && (!track.tag || track.nearOrDead);
                track.linked = false;
            }
            // Even the shortest grace requires at least 20 ticks of observed mob health.
            boolean candidate = track.tag ? rule.tags() && track.lost
                    : rule.models() && track.model && !track.paired && (track.lost || track.mobHealth);
            if (!candidate) track.waiting = false;
            track.hidden = candidate && track.frozen(tick, rule.graceTicks());
            if (track.hidden) {
                hiddenNow++;
                if (!track.counted && firstHide.test(track.id)) newlyHidden++;
                track.counted = true;
            }
        }
    }

    public void forEachHidden(IntConsumer consumer) {
        if (hiddenNow == 0) return;
        for (Track track : tracks.values()) {
            if (track.hidden) consumer.accept(track.id);
        }
    }

    public int hiddenNow() { return hiddenNow; }
    public int newlyHidden() { return newlyHidden; }
    int tracked() { return tracks.size(); }

    public void clear() {
        tracks.clear();
        hiddenNow = 0;
        newlyHidden = 0;
    }
}
