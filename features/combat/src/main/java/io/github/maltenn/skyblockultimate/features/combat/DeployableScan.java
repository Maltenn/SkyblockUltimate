package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** One snapshot. A null deadline means an orb head with no visible timer. */
record DeployableScan(Pattern timer, Pattern owner) {
    record Seen(int id, DeployableKind kind, Vec3 position, double distance, String owner,
                Instant end, boolean estimated) {
        boolean inRange() {
            return distance <= kind.range;
        }
    }

    List<Seen> read(List<NameTag> tags, List<HeadStand> heads, Vec3 player, Instant now) {
        List<Seen> result = new ArrayList<>();
        List<NameTag> owners = new ArrayList<>();
        for (var tag : tags) {
            if (owner.matcher(tag.text()).matches()) {
                owners.add(tag);
            }
        }
        for (var tag : tags) {
            var match = timer.matcher(tag.text());
            if (!match.matches()) {
                continue;
            }
            long seconds;
            try {
                long minutes = match.group("m") == null ? 0 : Integer.parseInt(match.group("m"));
                seconds = minutes * 60 + Integer.parseInt(match.group("s"));
            } catch (NumberFormatException malformed) {
                continue;
            }
            for (var kind : DeployableKind.values()) {
                if (kind.label.equals(match.group("name"))) {
                    result.add(new Seen(tag.id(), kind, tag.position(), tag.position().distanceTo(player),
                            ownerAt(owners, tag.position()), now.plusSeconds(seconds), false));
                    break;
                }
            }
        }
        for (var head : heads) {
            if (head.item().isEmpty()) {
                continue;
            }
            for (var kind : DeployableKind.values()) {
                if (!kind.item.equals(head.item().get())) {
                    continue;
                }
                Instant end = null;
                boolean estimate = false;
                if (kind.category.equals("flare")) {
                    estimate = head.ageTicks().isEmpty();
                    long elapsed = Math.clamp(head.ageTicks().orElse(0) / 20, 0, kind.duration);
                    end = now.plusSeconds(kind.duration - elapsed);
                } else if (!kind.category.equals("orb")) {
                    continue;
                } else {
                    // Prefer the body's stable id even if a timer line disappears or is replaced.
                    var tag = result.stream().filter(s -> s.kind == kind && s.end != null
                            && stacked(head.position(), s.position)).findFirst();
                    if (tag.isPresent()) {
                        var timed = tag.get();
                        result.set(result.indexOf(timed), new Seen(head.id(), kind, head.position(),
                                head.position().distanceTo(player), timed.owner(), timed.end(), false));
                        break;
                    }
                }
                result.add(new Seen(head.id(), kind, head.position(), head.position().distanceTo(player),
                        ownerAt(owners, head.position()), end, estimate));
            }
        }
        return List.copyOf(result);
    }

    private String ownerAt(List<NameTag> owners, Vec3 pos) {
        for (var tag : owners) {
            if (stacked(tag.position(), pos)) {
                var match = owner.matcher(tag.text());
                if (match.matches()) {
                    return match.group("owner");
                }
            }
        }
        return "";
    }

    private static boolean stacked(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z()) <= 0.5 && Math.abs(a.y() - b.y()) <= 3;
    }
}
