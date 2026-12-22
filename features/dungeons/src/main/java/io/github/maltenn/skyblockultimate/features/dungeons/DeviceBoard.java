package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;

/** Completion belongs to this phase. A tag already active at discovery is silent. */
abstract class DeviceBoard {
    record Completion(String how, boolean byYou, double seconds) {}

    private long start;
    private long until;
    private boolean finished;
    private Completion pending;

    boolean finished() { return finished; }
    boolean showingDone(long now) { return finished && now < until; }
    double seconds(long now) { return (now - start) / 1000.0; }

    Completion takeCompletion() {
        var result = pending;
        pending = null;
        return result;
    }

    void begin(long now, boolean active) {
        start = now;
        finished = active;
    }

    void complete(String how, boolean own, long now) {
        if (finished) return;
        finished = true;
        until = now + 3000;
        pending = new Completion(how, own, seconds(now));
    }

    static boolean active(List<NameTag> tags, Vec3 centre) {
        double nearest = 16;
        boolean active = false;
        for (var tag : tags) {
            double distance = tag.position().distanceTo(centre);
            if (distance > nearest) continue;
            boolean done = DevicePatterns.ACTIVE.compiled().matcher(tag.text()).matches();
            if (!done && !GoldorPatterns.DEVICE.compiled().matcher(tag.text()).matches()) continue;
            nearest = distance;
            active = done;
        }
        return active;
    }
}
