package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** One profile, with sightings for the current island only. Tracker profiles isolate both labels. */
final class ParkQuestBook {
    private static final int LIMIT = 16;
    private ParkQuestChain open;
    private int done;
    // Mask of explicit observations while waiting for a profile id, including undone tasks.
    private int observed;
    /** The player has been with the first of two givers of the open quest. */
    private boolean met;
    private final List<Spot> spots = new ArrayList<>();

    ParkQuestChain open() {
        return open;
    }

    private static int bit(ParkQuestChain q) {
        return 1 << (q.index() - 1);
    }

    boolean done(ParkQuestChain q) {
        return (done & bit(q)) != 0;
    }

    List<String> completed() {
        return ParkQuestChain.ALL.stream().filter(this::done).map(ParkQuestChain::name).toList();
    }

    boolean gate(ParkQuestChain q) {
        if (done(q)) return false;
        int prior = bit(q) - 1;
        observed |= prior;
        boolean changed = open != q || (done & prior) != prior;
        done |= prior;
        if (open != q) met = false;
        open = q;
        return changed;
    }

    boolean met() {
        return met;
    }

    /** False when that was known. */
    boolean meet() {
        if (met) return false;
        met = true;
        return true;
    }

    boolean task(ParkQuestChain q, boolean finished) {
        observed |= bit(q);
        if (finished == done(q)) return false;
        done ^= bit(q);
        if (open == q && finished) open = null;
        return true;
    }

    void applyPending(ParkQuestBook pending) {
        observed |= pending.observed;
        done = (done & ~pending.observed) | pending.done;
        if (pending.open != null && !done(pending.open)) {
            met = pending.met || met && open == pending.open;
            open = pending.open;
        }
        if (open != null && done(open)) open = null;
    }

    boolean hasSpots() {
        return !spots.isEmpty();
    }

    void mergeSpots(ParkQuestBook pending) {
        pending.spots.forEach(this::merge);
    }

    String encode() {
        return "1:" + (open == null ? 0 : open.index()) + ":" + done + (open != null && met ? ":met" : "");
    }

    static ParkQuestBook decode(String state, String sightings) {
        var book = new ParkQuestBook();
        String[] fields = state.split(":");
        if ((fields.length == 3 || fields.length == 4) && fields[0].equals("1")) {
            try {
                int index = Integer.parseInt(fields[1]);
                int mask = Integer.parseInt(fields[2]);
                int size = ParkQuestChain.ALL.size();
                if (mask >= 0 && mask < (1 << size)) book.done = mask;
                if (index > 0 && index <= size) {
                    var q = ParkQuestChain.ALL.get(index - 1);
                    if (!book.done(q)) {
                        book.open = q;
                        book.met = fields.length == 4 && fields[3].equals("met");
                    }
                }
            } catch (NumberFormatException ignored) {
                // An invalid state never discards valid sightings.
            }
        }
        if (sightings.startsWith("1;")) {
            for (String entry : sightings.substring(2).split(";")) {
                String[] parts = entry.split(",");
                if (parts.length != 5 || ParkQuestChain.ALL.stream().noneMatch(q -> q.givers().contains(parts[0]))) continue;
                try {
                    var mean = new Vec3(Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                            Double.parseDouble(parts[3]));
                    int count = Integer.parseInt(parts[4]);
                    if (count > 0 && count <= 1_000_000 && valid(mean)) book.merge(new Spot(parts[0], mean, count));
                } catch (NumberFormatException ignored) {
                    // Skip just this entry.
                }
            }
        }
        return book;
    }

    record Spot(String npc, Vec3 mean, int count) {
        Vec3 position() {
            return rounded(mean);
        }

        String encode() {
            return npc + "," + mean.x() + "," + mean.y() + "," + mean.z() + "," + count;
        }
    }

    private static boolean valid(Vec3 p) {
        return Math.abs(p.x()) <= 30_000_000 && Math.abs(p.y()) <= 30_000_000 && Math.abs(p.z()) <= 30_000_000;
    }

    private static Vec3 rounded(Vec3 p) {
        return new Vec3(Math.round(p.x() * 2) * .5, Math.round(p.y() * 2) * .5, Math.round(p.z() * 2) * .5);
    }

    void learn(String npc, Vec3 point) {
        if (valid(point)) merge(new Spot(npc, rounded(point), 1));
    }

    private void merge(Spot next) {
        for (int i = 0; i < spots.size(); i++) {
            Spot old = spots.get(i);
            if (!old.npc.equals(next.npc) || old.mean.distanceTo(next.mean) > 4) continue;
            int count = old.count + next.count;
            double weight = (double) next.count / count;
            Vec3 a = old.mean;
            Vec3 b = next.mean;
            Vec3 mean = a.add((b.x() - a.x()) * weight, (b.y() - a.y()) * weight, (b.z() - a.z()) * weight);
            spots.set(i, new Spot(next.npc, mean, Math.min(count, 1_000_000)));
            return;
        }
        if (spots.size() == LIMIT) spots.removeFirst();
        spots.add(next);
    }

    Optional<Spot> nearest(ParkQuestChain quest, Vec3 player) {
        return spots.stream().filter(s -> quest.givers().contains(s.npc))
                .min(java.util.Comparator.comparingDouble(s -> player == null ? 0 : s.mean.distanceTo(player)));
    }

    Optional<Spot> nearest(String giver, Vec3 player) {
        return spots.stream().filter(s -> ParkQuestChain.giver(s.npc).equals(giver))
                .min(java.util.Comparator.comparingDouble(s -> player == null ? 0 : s.mean.distanceTo(player)));
    }

    String sightings() {
        return spots.stream().map(Spot::encode).collect(Collectors.joining(";", "1;", ""));
    }
}
