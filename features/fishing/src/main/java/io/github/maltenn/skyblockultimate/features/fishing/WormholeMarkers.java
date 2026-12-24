package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class WormholeMarkers {
    static final int PURPLE = 0xFFC18AFF;
    private static final int GREEN = 0xFF7BE87B, GREY = 0xFF999999;
    private record Mark(Vec3 point, double radius, int colour, String label, boolean fill, boolean hide) {}
    private final MarkParticles cleanup;
    private final WorldShapes.Handle shapes;
    private final List<Mark> next = new ArrayList<>();
    private List<Mark> shown = List.of();
    private Vec3 beam, drawnBeam;

    WormholeMarkers(WorldShapes.Handle shapes, MarkParticles cleanup) {
        this.cleanup = cleanup;
        this.shapes = shapes;
    }

    void draw(WormholeRead read, long inside, boolean ring, boolean label, Vec3 player,
              boolean fill, boolean hide, List<Vec3> history, List<Vec3> listed, Vec3 target) {
        if (ring || label) {
            for (var s : read.spots) if (s.confirmed) {
                next.add(new Mark(s.centre, ring ? s.radius : 0, s.id == inside ? GREEN : PURPLE,
                        label ? "Wormhole" : null, ring && fill, ring && hide));
            }
        }
        if (player != null) {
            quiet(read, player, history, "Wormhole seen here");
            quiet(read, player, listed, "Wormhole may open");
        }
        beam = target;
        publish();
    }

    private void quiet(WormholeRead read, Vec3 player, List<Vec3> places, String label) {
        for (Vec3 p : places) if (player.distanceTo(p) <= 64 && !liveNear(read, p))
            next.add(new Mark(p, 0, GREY, label, false, false));
    }

    private boolean liveNear(WormholeRead read, Vec3 point) {
        for (var s : read.spots) if (s.confirmed && point.distanceTo(s.centre) <= 15) return true;
        return false;
    }

    void publish() {
        if (!next.equals(shown) || !Objects.equals(beam, drawnBeam)) {
            drawnBeam = beam;
            shown = List.copyOf(next);
            List<Shape> result = new ArrayList<>();
            for (Mark mark : shown) {
                if (mark.hide) cleanup.rim(mark.point, mark.radius, WormholeSignals.TYPES);
                if (mark.fill) result.add(new Shape.Round(mark.point, mark.radius, mark.colour, false));
                else if (mark.radius > 0)
                    result.addAll(LootshareRing.ring(mark.point.add(0, -.05, 0), mark.radius, 32, mark.colour));
                if (mark.label != null)
                    result.add(new Shape.Label(mark.point.add(0, .5, 0), mark.label, mark.colour, false, true));
            }
            if (beam != null) {
                // The arrows on the player show this direction already.
                result.add(new Shape.Beam(beam, PURPLE));
                result.add(new Shape.Label(beam.add(0, 1.5, 0), "Wormhole · Froggles", PURPLE, true, true));
            }
            shapes.set(result);
            cleanup.publish();
        }
        next.clear();
        beam = null;
    }
}
