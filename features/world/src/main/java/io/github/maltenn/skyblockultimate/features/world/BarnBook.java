package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.Optional;

/** What the two asked, for one profile while the game runs. Silence from either NPC says nothing about the other. */
final class BarnBook {
    record Request(HikerFood food, boolean reminder, Optional<Vec3> origin, Instant time) {}

    TreasureHints.Hint hint;
    Request request;
    Long distance;
    boolean carried;
    int unknownHints, unknownRequests;
    private Instant expires;
    private boolean arrived;

    boolean treasure(TreasureHints.Hint next, Instant now) {
        if (next == null) {
            unknownHints++;
            return false;
        }
        hint = next;
        distance = null;
        arrived = false;
        expires = now.plusSeconds(1800);
        return true;
    }

    boolean expired(Instant now) {
        return hint != null && !now.isBefore(expires);
    }

    boolean approach(Optional<Vec3> feet, Instant now) {
        if (feet.isEmpty() || hint == null || hint.position().isEmpty()) {
            distance = null;
            return false;
        }
        var center = hint.position().get().center();
        var pos = feet.get();
        distance = Math.round(pos.distanceTo(center));
        // On the plateau above a cave is not there yet.
        if (arrived || Math.hypot(pos.x() - center.x(), pos.z() - center.z()) > 4
                || Math.abs(pos.y() - center.y()) > 6) return false;
        arrived = true;
        expires = now.plusSeconds(60);
        return true;
    }

    boolean ask(HikerFood food, boolean reminder, Optional<Vec3> origin, Instant now, boolean available) {
        if (food == null) {
            unknownRequests++;
            return false;
        }
        request = new Request(food, reminder, origin, now);
        carried = available;
        return true;
    }

    boolean requestExpired(Instant now) {
        return request != null && !now.isBefore(request.time().plusSeconds(600));
    }

    void inventory(boolean available, Optional<Vec3> feet) {
        // Losing the last matching stack near the conversation is only a hand-in estimate.
        if (carried && !available && request.origin().isPresent() && feet.isPresent()
                && feet.get().distanceTo(request.origin().get()) <= 5) request = null;
        carried = available;
    }

    void clearTreasure() {
        hint = null;
        distance = null;
        expires = null;
        arrived = false;
    }

    void clearRequest() {
        request = null;
        carried = false;
    }

    void reset() {
        clearTreasure();
        clearRequest();
        unknownHints = unknownRequests = 0;
    }
}
