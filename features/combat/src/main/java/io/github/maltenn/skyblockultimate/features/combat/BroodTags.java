package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Map the reader's nearest-first Brood sightings back to their floating name lines. */
final class BroodTags {
    static final Optional<NameTagText.Edit> HIDE = Optional.of(NameTagText.Edit.hide());

    private BroodTags() {}

    static Map<Integer, String> hidden(List<Mob> nearby, List<NameTag> tags, Vec3 player, long range) {
        Map<Integer, String> result = new HashMap<>();
        NameTag nearest = null;
        for (Mob mob : nearby) {
            if (!mob.name().equals("Arachne's Brood") || player.distanceTo(mob.position()) > range) continue;
            NameTag tag = nameLine(mob, tags);
            if (tag == null) continue;
            if (nearest == null) nearest = tag;
            else if (tag.id() != nearest.id()) result.put(tag.id(), tag.text());
        }
        return result;
    }

    // A body and its stand have different IDs. Equal health can give several stands identical
    // text, so take the closest matching stand. Leave ambiguous stacks alone.
    private static NameTag nameLine(Mob mob, List<NameTag> tags) {
        String line = null;
        for (String text : mob.lines()) {
            if (!text.contains(mob.name())) continue;
            if (line != null) return null;
            line = text;
        }
        if (line == null) return null;
        NameTag best = null;
        double distance = Double.MAX_VALUE;
        Vec3 feet = mob.position();
        double top = mob.box().isPresent() ? mob.box().get().max().y() : feet.y();
        for (NameTag tag : tags) {
            if (!line.equals(tag.text().strip())) continue;
            // On steps the lower spider's label can be closer to the upper spider's feet.
            // Prefer a label directly overhead, as the shared mob reader does.
            Vec3 p = tag.position();
            double score = 4 * Math.hypot(p.x() - feet.x(), p.z() - feet.z()) + Math.abs(p.y() - top);
            if (score < distance) {
                distance = score;
                best = tag;
            } else if (score == distance) {
                best = null;
            }
        }
        return best;
    }
}
