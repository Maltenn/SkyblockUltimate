package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import java.util.*;

record SlayerCleanupTags(boolean others, boolean pups, boolean full, Set<String> keep) {
    static Set<String> names(String csv) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : csv.split(",")) names.add(name.strip());
        return names;
    }

    /** An ordinary mob nobody has hit yet. Anything rare, and a miniboss, keeps its name. */
    private boolean untouched(Mob mob) {
        return mob.health().isPresent() && mob.health().equals(mob.maxHealth()) && mob.spawnedBy().isEmpty()
                && !keep.contains(mob.name()) && !MinibossRoster.known(mob.name())
                && !MobHighlight.roamer(mob.name())
                && !SpecialPatterns.CORRUPTED.compiled().matcher(mob.name()).matches()
               ;
    }

    Set<Integer> hidden(SlayerLevels line, List<Mob> mobs, List<NameTag> tags) {
        Set<Integer> result = new HashSet<>();
        Set<Integer> protectedIds = new HashSet<>();
        for (Mob mob : mobs) {
            boolean chosen = mob.boss()
                    ? others && !mob.ownedByPlayer() && mob.spawnedBy().isPresent()
                        && !keep.contains(mob.spawnedBy().get()) && SlayerLevels.fromBoss(mob.name()) != null
                    : full && untouched(mob) || pups && line == SlayerLevels.WOLF && SlayerCleanupPatterns.PUP.compiled().matcher(mob.name()).find();
            if (!chosen && !mob.boss()) continue;
            for (NameTag tag : tags) {
                if (!mob.lines().contains(tag.text())) continue;
                var p = mob.position();
                var t = tag.position();
                if (t.y() < p.y() || t.y() > p.y() + 4 || Math.hypot(t.x() - p.x(), t.z() - p.z()) > 1.5) continue;
                if (!chosen) protectedIds.add(tag.id());
                else if (FightPatterns.timer(List.of(tag.text())).isEmpty()
                        && !FightPatterns.HITS.compiled().matcher(tag.text()).find()) result.add(tag.id());
            }
        }
        // Identical lines can overlap when two bosses stand together.
        result.removeAll(protectedIds);
        return result;
    }
}
