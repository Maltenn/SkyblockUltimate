package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.stream.Collectors;

/** The player's own Shiny Pigs, from the click with the orb to the loot. A click counts only once an orb came of it. */
final class PigRuns {
    static final String ORB = "SHINY_ORB";
    /** The orb's skin in Hypixel's item list, for when that list has not loaded. */
    static final String ORB_SKIN = "82cde068e99a4f98c31f87b4cc06be14b229aca4f7281a416c7e2f553223db74";
    static final int MOST = 2;
    /** From the wiki, until an orb of the player's own ran out in front of us. */
    static final long LIFE = 90_000;
    private static final long CONFIRM = 2_500;
    /** How long past its time a pig stays when no message ends it. */
    private static final long SPARE = 60_000;
    private static final double ORB_REACH = 5;

    static final class Run {
        final int pig;
        final Vec3 orb;
        final long started;
        /** 0 or 1, so that two pigs keep their colours. */
        final int slot;
        boolean charged, warned;
        /** Null while the pig is out of sight. */
        Vec3 position;
        /** Where it was last seen. */
        Vec3 last;

        Run(int pig, Vec3 orb, long started, int slot, Vec3 position) {
            this.pig = pig;
            this.orb = orb;
            this.started = started;
            this.slot = slot;
            this.position = last = position;
        }
    }

    private static final class Click {
        final int pig;
        final Vec3 place;
        final long at;
        final Set<Integer> before;
        final int count;
        boolean paid;

        Click(int pig, Vec3 place, long at, Set<Integer> before, int count) {
            this.pig = pig;
            this.place = place;
            this.at = at;
            this.before = before;
            this.count = count;
        }
    }

    final List<Run> runs = new ArrayList<>();
    private final List<Click> clicks = new ArrayList<>();
    long life = LIFE;

    boolean busy() {
        return !runs.isEmpty() || !clicks.isEmpty();
    }

    void clear() {
        runs.clear();
        clicks.clear();
    }

    static boolean orb(HeadStand head) {
        return head.item().filter(ORB::equals).isPresent() || ORB_SKIN.equals(head.texture());
    }

    void click(int pig, Vec3 place, long now, int count, List<HeadStand> heads) {
        if (runs.stream().anyMatch(run -> run.pig == pig) || clicks.stream().anyMatch(click -> click.pig == pig)) return;
        clicks.add(new Click(pig, place, now, heads.stream().filter(PigRuns::orb).map(HeadStand::id)
                .collect(Collectors.toCollection(HashSet::new)), count));
    }

    /** The orbs left in the hand: one fewer means that Hypixel took the click. */
    void held(int count) {
        for (var click : clicks) if (count < click.count) click.paid = true;
    }

    /** @param pigs places of the pigs in sight by entity id. @return the runs that began now */
    List<Run> update(long now, List<HeadStand> heads, Map<Integer, Vec3> pigs) {
        var begun = new ArrayList<Run>();
        for (var clicked = clicks.iterator(); clicked.hasNext();) {
            var click = clicked.next();
            var stand = heads.stream().filter(PigRuns::orb).filter(head -> !click.before.contains(head.id()))
                    .filter(head -> head.position().distanceTo(click.place) <= ORB_REACH)
                    .min(Comparator.comparingDouble(head -> head.position().distanceTo(click.place)));
            boolean late = now - click.at > CONFIRM;
            if (stand.isEmpty() && !late) continue;
            clicked.remove();
            if (stand.isEmpty() && !click.paid) continue;
            stand.ifPresent(head -> clicks.forEach(other -> other.before.add(head.id())));
            // The head sits about a block and a half above the feet of its stand.
            Vec3 orb = stand.map(head -> head.position().add(0, 1.5, 0)).orElse(click.place.add(0, 1, 0));
            if (runs.size() >= MOST) runs.removeFirst();
            int slot = runs.stream().anyMatch(run -> run.slot == 0) ? 1 : 0;
            var run = new Run(click.pig, orb, click.at, slot, click.place);
            runs.add(run);
            begun.add(run);
        }
        runs.removeIf(run -> now - run.started > life + SPARE);
        for (var run : runs) {
            run.position = pigs.get(run.pig);
            if (run.position != null) run.last = run.position;
        }
        return begun;
    }

    long left(Run run, long now) {
        return Math.max(0, life - (now - run.started));
    }

    /** One orb is full: the one whose pig was last seen nearest to it. */
    void charged() {
        runs.stream().filter(run -> !run.charged).min(Comparator.comparingDouble(run ->
                run.last.distanceTo(run.orb))).ifPresent(run -> run.charged = true);
    }

    /** @return whether it was a pig we knew */
    boolean looted(Vec3 feet) {
        var run = runs.stream().min(Comparator.<Run>comparingInt(r -> r.charged ? 0 : 1)
                .thenComparingDouble(r -> feet == null ? 0 : feet.distanceTo(r.orb)));
        run.ifPresent(runs::remove);
        return run.isPresent();
    }

    /** The oldest ran out. @return how long it lived, when no other pig can be meant. A full orb may wait for longer. */
    OptionalLong expired(long now) {
        if (runs.isEmpty()) return OptionalLong.empty();
        boolean alone = runs.size() == 1;
        var run = runs.removeFirst();
        long lived = now - run.started;
        return alone && !run.charged && plausible(lived) ? OptionalLong.of(lived) : OptionalLong.empty();
    }

    static boolean plausible(long life) {
        return life >= 30_000 && life <= 600_000;
    }
}
