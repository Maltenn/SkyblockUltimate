package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

record TreeScan(Pattern progress, Pattern cutters) {

    record Seen(int id, String type, int percent, boolean own, int cutters, Vec3 position) {}

    Optional<Seen> read(List<NameTag> tags, Vec3 player, String self, boolean anyTree, Integer finished) {
        Seen best = null;
        double nearest = Double.MAX_VALUE;
        for (var tag : tags) {
            if (finished != null && tag.id() == finished) continue;
            if (progress == TreePatterns.PROGRESS.compiled() && !tag.text().contains("TREE")) continue;
            var match = progress.matcher(tag.text());
            if (!match.matches()) continue;
            double distance = tag.position().distanceTo(player);
            if (best != null && best.own() && distance >= nearest) continue;
            int count = paired(tags, tag.position(), self);
            boolean own = count > 0;
            if (!own && (!anyTree || distance > 8 || best != null && best.own())) continue;
            if (best != null && best.own() == own && distance >= nearest) continue;
            try {
                int percent = Integer.parseInt(match.group("percent"));
                if (percent < 0 || percent > 100) continue;
                best = new Seen(tag.id(), match.group("type").toLowerCase(Locale.ROOT),
                        percent, own, count, tag.position());
                nearest = distance;
            } catch (NumberFormatException ignored) {
                // A substituted pattern can capture malformed digits.
            }
        }
        return Optional.ofNullable(best);
    }

    private int paired(List<NameTag> tags, Vec3 tree, String self) {
        for (var tag : tags) {
            Vec3 p = tag.position();
            if (Math.abs(p.y() - tree.y()) > 2.5 || Math.hypot(p.x() - tree.x(), p.z() - tree.z()) > .5) continue;
            var match = cutters.matcher(tag.text());
            if (!match.matches()) continue;
            if (self != null && self.equalsIgnoreCase(match.group("name"))) return 1;
            if (match.group("count") != null) {
                try {
                    int count = Integer.parseInt(match.group("count"));
                    if (count > 0) return count;
                } catch (NumberFormatException ignored) {
                    // Ignore an oversized player count.
                }
            }
        }
        return 0;
    }
}
