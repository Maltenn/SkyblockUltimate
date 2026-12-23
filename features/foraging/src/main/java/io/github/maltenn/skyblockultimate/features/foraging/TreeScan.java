package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

final class TreeScan {
    private final Pattern progress;
    private final Pattern cutters;
    /** What every progress tag holds, or null. */
    private final String literal;
    private final TextMemo<Progress> readings = new TextMemo<>(this::parse);

    TreeScan(Pattern progress, Pattern cutters) {
        this.progress = progress;
        this.cutters = cutters;
        // A corrected expression may have lost the anchor.
        var declared = TreePatterns.PROGRESS;
        literal = declared.regex().equals(progress.pattern()) ? declared.anchor().orElse(null) : null;
    }

    boolean uses(Pattern progress, Pattern cutters) {
        return this.progress == progress && this.cutters == cutters;
    }

    private record Progress(String type, int percent) {}

    private Progress parse(String text) {
        var match = progress.matcher(text);
        if (!match.matches()) return null;
        try {
            int percent = Integer.parseInt(match.group("percent"));
            if (percent >= 0 && percent <= 100) {
                return new Progress(match.group("type").toLowerCase(Locale.ROOT), percent);
            }
        } catch (NumberFormatException ignored) {
            // A substituted pattern can capture malformed digits.
        }
        return null;
    }

    record Seen(int id, String type, int percent, boolean own, int cutters, Vec3 position) {}

    Optional<Seen> read(List<NameTag> tags, Vec3 player, String self, boolean anyTree, Integer finished) {
        readings.begin();
        Seen best = null;
        double nearest = Double.MAX_VALUE;
        for (var tag : tags) {
            if (finished != null && tag.id() == finished) continue;
            if (literal != null && !tag.text().contains(literal)) continue;
            var value = readings.get(tag.text());
            if (value == null) continue;
            double distance = tag.position().distanceTo(player);
            if (best != null && best.own() && distance >= nearest) continue;
            int count = paired(tags, tag.position(), self);
            boolean own = count > 0;
            if (!own && (!anyTree || distance > 8 || best != null && best.own())) continue;
            if (best != null && best.own() == own && distance >= nearest) continue;
            best = new Seen(tag.id(), value.type(), value.percent(), own, count, tag.position());
            nearest = distance;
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
