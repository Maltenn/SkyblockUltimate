package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WornItem;
import java.util.*;

final class ShaftCorpses {
    static final int LIMIT = 8;
    record Spot(CorpseType type, Vec3 feet) {
        Vec3 marker() { return feet.add(0, 1, 0); }
    }
    record Saved(Spot spot, boolean seen, boolean looted) {}

    private final Map<Spot, Saved> known = new LinkedHashMap<>();
    private final Set<Spot> live = new HashSet<>();
    private Set<Spot> previous = Set.of();
    private static final double CLICK = 1.5, SAME = 1.5;
    private Spot clicked;
    private int found;
    private int looted;

    ShaftCorpses(List<Saved> saved) {
        merge(saved);
    }

    void merge(List<Saved> saved) {
        for (Saved row : saved) {
            Saved current = known.get(row.spot());
            if (current == null && known.size() >= LIMIT) continue;
            if (current != null && (current.looted() || current.seen() && !row.looted())) continue;
            known.put(row.spot(), row);
            if (row.seen() && (current == null || !current.seen())) found++;
            if (row.looted()) looted++;
        }
    }

    Collection<Saved> rows() { return known.values(); }
    int found() { return found; }
    int looted() { return looted; }
    boolean foundLive(Spot spot) { return live.contains(spot); }

    /** The exact place. A stand that moved a little, or came back after a restart, is the corpse known already. */
    private Spot spot(CorpseType type, Vec3 p) {
        for (Spot spot : known.keySet()) {
            if (spot.type() == type && spot.feet().distanceTo(p) <= SAME) return spot;
        }
        return new Spot(type, p);
    }

    List<Spot> read(List<WornItem> items) {
        if (items.isEmpty()) {
            previous = Set.of();
            return List.of();
        }
        Set<Spot> visible = new HashSet<>();
        List<Spot> added = new ArrayList<>();
        for (var item : items) {
            var type = CorpseType.ofHelmet(item.item());
            if (type.isEmpty()) continue;
            Spot spot = spot(type.get(), item.position());
            var row = known.get(spot);
            if (row == null) {
                if (known.size() >= LIMIT) continue;
                known.put(spot, new Saved(spot, false, false));
            } else if (row.seen()) continue;
            if (item.inSight() && visible.add(spot) && previous.contains(spot)) {
                known.put(spot, new Saved(spot, true, false));
                found++;
                live.add(spot);
                added.add(spot);
            }
        }
        previous = visible;
        return added;
    }

    /** A click reaches only a corpse in front of the player, so it finds it at once. Returns it when it was new. */
    Optional<Spot> click(Vec3 at, List<WornItem> latest) {
        clicked = null;
        double best = CLICK;
        for (var item : latest) {
            var type = CorpseType.ofHelmet(item.item());
            double distance = item.position().distanceTo(at);
            if (type.isEmpty() || distance > best) continue;
            best = distance;
            clicked = spot(type.get(), item.position());
        }
        if (clicked == null) return Optional.empty();
        var row = known.get(clicked);
        if (row != null && row.seen() || row == null && known.size() >= LIMIT) return Optional.empty();
        known.put(clicked, new Saved(clicked, true, false));
        found++;
        live.add(clicked);
        return Optional.of(clicked);
    }

    /** The loot came from the corpse just clicked when the types agree. Else the nearest one of the type gave it. */
    boolean loot(CorpseType type, Vec3 player, List<WornItem> latest) {
        var own = clicked == null || clicked.type() != type ? null : known.get(clicked);
        clicked = null;
        if (own != null && !own.looted() && own.spot().feet().distanceTo(player) <= 6) {
            markLooted(own);
            return true;
        }
        Saved nearest = null;
        double best = 6;
        for (Saved row : known.values()) {
            if (row.spot().type() != type) continue;
            double distance = row.spot().feet().distanceTo(player);
            if (distance <= best) {
                best = distance;
                nearest = row;
            }
        }
        // A chat header may arrive before this activation's first entity event.
        if (nearest == null && known.size() < LIMIT) {
            for (var item : latest) {
                if (!item.item().equals(type.helmet())) continue;
                double distance = item.position().distanceTo(player);
                if (distance <= best) {
                    best = distance;
                    nearest = new Saved(spot(type, item.position()), false, false);
                }
            }
        }
        if (nearest == null || nearest.looted()) return false;
        markLooted(nearest);
        return true;
    }

    private void markLooted(Saved row) {
        if (!row.seen()) found++;
        looted++;
        known.put(row.spot(), new Saved(row.spot(), true, true));
    }

    boolean reconcile(Map<CorpseType, Integer> counts) {
        boolean changed = false;
        for (var entry : counts.entrySet()) {
            int missing = entry.getValue();
            Saved only = null;
            int candidates = 0;
            for (Saved row : known.values()) {
                if (row.spot().type() != entry.getKey() || !row.seen()) continue;
                if (row.looted()) missing--;
                else {
                    candidates++;
                    only = row;
                }
            }
            if (missing > 0 && candidates == 1) {
                markLooted(only);
                changed = true;
            }
        }
        return changed;
    }

    Spot next(Vec3 player) {
        Spot nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Saved row : known.values()) {
            if (!row.seen() || row.looted()) continue;
            double distance = row.spot().feet().distanceTo(player);
            if (distance < best) {
                best = distance;
                nearest = row.spot();
            }
        }
        return nearest;
    }
}
