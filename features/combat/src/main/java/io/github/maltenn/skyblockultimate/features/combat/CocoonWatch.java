package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Bounded encounter history. A chat event can confirm at most one newly arrived stand. */
final class CocoonWatch {
    record Cocoon(int standId, Vec3 position, String name, long firstSeenMillis, long startedMillis) {}
    record Ended(Cocoon cocoon, long lifetimeMillis, boolean hatched) {
        /** Whether it was seen from its start, so its time says how long a cocoon takes. */
        boolean whole() { return cocoon.startedMillis == cocoon.firstSeenMillis; }
    }
    record Update(List<Cocoon> live, List<Ended> ended) {}
    private record Missing(Cocoon cocoon, long gone) {}

    private static final Update EMPTY = new Update(List.of(), List.of());
    private final List<Cocoon> active = new ArrayList<>(8);
    private final List<Missing> missing = new ArrayList<>();
    private final List<Ended> ended = new ArrayList<>();
    private final Mob[] history = new Mob[128];
    private final long[] seen = new long[128];
    private final int[] previous = new int[64];
    private int previousCount;
    private int historySize;
    private String learned = "";
    private int confirmations;
    private long consumed = -1;
    private String ownName = "";
    private boolean others = true;
    private Update result = EMPTY;

    void arm(String name) {
        ownName = name;
        consumed = -1;
    }

    void others(boolean enabled) {
        others = enabled;
    }

    String texture() {
        return learned;
    }

    void clear() {
        active.clear();
        missing.clear();
        ended.clear();
        Arrays.fill(history, null);
        historySize = previousCount = confirmations = 0;
        learned = "";
        arm("");
        result = EMPTY;
    }

    Update update(List<HeadStand> heads, List<Mob> mobs, Optional<Vec3> player, Set<String> textures,
            boolean guess, long armedUntilMillis, long now) {
        if (player.isEmpty()) {
            clear();
            return EMPTY;
        }
        Vec3 origin = player.get();
        ended.clear();
        remember(mobs, now);
        int limit = Math.min(64, heads.size());
        for (int i = active.size() - 1; i >= 0; i--) {
            Cocoon c = active.get(i);
            HeadStand stand = find(heads, limit, c.standId);
            if (stand == null) {
                if (missing.size() >= 64) finish(missing.removeFirst(), false);
                missing.add(new Missing(c, now));
                active.remove(i);
            } else if (stand.position().distanceTo(origin) > 32) {
                active.remove(i);
            } else if (!stand.position().equals(c.position)) {
                active.set(i, new Cocoon(c.standId, stand.position(), c.name, c.firstSeenMillis, c.startedMillis));
            }
        }
        resolve(mobs, now);
        boolean armed = armedUntilMillis > now && consumed != armedUntilMillis;
        HeadStand candidate = null;
        if (armed) {
            for (int i = 0; i < limit; i++) {
                HeadStand h = heads.get(i);
                if (!eligible(h, origin) || previous(h.id())) continue;
                if (!known(h, textures) && (!guess || confirmations >= 2 || h.ageTicks().orElse(21) > 20
                        || nearest(h.position()) == null)) continue;
                if (candidate != null) {
                    candidate = null;
                    consumed = armedUntilMillis;
                    break;
                }
                candidate = h;
            }
            if (candidate != null && active.size() < 8) {
                consumed = armedUntilMillis;
                if (!known(candidate, textures)) {
                    confirmations = candidate.texture().equals(learned) ? confirmations + 1 : 1;
                    learned = candidate.texture();
                }
                add(candidate, ownName, now);
            }
        }
        previousCount = 0;
        for (int i = 0; i < limit; i++) {
            HeadStand h = heads.get(i);
            previous[previousCount++] = h.id();
            if (others && active.size() < 8 && eligible(h, origin) && known(h, textures)) add(h, "", now);
        }
        // Insertion sort avoids allocating a comparator on every world read.
        for (int i = 1; i < active.size(); i++) {
            for (int j = i; j > 0 && active.get(j).position.distanceTo(origin)
                    < active.get(j - 1).position.distanceTo(origin); j--) Collections.swap(active, j, j - 1);
        }
        if (!ended.isEmpty() || !result.ended.isEmpty() || changed()) {
            result = active.isEmpty() && ended.isEmpty() ? EMPTY : new Update(List.copyOf(active), List.copyOf(ended));
        }
        return result;
    }

    private boolean changed() {
        if (active.size() != result.live.size()) return true;
        for (int i = 0; i < active.size(); i++) if (active.get(i) != result.live.get(i)) return true;
        return false;
    }

    private static HeadStand find(List<HeadStand> heads, int limit, int id) {
        for (int i = 0; i < limit; i++) if (heads.get(i).id() == id) return heads.get(i);
        return null;
    }

    private boolean previous(int id) {
        for (int i = 0; i < previousCount; i++) if (previous[i] == id) return true;
        return false;
    }

    private static boolean eligible(HeadStand h, Vec3 origin) {
        return h.item().isEmpty() && !h.texture().isBlank() && h.position().distanceTo(origin) <= 32;
    }

    private boolean known(HeadStand h, Set<String> textures) {
        return textures.contains(h.texture()) || confirmations >= 2 && learned.equals(h.texture());
    }

    private void add(HeadStand h, String override, long now) {
        for (int i = 0; i < active.size(); i++) if (active.get(i).standId == h.id()) return;
        String name = override.isBlank() ? nearest(h.position()) : override;
        long age = h.ageTicks().orElse(0);
        active.add(new Cocoon(h.id(), h.position(), name == null ? "Mob" : name, now, age > 20 ? now - age * 50 : now));
    }

    private void remember(List<Mob> mobs, long now) {
        for (int i = historySize - 1; i >= 0; i--) {
            if (now - seen[i] <= 2000) continue;
            history[i] = history[--historySize];
            seen[i] = seen[historySize];
            history[historySize] = null;
        }
        for (int i = 0; i < Math.min(64, mobs.size()); i++) {
            Mob mob = mobs.get(i);
            if (mob.name().isBlank() || ("Lord Jawbus".equals(mob.name())
                    && mob.health().orElse(Long.MAX_VALUE) < 10_000_000)) continue;
            int slot = 0;
            while (slot < historySize && history[slot].id() != mob.id()) slot++;
            if (slot == history.length) {
                slot = 0;
                for (int j = 1; j < historySize; j++) if (seen[j] < seen[slot]) slot = j;
            } else if (slot == historySize) historySize++;
            history[slot] = mob;
            seen[slot] = now;
        }
    }

    private String nearest(Vec3 position) {
        double best = 2;
        String name = null;
        for (int i = 0; i < historySize; i++) {
            double distance = position.distanceTo(history[i].position());
            if (distance <= best) {
                best = distance;
                name = history[i].name();
            }
        }
        return name;
    }

    private void resolve(List<Mob> mobs, long now) {
        for (int i = missing.size() - 1; i >= 0; i--) {
            Missing m = missing.get(i);
            boolean hatched = false;
            if (now - m.gone <= 1000) {
                for (int j = 0; j < Math.min(64, mobs.size()); j++) {
                    Mob mob = mobs.get(j);
                    if (mob.name().equalsIgnoreCase(m.cocoon.name)
                            && mob.position().distanceTo(m.cocoon.position) <= 3) {
                        hatched = true;
                        break;
                    }
                }
            }
            if (hatched || now - m.gone >= 1000) finish(missing.remove(i), hatched);
        }
    }

    private void finish(Missing m, boolean hatched) {
        ended.add(new Ended(m.cocoon, m.gone - m.cocoon.firstSeenMillis, hatched));
    }
}
