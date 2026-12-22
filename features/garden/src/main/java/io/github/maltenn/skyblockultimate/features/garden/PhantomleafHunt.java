package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class PhantomleafHunt {
    static final String DRUM = "minecraft:block.note_block.basedrum";
    record Reading(Vec3 feet, Vec3 sound, long time, double distance) {}

    private PhantomleafField field;
    private Reading last;
    private long started;
    private long restartedUntil;
    private boolean located;

    void start(long now) {
        field = new PhantomleafField();
        started = now;
        restartedUntil = 0;
        last = null;
        located = false;
    }

    boolean running() { return field != null; }

    boolean end() {
        if (!running()) return false;
        field = null;
        last = null;
        return true;
    }

    boolean expired(long now, long seconds) {
        return running() && now - (last == null ? started : last.time()) >= seconds * 1000;
    }

    Set<PhantomleafField.Spot> spots() { return running() ? field.spots() : Set.of(); }
    Reading reading() { return last; }
    boolean restarted(long now) { return running() && now < restartedUntil; }

    boolean firstLocation() {
        if (located || spots().size() != 1) return false;
        located = true;
        return true;
    }

    boolean hear(SoundHeard sound, Optional<Vec3> position, double tolerance) {
        if (!running() || !DRUM.equals(sound.id()) || position.isEmpty()
                || !(sound.pitch() >= 0.61f && sound.pitch() <= 0.62f)
                || !(sound.volume() > 0 && sound.volume() < 1)) return false;
        var feet = position.get();
        if (last != null && sound.atMillis() - last.time() < 80 && sameBlock(last.feet(), feet)) return false;
        // The volume was measured where the server last saw the player. As in SkyHanni's
        // PhantomleafSolver.kt, only a second drum on the same spot is exact enough to use.
        boolean still = last != null && last.feet().x() == feet.x() && last.feet().z() == feet.z();
        last = new Reading(feet, sound.position(), sound.atMillis(), 30 * (1.0 - sound.volume()));
        if (still && field.narrow(feet, last.distance(), tolerance)) restartedUntil = last.time() + 5000;
        return true;
    }

    private static boolean sameBlock(Vec3 a, Vec3 b) {
        return Math.floor(a.x()) == Math.floor(b.x()) && Math.floor(a.y()) == Math.floor(b.y())
                && Math.floor(a.z()) == Math.floor(b.z());
    }
}
