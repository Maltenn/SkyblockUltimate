package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.foraging.CritterSight.Sighting;
import java.util.*;

/** Joins one snapshot only. Only text classifications survive between reads. */
final class LotumMatch {
    // Skysoft LotumHelper.kt measures from the frog's feet to the stand.
    private static final double SIDEWAYS = 1.5;
    private static final double REACH = 6;
    private record Pair(NameTag tag, BodySeen frog, double distance) {}

    private final TextMemo<Boolean> names = new TextMemo<>(name ->
            CritterKind.byName(name).orElse(null) == CritterKind.LOTUM
                    && ForagingPatterns.LOTUM_TAG.compiled().matcher(name).matches());
    private final TextMemo<Boolean> labels = new TextMemo<>(line ->
            ForagingPatterns.LOTUM_TAG.compiled().matcher(line).matches());

    List<Sighting> read(List<Mob> mobs, List<NameTag> tags, List<BodySeen> bodies) {
        names.begin(ForagingPatterns.CRITTER.compiled(), ForagingPatterns.LOTUM_TAG.compiled());
        labels.begin(ForagingPatterns.LOTUM_TAG.compiled());
        var found = new ArrayList<Sighting>();
        var usedTags = new HashSet<Integer>();
        var usedBodies = new HashSet<Integer>();
        for (Mob mob : mobs) {
            // MobReader already stripped the level and health and joined the body.
            if (mob.box().isEmpty() || !names.get(mob.name()) || !usedBodies.add(mob.id())) continue;
            found.add(new Sighting(mob.id(), CritterKind.LOTUM, mob.position(), mob.box(), true));
            // Mob exposes the joined lines but not their ids. Reserve the closest matching stand.
            NameTag joined = null;
            double best = REACH;
            for (NameTag tag : tags) {
                if (usedTags.contains(tag.id()) || !labels.get(tag.text())
                        || !mob.lines().contains(tag.text().strip())) continue;
                double d = tag.position().distanceTo(mob.position());
                if (d <= best) {
                    joined = tag;
                    best = d;
                }
            }
            if (joined != null) usedTags.add(joined.id());
        }
        if (bodies.isEmpty() || tags.isEmpty()) return found;
        var pairs = new ArrayList<Pair>();
        for (NameTag tag : tags) {
            if (usedTags.contains(tag.id()) || !labels.get(tag.text())) continue;
            Vec3 top = tag.position();
            for (BodySeen body : bodies) {
                if (!body.type().equals("minecraft:frog") || usedBodies.contains(body.id())) continue;
                Vec3 p = body.position();
                if (p.y() >= top.y() || Math.hypot(p.x() - top.x(), p.z() - top.z()) > SIDEWAYS) continue;
                double d = p.distanceTo(top);
                if (d <= REACH) pairs.add(new Pair(tag, body, d));
            }
        }
        pairs.sort(Comparator.comparingDouble(Pair::distance));
        for (Pair pair : pairs) {
            BodySeen frog = pair.frog();
            if (usedTags.contains(pair.tag().id()) || !usedBodies.add(frog.id())) continue;
            usedTags.add(pair.tag().id());
            found.add(new Sighting(frog.id(), CritterKind.LOTUM, frog.position(), Optional.of(frog.box()), false));
        }
        return found;
    }
}
