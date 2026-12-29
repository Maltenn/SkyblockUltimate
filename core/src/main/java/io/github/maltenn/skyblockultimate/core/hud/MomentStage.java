package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.hud.HudMoments;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;

/** Which moment shows now and which wait, on UI time in milliseconds. One at a time of each kind. Client thread only. */
public final class MomentStage implements HudMoments {
    /** Waiting longer than this, for the ones before or for a menu to close, a moment is old news. */
    static final double WAIT_MS = 6000;
    static final int MOST = 3;

    /** The moment on screen and how long it has been there. */
    public record Playing(Moment moment, double age) {
    }

    private static final class Waiting {
        private final Moment moment;
        private double since = Double.NaN;

        private Waiting(Moment moment) {
            this.moment = moment;
        }
    }

    private static final class Lane {
        private final ArrayDeque<Waiting> waiting = new ArrayDeque<>();
        private Moment current;
        private double started;
        private double length;
    }

    private final ClientThread thread;
    private final Map<Kind, Lane> lanes = new EnumMap<>(Kind.class);

    public MomentStage(ClientThread thread) {
        this.thread = thread;
        for (Kind kind : Kind.values()) {
            lanes.put(kind, new Lane());
        }
    }

    @Override
    public void show(Moment moment) {
        thread.check("HudMoments.show");
        var waiting = lanes.get(moment.kind()).waiting;
        if (waiting.size() == MOST) {
            waiting.removeFirst();
        }
        waiting.addLast(new Waiting(moment));
    }

    /**
     * The moment of a kind to draw at {@code now}, or null.
     *
     * @param open whether the player can see it: behind a menu none begins, and one that began runs out
     */
    public Playing playing(Kind kind, double now, boolean open) {
        Lane lane = lanes.get(kind);
        if (lane.current != null && now - lane.started >= lane.length) {
            lane.current = null;
        }
        if (!lane.waiting.isEmpty()) {
            for (Waiting each : lane.waiting) {
                if (Double.isNaN(each.since)) {
                    each.since = now;
                }
            }
            lane.waiting.removeIf(each -> now - each.since > WAIT_MS);
        }
        if (open && lane.current == null && !lane.waiting.isEmpty()) {
            lane.current = lane.waiting.removeFirst().moment;
            lane.started = now;
            lane.length = length(lane.current);
        }
        return lane.current == null || !open ? null : new Playing(lane.current, now - lane.started);
    }

    /** How long a moment shows, in milliseconds. */
    public static double length(Moment moment) {
        return moment.kind() == Kind.LEVEL_UP ? LevelGrowth.of(moment.level(), moment.top()).length() : MomentMotion.LENGTH_MS;
    }

    /** What waits, for tests: the newest last. */
    public java.util.List<Moment> waiting() {
        return lanes.values().stream().flatMap(lane -> lane.waiting.stream()).map(each -> each.moment).toList();
    }
}
