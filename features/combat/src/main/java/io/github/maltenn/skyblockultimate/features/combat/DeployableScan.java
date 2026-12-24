package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reads one snapshot at a time. A null deadline means an orb head with no visible timer. A flare's deadline is
 * counted from its age on this client, so for one that was already burning it is the latest possible end.
 */
final class DeployableScan {
    /** What a name tag says: whose deployable it is, a deployable's time left, or neither. */
    private record Line(String owner, DeployableKind kind, long seconds) {
        static final Line NONE = new Line(null, null, 0);
    }

    /** The kinds whose stand wears its item: orbs, and flares should Hypixel's item list ever name their skins. */
    private static final Map<String, DeployableKind> ITEMS = Stream.of(DeployableKind.values())
            .filter(kind -> kind.flare() || kind.category.equals("orb"))
            .collect(Collectors.toUnmodifiableMap(kind -> kind.item, kind -> kind));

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
            if (kind.label.equals(match.group("name"))) {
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
        List<Seen> result = new ArrayList<>();
        List<NameTag> owners = new ArrayList<>();
        for (var tag : tags) {
            if (lines.get(tag.text()).owner() != null) {
                owners.add(tag);
            }
        }
        for (var tag : tags) {
            Line line = lines.get(tag.text());
            if (line.kind() != null) {
                result.add(new Seen(tag.id(), line.kind(), tag.position(), tag.position().distanceTo(player),
                        ownerAt(owners, tag.position()), now.plusSeconds(line.seconds()), false));
            }
        }
        for (var head : heads) {
            DeployableKind flare = HeadSkins.FLARES.get(head.texture());
            var kind = flare != null || head.item().isEmpty() ? flare : ITEMS.get(head.item().get());
            if (kind == null) {
                continue;
            }
            if (kind.flare()) {
                result.add(flare(head, kind, owners, player, now));
                continue;
            }
            // Prefer the body's stable id even if a timer line disappears or is replaced.
            var tag = result.stream().filter(s -> s.kind == kind && s.end != null
                    && stacked(head.position(), s.position)).findFirst();
            if (tag.isPresent()) {
                var timed = tag.get();
                result.set(result.indexOf(timed), new Seen(head.id(), kind, head.position(),
                        head.position().distanceTo(player), timed.owner(), timed.end(), false));
            } else {
                result.add(new Seen(head.id(), kind, head.position(), head.position().distanceTo(player),
                        ownerAt(owners, head.position()), null, false));
            }
        }
        // It is not known which slot of the stand holds a flare's head, so read the hand too.
        for (var head : held) {
            var kind = HeadSkins.FLARES.get(head.texture());
            if (kind != null && result.stream().noneMatch(s -> s.id == head.id())) {
                result.add(flare(head, kind, owners, player, now));
            }
        }
        return List.copyOf(result);
    }

    private Seen flare(HeadStand head, DeployableKind kind, List<NameTag> owners, Vec3 player, Instant now) {
        long elapsed = Math.clamp(head.ageTicks().orElse(0) / 20, 0, kind.duration);
        return new Seen(head.id(), kind, head.position(), head.position().distanceTo(player),
                ownerAt(owners, head.position()), now.plusSeconds(kind.duration - elapsed), head.ageTicks().isEmpty());
    }

    private String ownerAt(List<NameTag> owners, Vec3 pos) {
        for (var tag : owners) {
            if (stacked(tag.position(), pos)) {
                return lines.get(tag.text()).owner();
            }
        }
        return "";
    }

    private static boolean stacked(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z()) <= 0.5 && Math.abs(a.y() - b.y()) <= 3;
    }
}
