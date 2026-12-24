package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads one snapshot at a time. A null deadline means no visible time: an orb's head alone, or a Black Hole in its
 * first second. A flare's deadline is
 * counted from its age on this client, so for one that was already burning it is the latest possible end.
 */
final class DeployableScan {
    /** What a name tag says: who set a Black Hole, or a deployable with its time left (-1 when not told), or neither. */
    private record Line(String owner, DeployableKind kind, long seconds) {
        static final Line NONE = new Line(null, null, 0);
    }

    /** From a stand's head up to its name tag, as recorded on 2026-12-17: orbs 0.05 to 0.11, Black Holes 2.5 to 2.8. */
    private static final double HOLE_TAG = 2.7;
    private static final double TAG_SLACK = .6;

    private final Pattern timer;
    private final Pattern owner;
    private final Matcher timed;
    private final Matcher owned;
    private final TagMemo<Line> lines = new TagMemo<>(this::line);

    DeployableScan(Pattern timer, Pattern owner) {
        this.timer = timer;
        this.owner = owner;
        timed = timer.matcher("");
        owned = owner.matcher("");
    }

    /** Whether this scan matches with these patterns; the data repository can replace them. */
    boolean uses(Pattern timer, Pattern owner) {
        return this.timer == timer && this.owner == owner;
    }

    private Line line(String text) {
        var who = owned.reset(text);
        if (who.matches()) {
            return new Line(who.group("owner"), null, 0);
        }
        var match = timed.reset(text);
        if (!match.matches()) {
            return Line.NONE;
        }
        for (var kind : DeployableKind.values()) {
            String name = match.group("name");
            if (kind.label.equals(name) || kind == DeployableKind.DWARVEN && name.equals("Dwarven Lantern")) {
                if (match.group("s") == null) {
                    return new Line(null, kind, -1);
                }
                try {
                    long minutes = match.group("m") == null ? 0 : Integer.parseInt(match.group("m"));
                    return new Line(null, kind, minutes * 60 + Integer.parseInt(match.group("s")));
                } catch (NumberFormatException malformed) {
                    return Line.NONE;
                }
            }
        }
        return Line.NONE;
    }

    record Seen(int id, DeployableKind kind, Vec3 position, double distance, String owner,
                Instant end, boolean estimated) {
        boolean inRange() {
            return distance <= kind.range;
        }
    }

    List<Seen> read(List<NameTag> tags, List<HeadStand> heads, List<HeadStand> held, Vec3 player, Instant now) {
        lines.begin(timer, owner);
        List<Seen> timers = new ArrayList<>();
        List<NameTag> owners = new ArrayList<>();
        for (var tag : tags) {
            if (lines.get(tag.text()).owner() != null) {
                owners.add(tag);
            }
        }
        for (var tag : tags) {
            Line line = lines.get(tag.text());
            if (line.kind() != null) {
                timers.add(new Seen(tag.id(), line.kind(), tag.position(), tag.position().distanceTo(player),
                        ownerAt(owners, line.kind(), tag.position()),
                        line.seconds() < 0 ? null : now.plusSeconds(line.seconds()), false));
            }
        }
        List<Seen> result = new ArrayList<>();
        for (var head : heads) {
            DeployableKind flare = HeadSkins.FLARES.get(head.texture());
            var kind = flare != null || head.item().isEmpty() ? flare : DeployableKind.of(head.item().get());
            if (kind == null) {
                continue;
            }
            if (kind.flare()) {
                result.add(flare(head, kind, player, now));
                continue;
            }
            if (!kind.category.equals("orb") && kind != DeployableKind.BLACK_HOLE) {
                continue;
            }
            // Prefer the body's stable id even if a timer line disappears or is replaced.
            Seen tag = tagOf(kind, head.position(), timers);
            timers.remove(tag);
            result.add(new Seen(head.id(), kind, head.position(), head.position().distanceTo(player),
                    tag == null ? "" : tag.owner(), tag == null ? null : tag.end(), false));
        }
        result.addAll(timers);
        // It is not known which slot of the stand holds a flare's head, so read the hand too.
        for (var head : held) {
            var kind = HeadSkins.FLARES.get(head.texture());
            if (kind != null && result.stream().noneMatch(s -> s.id == head.id())) {
                result.add(flare(head, kind, player, now));
            }
        }
        return List.copyOf(result);
    }

    private Seen flare(HeadStand head, DeployableKind kind, Vec3 player, Instant now) {
        long elapsed = Math.clamp(head.ageTicks().orElse(0) / 20, 0, kind.duration);
        return new Seen(head.id(), kind, head.position(), head.position().distanceTo(player),
                "", now.plusSeconds(kind.duration - elapsed), head.ageTicks().isEmpty());
    }

    /** Only a Black Hole has an owner line. Under any other timer it is a slayer boss's. */
    private String ownerAt(List<NameTag> owners, DeployableKind kind, Vec3 timer) {
        String owner = "";
        double best = Double.POSITIVE_INFINITY;
        if (kind == DeployableKind.BLACK_HOLE) {
            for (var tag : owners) {
                double gap = DeployablePatterns.ownerGap(timer, tag.position());
                if (gap < best) {
                    best = gap;
                    owner = lines.get(tag.text()).owner();
                }
            }
        }
        return owner;
    }

    /** The timer that hangs where this head's own would; a new one can appear while the old still stands. */
    private static Seen tagOf(DeployableKind kind, Vec3 head, List<Seen> timers) {
        Seen nearest = null;
        double best = TAG_SLACK;
        for (var timer : timers) {
            if (timer.kind() == kind) {
                var at = timer.position();
                double up = at.y() - head.y() - (kind == DeployableKind.BLACK_HOLE ? HOLE_TAG : 0);
                double gap = Math.hypot(Math.hypot(at.x() - head.x(), at.z() - head.z()), up);
                if (gap <= best) {
                    best = gap;
                    nearest = timer;
                }
            }
        }
        return nearest;
    }
}
