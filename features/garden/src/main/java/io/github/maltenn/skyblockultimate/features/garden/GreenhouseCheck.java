package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import java.util.*;

/** A layout against what stands in the beds, in the order of the layout's spots. */
record GreenhouseCheck(GreenhousePlan plan, List<State> states) {
    /** Height of the crops. The soil is one below. */
    static final int Y = 74;
    /** From a plot's centre to its north-west bed. */
    private static final int CORNER = 5;

    enum State {
        /** To plant, or a mutation that has not grown yet. */
        OPEN,
        /** Planted, or the mutation that was wanted. */
        DONE,
        /** Something else is there. */
        WRONG
    }

    /** A crop seen in the beds, by its block of the ten by ten. */
    record Seen(int x, int z, GreenhouseCrop crop) {}

    static Vec3 corner(PlotGrid.Cell plot) {
        return new Vec3((plot.col() - 2) * PlotGrid.SIZE - CORNER, Y, (plot.row() - 2) * PlotGrid.SIZE - CORNER);
    }

    static List<Seen> look(Vec3 corner, Mobs mobs, BlockArea beds) {
        var seen = new ArrayList<Seen>();
        for (var stand : mobs.heads()) {
            var p = stand.position();
            int x = (int) Math.floor(p.x() - corner.x()), z = (int) Math.floor(p.z() - corner.z());
            // A stand is lower than the head it shows.
            if (x < 0 || z < 0 || x >= GreenhousePlan.SIDE || z >= GreenhousePlan.SIDE || p.y() < Y - 3 || p.y() > Y + 5) continue;
            GreenhouseCrop.stand(mobs.headName(stand.id()), stand.item(), stand.texture())
                    .ifPresent(crop -> seen.add(new Seen(x, z, crop)));
        }
        for (int x = 0; x < GreenhousePlan.SIDE; x++) {
            for (int z = 0; z < GreenhousePlan.SIDE; z++) {
                var crop = beds.at((int) corner.x() + x, Y, (int) corner.z() + z).flatMap(GreenhouseCrop::block);
                if (crop.isPresent()) seen.add(new Seen(x, z, crop.get()));
            }
        }
        return seen;
    }

    static GreenhouseCheck of(GreenhousePlan plan, List<Seen> seen) {
        var states = new ArrayList<State>();
        for (var spot : plan.spots()) {
            var state = State.OPEN;
            for (var crop : seen) {
                if (!spot.covers(crop.x, crop.z)) continue;
                if (plan.same(spot.crop(), crop.crop)) {
                    state = State.DONE;
                    break;
                }
                state = State.WRONG;
            }
            states.add(state);
        }
        return new GreenhouseCheck(plan, List.copyOf(states));
    }

    List<Spot> spots(boolean grows, State state) {
        var found = new ArrayList<Spot>();
        for (int i = 0; i < states.size(); i++) {
            var spot = plan.spots().get(i);
            if (states.get(i) == state && spot.grows() == grows) found.add(spot);
        }
        return found;
    }

    int total(boolean grows) {
        return (int) plan.spots().stream().filter(s -> s.grows() == grows).count();
    }

    int done(boolean grows) {
        return spots(grows, State.DONE).size();
    }

    int wrong() {
        return (int) states.stream().filter(State.WRONG::equals).count();
    }

    /** Crops still to plant, most first. */
    Map<GreenhouseCrop, Integer> missing() {
        return GreenhousePlan.count(spots(false, State.OPEN).stream().map(Spot::crop).toList());
    }

    /** Everything is planted and nothing stands in the way. Mutations grow in their own time. */
    boolean complete() {
        return wrong() == 0 && done(false) == total(false);
    }
}
