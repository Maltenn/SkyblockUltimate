package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class PuddleRide {
    record Warning(long seconds, String source) {}

    private static final class Ride {
        final long start;
        long lastHop;
        int hops;
        boolean ribbit;
        boolean ambiguous;
        boolean warned;

        Ride(long now) {
            start = now;
        }

        void warn(long now, String source, Consumer<Warning> emit) {
            if (warned) return;
            warned = true;
            emit.accept(new Warning((now - start) / 1000, source));
        }
    }

    private final ArrayDeque<Ride> rides = new ArrayDeque<>();

    void caught(long now) {
        if (rides.size() < 4) rides.addLast(new Ride(now));
        if (rides.size() > 1) for (Ride ride : rides) ride.ambiguous = true;
    }

    void perfect() {
        rides.pollFirst();
    }

    void clear() {
        rides.clear();
    }

    boolean running() {
        return !rides.isEmpty();
    }

    long seconds(long now) {
        return (now - rides.getFirst().start) / 1000;
    }

    long hops() {
        Ride ride = rides.peekFirst();
        return ride == null || ride.ambiguous ? 0 : ride.hops;
    }

    void tick(long now, long delay, Consumer<Warning> emit) {
        while (running() && seconds(now) >= 60) rides.removeFirst();
        for (Ride ride : rides) {
            if (now - ride.start >= delay * 1000) ride.warn(now, "timer", emit);
        }
    }

    void hooked(long now, Consumer<Warning> emit) {
        if (rides.size() == 1 && !rides.getFirst().ambiguous) rides.getFirst().warn(now, "landing", emit);
    }

    void read(List<NameTag> tags, long now, Consumer<Warning> emit) {
        if (rides.size() != 1) return;
        Ride ride = rides.getFirst();
        if (ride.ambiguous || ride.hops == 5 && ride.warned) return;
        boolean hop = false;
        boolean wait = false;
        var hopping = CreatureRoutePatterns.HOP.compiled().matcher("");
        var waiting = CreatureRoutePatterns.WAIT.compiled().matcher("");
        List<Vec3> places = new ArrayList<>();
        for (NameTag tag : tags) {
            if (hopping.reset(tag.text()).matches()) hop = true;
            else if (waiting.reset(tag.text()).matches()) wait = true;
            else continue;
            for (Vec3 other : places) {
                if (tag.position().distanceTo(other) > 6) {
                    ride.ambiguous = true;
                    return;
                }
            }
            places.add(tag.position());
        }
        if (hop && !ride.ribbit && ride.hops < 5 && (ride.hops == 0 || now - ride.lastHop >= 2000)) {
            ride.hops++;
            ride.lastHop = now;
        }
        ride.ribbit = hop;
        if (!hop && wait && ride.hops == 5) ride.warn(now, "landing", emit);
    }
}
